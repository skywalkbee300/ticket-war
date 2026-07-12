package com.ticketwar.backend.global.config;

import com.ticketwar.backend.global.security.jwt.JwtProperties;
import com.ticketwar.backend.payment.config.PaymentCheckoutProperties;
import com.ticketwar.backend.payment.config.PaymentWebhookProperties;
import com.ticketwar.backend.ticket.config.TicketQrProperties;
import com.ticketwar.backend.traffic.config.TrafficGuardProperties;
import jakarta.annotation.PostConstruct;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;

@Component
public class ProductionGuardrailsValidator {

  private static final String PLACEHOLDER_PREFIX = "change-this";
  private static final int MIN_SECRET_LENGTH = 16;
  private static final int MIN_JWT_SECRET_LENGTH = 32;

  private final Environment environment;
  private final JwtProperties jwtProperties;
  private final TrafficGuardProperties trafficGuardProperties;
  private final PaymentWebhookProperties paymentWebhookProperties;
  private final PaymentCheckoutProperties paymentCheckoutProperties;
  private final TicketQrProperties ticketQrProperties;
  private final CorsProperties corsProperties;

  public ProductionGuardrailsValidator(
      Environment environment,
      JwtProperties jwtProperties,
      TrafficGuardProperties trafficGuardProperties,
      PaymentWebhookProperties paymentWebhookProperties,
      PaymentCheckoutProperties paymentCheckoutProperties,
      TicketQrProperties ticketQrProperties,
      CorsProperties corsProperties) {
    this.environment = environment;
    this.jwtProperties = jwtProperties;
    this.trafficGuardProperties = trafficGuardProperties;
    this.paymentWebhookProperties = paymentWebhookProperties;
    this.paymentCheckoutProperties = paymentCheckoutProperties;
    this.ticketQrProperties = ticketQrProperties;
    this.corsProperties = corsProperties;
  }

  @PostConstruct
  void validate() {
    if (isRelaxedProfile()) {
      return;
    }

    List<String> violations = new ArrayList<>();

    validateSecret("jwt.secret", jwtProperties.getSecret(), MIN_JWT_SECRET_LENGTH, violations);
    validateSecret(
        "app.payment.checkout.token-secret",
        paymentCheckoutProperties.getTokenSecret(),
        MIN_SECRET_LENGTH,
        violations);
    validateSecret(
        "app.ticket.qr.secret", ticketQrProperties.getSecret(), MIN_SECRET_LENGTH, violations);

    if (paymentWebhookProperties.isEnabled()) {
      validateSecret(
          "app.payment.webhook.secret",
          paymentWebhookProperties.getSecret(),
          MIN_SECRET_LENGTH,
          violations);
    }

    if (trafficGuardProperties.isEnabled()) {
      validateSecret(
          "app.traffic.queue-token-secret",
          trafficGuardProperties.getQueueTokenSecret(),
          MIN_SECRET_LENGTH,
          violations);
    }

    if (trafficGuardProperties.isCaptchaEnabled()) {
      validateSecret(
          "app.traffic.captcha-secret",
          trafficGuardProperties.getCaptchaSecret(),
          MIN_SECRET_LENGTH,
          violations);
    }

    validatePaymentCheckout(violations);

    validateCorsOrigins(violations);

    if (!violations.isEmpty()) {
      throw new IllegalStateException(
          "Startup guardrails check failed: " + String.join("; ", violations));
    }
  }

  private void validatePaymentCheckout(List<String> violations) {
    String provider = paymentCheckoutProperties.getProvider();
    if (provider == null || provider.isBlank()) {
      violations.add("app.payment.checkout.provider is blank");
    } else if (!"TICKET_WAR_LIVE".equalsIgnoreCase(provider.trim())) {
      violations.add("app.payment.checkout.provider must use TICKET_WAR_LIVE in strict profile");
    }

    validateHttpsUrl(
        "app.payment.checkout.frontend-base-url",
        paymentCheckoutProperties.getFrontendBaseUrl(),
        violations);
    validateHttpsUrl(
        "app.payment.checkout.live-checkout-base-url",
        paymentCheckoutProperties.getLiveCheckoutBaseUrl(),
        violations);
  }

  private void validateHttpsUrl(String name, String value, List<String> violations) {
    if (value == null || value.isBlank()) {
      violations.add(name + " must use https in strict profile");
      return;
    }
    try {
      URI uri = new URI(value.trim());
      if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null) {
        violations.add(name + " must use https in strict profile");
      }
    } catch (URISyntaxException exception) {
      violations.add(name + " must be a valid https URL");
    }
  }

  private boolean isRelaxedProfile() {
    if (environment.acceptsProfiles(Profiles.of("prod"))) {
      return false;
    }
    return environment.acceptsProfiles(Profiles.of("local", "test"));
  }

  private void validateSecret(String name, String value, int minLength, List<String> violations) {
    if (value == null || value.isBlank()) {
      violations.add(name + " is blank");
      return;
    }
    String trimmed = value.trim();
    if (trimmed.length() < minLength) {
      violations.add(name + " must be at least " + minLength + " chars");
    }
    if (trimmed.toLowerCase(Locale.ROOT).startsWith(PLACEHOLDER_PREFIX)) {
      violations.add(name + " uses placeholder value");
    }
  }

  private void validateCorsOrigins(List<String> violations) {
    List<String> origins = corsProperties.getAllowedOrigins();
    if (origins == null || origins.isEmpty()) {
      violations.add("app.cors.allowed-origins must not be empty");
      return;
    }
    for (String origin : origins) {
      if (origin == null || origin.isBlank()) {
        violations.add("app.cors.allowed-origins contains blank value");
        continue;
      }
      String trimmed = origin.trim();
      if ("*".equals(trimmed)) {
        violations.add("app.cors.allowed-origins cannot contain '*'");
      }
      if (!(trimmed.startsWith("http://") || trimmed.startsWith("https://"))) {
        violations.add("app.cors.allowed-origins must use http/https origin format");
      }
    }
  }
}
