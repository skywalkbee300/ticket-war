package com.ticketwar.backend.traffic.service;

import static org.assertj.core.api.Assertions.*;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.traffic.config.TrafficGuardProperties;
import com.ticketwar.backend.traffic.exception.TrafficErrorCode;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;

@EnabledIfEnvironmentVariable(named = "RUN_REDIS_QUEUE_TESTS", matches = "true")
class QueueRedisIntegrationTest {
  private LettuceConnectionFactory connection;
  private StringRedisTemplate redis;
  private QueueTokenService service;
  private QueueTokenCodec codec;
  private long game;
  private final Set<String> tokenKeys = ConcurrentHashMap.newKeySet();
  private final AtomicReference<Instant> now = new AtomicReference<>(Instant.now());
  private final Clock clock =
      new Clock() {
        public ZoneId getZone() {
          return ZoneOffset.UTC;
        }

        public Clock withZone(ZoneId zone) {
          return this;
        }

        public Instant instant() {
          return now.get();
        }
      };

  @BeforeEach
  void setup() {
    connection =
        new LettuceConnectionFactory(
            System.getenv().getOrDefault("QUEUE_TEST_REDIS_HOST", "127.0.0.1"),
            Integer.parseInt(System.getenv().getOrDefault("QUEUE_TEST_REDIS_PORT", "6379")));
    connection.afterPropertiesSet();
    redis = new StringRedisTemplate(connection);
    redis.afterPropertiesSet();
    try (var probe = connection.getConnection()) {
      assertThat(probe.ping()).isEqualTo("PONG");
    }
    game = 1_000_000_000L + Integer.toUnsignedLong(UUID.randomUUID().hashCode());
    configure(4);
  }

  private void configure(int maximum) {
    var p = new TrafficGuardProperties();
    p.setMaxConcurrentPerGame(maximum);
    p.setQueueTokenTtlSeconds(60);
    p.setQueueTokenSecret("local-redis-queue-integration-test-secret");
    codec = new QueueTokenCodec(p, clock);
    service = new QueueTokenService(redis, p, codec, clock);
  }

  private String issue(long user) {
    String token = service.issueToken(user, game).queueToken();
    tokenKeys.add("traffic:queue:token:" + codec.decodeAndValidate(token).jti());
    return token;
  }

  @AfterEach
  void cleanup() {
    if (redis != null) {
      var keys = new HashSet<String>(tokenKeys);
      var users = redis.keys("traffic:queue:user:" + game + ":*");
      if (users != null) keys.addAll(users);
      keys.add("traffic:queue:game:active:" + game);
      keys.add("traffic:queue:game:waiting:" + game);
      keys.add("traffic:queue:game:waiting:seq:" + game);
      redis.delete(keys);
    }
    if (connection != null) connection.destroy();
  }

  private List<String> concurrent(int count, java.util.function.IntFunction<String> action)
      throws Exception {
    try (var pool = Executors.newFixedThreadPool(12)) {
      var gate = new CountDownLatch(1);
      var futures = new ArrayList<Future<String>>();
      for (int i = 0; i < count; i++) {
        final int index = i;
        futures.add(
            pool.submit(
                () -> {
                  gate.await();
                  return action.apply(index);
                }));
      }
      gate.countDown();
      var result = new ArrayList<String>();
      for (var future : futures) result.add(future.get(15, TimeUnit.SECONDS));
      return result;
    }
  }

  @Test
  void concurrentAdmissionNeverExceedsCapacity() throws Exception {
    var tokens = concurrent(40, i -> issue(i + 1));
    assertThat(new HashSet<>(tokens)).hasSize(40);
    assertThat(service.activePermits(game)).isEqualTo(4);
    assertThat(service.waitingPermits(game)).isEqualTo(36);
    assertThat(redis.getExpire("traffic:queue:game:waiting:seq:" + game)).isPositive();
  }

  @Test
  void sameUserConcurrentRequestsShareOneSessionAndOriginalExpiry() throws Exception {
    var tokens = concurrent(40, i -> issue(1));
    assertThat(new HashSet<>(tokens)).hasSize(1);
    var expires = codec.decodeAndValidate(tokens.getFirst()).expiresAtEpochSeconds();
    now.set(now.get().plusSeconds(20));
    assertThat(issue(1)).isEqualTo(tokens.getFirst());
    assertThat(codec.decodeAndValidate(issue(1)).expiresAtEpochSeconds()).isEqualTo(expires);
    assertThat(service.activePermits(game)).isEqualTo(1);
  }

  @Test
  void concurrentPromotionPreservesFifoWithoutAdmittingNewcomersFirst() throws Exception {
    configure(1);
    issue(1);
    String second = issue(2);
    String third = issue(3);
    service.releaseSession(1L, game);
    concurrent(
        40,
        i -> {
          service.getStatus(game);
          return "ok";
        });
    assertThat(service.activePermits(game)).isEqualTo(1);
    assertThat(service.verifyActiveSession(2L, second).userId()).isEqualTo(2L);
    assertThatThrownBy(() -> service.verifyActiveSession(3L, third))
        .isInstanceOfSatisfying(
            BusinessException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(TrafficErrorCode.QUEUE_REQUIRED));
    issue(4);
    service.releaseSession(2L, game);
    assertThat(service.verifyActiveSession(3L, third).userId()).isEqualTo(3L);
  }

  @Test
  void staleReleaseCannotDeleteAReplacementSession() {
    configure(1);
    String old = issue(1);
    String oldJti = codec.decodeAndValidate(old).jti();
    service.releaseSession(1L, game);
    String replacement = issue(1);
    var script = new DefaultRedisScript<Long>();
    script.setLocation(new ClassPathResource("redis/queue-release.lua"));
    script.setResultType(Long.class);
    Long result =
        redis.execute(
            script,
            List.of(
                "traffic:queue:user:" + game + ":1",
                "traffic:queue:token:" + oldJti,
                "traffic:queue:game:active:" + game,
                "traffic:queue:game:waiting:" + game),
            old,
            oldJti);
    assertThat(result).isZero();
    service.releaseSession(1L, game, old);
    assertThat(service.verifyActiveSession(1L, replacement).userId()).isEqualTo(1L);
  }

  @Test
  void replacingBrokenBindingReleasesTheOldPermit() {
    configure(1);
    String original = issue(1);
    redis.delete("traffic:queue:token:" + codec.decodeAndValidate(original).jti());
    String replacement = issue(1);
    assertThat(replacement).isNotEqualTo(original);
    assertThat(service.activePermits(game)).isEqualTo(1);
    assertThat(service.waitingPermits(game)).isZero();
    assertThat(service.verifyActiveSession(1L, replacement).userId()).isEqualTo(1L);
  }

  @Test
  void expiredSessionCannotBeRenewedByRefresh() {
    String original = issue(1);
    now.set(now.get().plusSeconds(61));
    assertThatThrownBy(() -> service.verifyActiveSession(1L, original))
        .isInstanceOf(BusinessException.class);
    String replacement = issue(1);
    assertThat(replacement).isNotEqualTo(original);
    assertThat(service.activePermits(game)).isEqualTo(1);
  }

  @Test
  void missingWaitingHeadIsSkippedAndWrongBindingNeverAuthorizes() {
    configure(1);
    issue(1);
    String second = issue(2);
    String third = issue(3);
    redis.delete("traffic:queue:token:" + codec.decodeAndValidate(second).jti());
    service.releaseSession(1L, game);
    assertThat(service.verifyActiveSession(3L, third).userId()).isEqualTo(3L);
    var payload = codec.decodeAndValidate(third);
    redis
        .opsForValue()
        .set(
            "traffic:queue:token:" + payload.jti(),
            "3:" + (game + 1) + ":" + payload.expiresAtEpochSeconds());
    assertThatThrownBy(() -> service.verifyActiveSession(3L, third))
        .isInstanceOfSatisfying(
            BusinessException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(TrafficErrorCode.QUEUE_TOKEN_INVALID));
  }
}
