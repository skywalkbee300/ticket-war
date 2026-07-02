package com.ticketwar.backend.global.cache;

import static org.assertj.core.api.Assertions.assertThat;

import com.ticketwar.backend.game.dto.GameListResponseDto;
import com.ticketwar.backend.game.dto.GameSummaryResponseDto;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.serializer.RedisSerializer;

class CacheConfigTest {

  @Test
  void redisCacheValueSerializer_shouldSerializeDtoRecordWithoutJavaSerializable() {
    RedisSerializer<Object> serializer = CacheConfig.redisCacheValueSerializer();
    GameListResponseDto response =
        new GameListResponseDto(
            List.of(
                new GameSummaryResponseDto(
                    1L,
                    "두산",
                    "LG",
                    OffsetDateTime.parse("2026-07-10T18:30:00+09:00"),
                    "잠실",
                    "SCHEDULED",
                    null)));

    byte[] serialized = serializer.serialize(response);
    Object deserialized = serializer.deserialize(serialized);

    assertThat(deserialized).isInstanceOf(GameListResponseDto.class);
    GameListResponseDto deserializedResponse = (GameListResponseDto) deserialized;
    assertThat(deserializedResponse.games()).hasSize(1);
    assertThat(deserializedResponse.games().getFirst().gameId()).isEqualTo(1L);
    assertThat(deserializedResponse.games().getFirst().startsAt().toInstant())
        .isEqualTo(response.games().getFirst().startsAt().toInstant());
  }
}
