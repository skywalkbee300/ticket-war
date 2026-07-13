package com.ticketwar.backend.msa.ops;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "app.msa.kafka.ops")
public class MsaKafkaOpsProperties {

  private boolean enabled;
  private String bootstrapServers = "localhost:9092";
  private Duration timeout = Duration.ofSeconds(3);
  private List<String> groupIds =
      new ArrayList<>(
          List.of(
              "payment-saga-service",
              "reservation-service",
              "ticket-service",
              "notification-service",
              "reporting-service"));
  private List<ServiceTarget> services = new ArrayList<>();

  public boolean isEnabled() {
    return enabled;
  }

  public void setEnabled(boolean enabled) {
    this.enabled = enabled;
  }

  public String getBootstrapServers() {
    return bootstrapServers;
  }

  public void setBootstrapServers(String bootstrapServers) {
    if (bootstrapServers != null && !bootstrapServers.isBlank()) {
      this.bootstrapServers = bootstrapServers.trim();
    }
  }

  public Duration getTimeout() {
    return timeout;
  }

  public void setTimeout(Duration timeout) {
    if (timeout != null && !timeout.isNegative() && !timeout.isZero()) {
      this.timeout =
          timeout.compareTo(Duration.ofSeconds(30)) > 0 ? Duration.ofSeconds(30) : timeout;
    }
  }

  public List<String> getGroupIds() {
    return groupIds;
  }

  public void setGroupIds(List<String> groupIds) {
    this.groupIds = groupIds == null ? new ArrayList<>() : groupIds;
  }

  public List<ServiceTarget> getServices() {
    return services;
  }

  public void setServices(List<ServiceTarget> services) {
    this.services =
        services == null
            ? new ArrayList<>()
            : services.stream().filter(java.util.Objects::nonNull).toList();
  }

  public static class ServiceTarget {
    private String name;
    private String baseUrl;
    private String token;
    private String tokenHeader = "X-Internal-Service-Token";

    public String getName() {
      return name;
    }

    public void setName(String name) {
      this.name = name;
    }

    public String getBaseUrl() {
      return baseUrl;
    }

    public void setBaseUrl(String baseUrl) {
      this.baseUrl = baseUrl;
    }

    public String getToken() {
      return token;
    }

    public void setToken(String token) {
      this.token = token;
    }

    public String getTokenHeader() {
      return tokenHeader;
    }

    public void setTokenHeader(String tokenHeader) {
      if (tokenHeader != null && !tokenHeader.isBlank()) {
        this.tokenHeader = tokenHeader.trim();
      }
    }

    boolean isUsable() {
      return name != null
          && !name.isBlank()
          && baseUrl != null
          && !baseUrl.isBlank()
          && token != null
          && !token.isBlank();
    }
  }
}
