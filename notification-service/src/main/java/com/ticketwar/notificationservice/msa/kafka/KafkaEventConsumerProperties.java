package com.ticketwar.notificationservice.msa.kafka;

import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "app.msa.kafka.consumer")
public class KafkaEventConsumerProperties {

  private boolean enabled;
  private String groupId = "notification-service";
  private List<String> topics = new ArrayList<>();

  public boolean isEnabled() {
    return enabled;
  }

  public void setEnabled(boolean enabled) {
    this.enabled = enabled;
  }

  public String getGroupId() {
    return groupId;
  }

  public void setGroupId(String groupId) {
    if (groupId != null && !groupId.isBlank()) {
      this.groupId = groupId.trim();
    }
  }

  public List<String> getTopics() {
    return topics;
  }

  public void setTopics(List<String> topics) {
    this.topics = topics == null ? new ArrayList<>() : topics;
  }
}
