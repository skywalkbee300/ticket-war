package com.ticketwar.backend.global.cache;

import com.fasterxml.jackson.databind.DeserializationFeature;
import java.time.Duration;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;
import org.springframework.data.redis.serializer.RedisSerializer;

@Configuration
public class CacheConfig {

  private static final Duration DEFAULT_TTL = Duration.ofMinutes(10);
  private static final Map<String, Duration> CACHE_TTLS =
      Map.of(
          OpsCacheNames.GAME_LIST, Duration.ofMinutes(1),
          OpsCacheNames.STADIUM_SEAT_TEMPLATES, Duration.ofMinutes(30),
          OpsCacheNames.ACTIVE_PRICING_POLICIES, Duration.ofMinutes(5));

  @Bean
  public RedisCacheManager cacheManager(RedisConnectionFactory connectionFactory) {
    RedisCacheConfiguration defaultConfiguration = cacheConfiguration(DEFAULT_TTL);

    Map<String, RedisCacheConfiguration> cacheConfigurations =
        CACHE_TTLS.entrySet().stream()
            .collect(
                Collectors.toMap(Map.Entry::getKey, entry -> cacheConfiguration(entry.getValue())));

    return RedisCacheManager.builder(connectionFactory)
        .cacheDefaults(defaultConfiguration)
        .withInitialCacheConfigurations(cacheConfigurations)
        .build();
  }

  private static RedisCacheConfiguration cacheConfiguration(Duration ttl) {
    return RedisCacheConfiguration.defaultCacheConfig()
        .entryTtl(ttl)
        .disableCachingNullValues()
        .serializeValuesWith(
            RedisSerializationContext.SerializationPair.fromSerializer(
                redisCacheValueSerializer()));
  }

  @SuppressWarnings("removal")
  static RedisSerializer<Object> redisCacheValueSerializer() {
    return new GenericJackson2JsonRedisSerializer()
        .configure(
            mapper -> {
              mapper.findAndRegisterModules();
              mapper.disable(DeserializationFeature.ADJUST_DATES_TO_CONTEXT_TIME_ZONE);
            });
  }
}
