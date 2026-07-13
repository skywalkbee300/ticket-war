package com.ticketwar.notificationservice.msa.kafka;

import org.apache.kafka.common.TopicPartition;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

@Configuration
public class KafkaDeadLetterConfig {
  @Bean
  @ConditionalOnProperty(
      prefix = "app.msa.kafka.dead-letter",
      name = "enabled",
      havingValue = "true")
  DefaultErrorHandler kafkaDeadLetterErrorHandler(
      KafkaTemplate<Object, Object> template, KafkaDeadLetterProperties properties) {
    DeadLetterPublishingRecoverer recoverer =
        new DeadLetterPublishingRecoverer(
            template,
            (record, exception) ->
                new TopicPartition(record.topic() + properties.getTopicSuffix(), -1));
    recoverer.setFailIfSendResultIsError(true);
    return new DefaultErrorHandler(
        recoverer, new FixedBackOff(properties.getRetryBackoffMs(), properties.getMaxRetries()));
  }
}
