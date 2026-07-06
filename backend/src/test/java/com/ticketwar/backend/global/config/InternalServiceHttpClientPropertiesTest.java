package com.ticketwar.backend.global.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class InternalServiceHttpClientPropertiesTest {

  @Test
  void shouldUseDefaultTimeouts() {
    InternalServiceHttpClientProperties properties = new InternalServiceHttpClientProperties();

    assertThat(properties.getConnectTimeout()).isEqualTo(Duration.ofSeconds(2));
    assertThat(properties.getReadTimeout()).isEqualTo(Duration.ofSeconds(5));
  }

  @Test
  void shouldAcceptPositiveTimeouts() {
    InternalServiceHttpClientProperties properties = new InternalServiceHttpClientProperties();

    properties.setConnectTimeout(Duration.ofMillis(500));
    properties.setReadTimeout(Duration.ofSeconds(3));

    assertThat(properties.getConnectTimeout()).isEqualTo(Duration.ofMillis(500));
    assertThat(properties.getReadTimeout()).isEqualTo(Duration.ofSeconds(3));
  }

  @Test
  void shouldIgnoreInvalidTimeouts() {
    InternalServiceHttpClientProperties properties = new InternalServiceHttpClientProperties();

    properties.setConnectTimeout(Duration.ZERO);
    properties.setReadTimeout(Duration.ofSeconds(-1));

    assertThat(properties.getConnectTimeout()).isEqualTo(Duration.ofSeconds(2));
    assertThat(properties.getReadTimeout()).isEqualTo(Duration.ofSeconds(5));
  }

  @Test
  void shouldCreateRestClientBuilderWithTimeoutProperties() {
    InternalServiceHttpClientProperties properties = new InternalServiceHttpClientProperties();
    properties.setConnectTimeout(Duration.ofMillis(250));
    properties.setReadTimeout(Duration.ofMillis(750));

    assertThat(new HttpClientConfig().restClientBuilder(properties)).isNotNull();
  }
}
