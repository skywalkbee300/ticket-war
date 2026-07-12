package com.ticketwar.backend.global.config;

import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ticketwar.backend.global.security.jwt.JwtProperties;
import com.ticketwar.backend.payment.config.PaymentCheckoutProperties;
import com.ticketwar.backend.payment.config.PaymentWebhookProperties;
import com.ticketwar.backend.ticket.config.TicketQrProperties;
import com.ticketwar.backend.traffic.config.TrafficGuardProperties;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

class ProductionGuardrailsValidatorTest {

  @Test
  @DisplayName("local profile에서는 placeholder 시크릿을 허용한다")
  void validate_shouldSkipOnLocalProfile() {
    MockEnvironment environment = new MockEnvironment();
    environment.setActiveProfiles("local");
    ProductionGuardrailsValidator validator =
        new ProductionGuardrailsValidator(
            environment,
            createJwtProperties("change-this-to-at-least-32-bytes-secret-key"),
            createTrafficProperties(
                false, false, "change-this-queue-secret", "change-this-captcha-secret"),
            createWebhookProperties(true, "change-this-payment-webhook-secret"),
            createCheckoutProperties("change-this-payment-checkout-token-secret"),
            createTicketQrProperties("change-this-ticket-qr-secret"),
            createCorsProperties("http://localhost:5173"));

    assertThatNoException().isThrownBy(validator::validate);
  }

  @Test
  @DisplayName("prod와 local profile이 함께 활성화되어도 strict 검증을 적용한다")
  void validate_shouldNotSkipWhenProdAndLocalProfilesAreMixed() {
    MockEnvironment environment = new MockEnvironment();
    environment.setActiveProfiles("prod", "local");
    ProductionGuardrailsValidator validator =
        new ProductionGuardrailsValidator(
            environment,
            createJwtProperties("change-this-to-at-least-32-bytes-secret-key"),
            createTrafficProperties(
                false, false, "change-this-queue-secret", "change-this-captcha-secret"),
            createWebhookProperties(true, "change-this-payment-webhook-secret"),
            createCheckoutProperties("change-this-payment-checkout-token-secret"),
            createTicketQrProperties("change-this-ticket-qr-secret"),
            createCorsProperties("https://ticket-war.example.com"));

    assertThatThrownBy(validator::validate)
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("jwt.secret uses placeholder value");
  }

  @Test
  @DisplayName("strict profile에서는 placeholder 시크릿으로 부팅할 수 없다")
  void validate_shouldFailWhenSecretUsesPlaceholderOnStrictProfile() {
    MockEnvironment environment = new MockEnvironment();
    environment.setActiveProfiles("prod");
    ProductionGuardrailsValidator validator =
        new ProductionGuardrailsValidator(
            environment,
            createJwtProperties("change-this-to-at-least-32-bytes-secret-key"),
            createTrafficProperties(
                true, true, "queue-secret-0123456789", "captcha-secret-0123456789"),
            createWebhookProperties(true, "webhook-secret-0123456789"),
            createCheckoutProperties("checkout-secret-0123456789"),
            createTicketQrProperties("ticket-secret-0123456789"),
            createCorsProperties("https://ticket-war.example.com"));

    assertThatThrownBy(validator::validate)
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("jwt.secret uses placeholder value");
  }

  @Test
  @DisplayName("strict profile에서는 와일드카드 CORS origin을 허용하지 않는다")
  void validate_shouldFailWhenCorsOriginContainsWildcardOnStrictProfile() {
    MockEnvironment environment = new MockEnvironment();
    environment.setActiveProfiles("prod");
    ProductionGuardrailsValidator validator =
        new ProductionGuardrailsValidator(
            environment,
            createJwtProperties("jwt-secret-0123456789012345678901234567"),
            createTrafficProperties(
                true, false, "queue-secret-0123456789", "captcha-secret-0123456789"),
            createWebhookProperties(true, "webhook-secret-0123456789"),
            createCheckoutProperties("checkout-secret-0123456789"),
            createTicketQrProperties("ticket-secret-0123456789"),
            createCorsProperties("*"));

    assertThatThrownBy(validator::validate)
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("app.cors.allowed-origins cannot contain '*'");
  }

  @Test
  @DisplayName("strict profile에서도 정상 설정이면 검증을 통과한다")
  void validate_shouldPassWithStrictProfileSafeSettings() {
    MockEnvironment environment = new MockEnvironment();
    environment.setActiveProfiles("prod");
    ProductionGuardrailsValidator validator =
        new ProductionGuardrailsValidator(
            environment,
            createJwtProperties("jwt-secret-0123456789012345678901234567"),
            createTrafficProperties(
                true, true, "queue-secret-0123456789", "captcha-secret-0123456789"),
            createWebhookProperties(true, "webhook-secret-0123456789"),
            createCheckoutProperties("checkout-secret-0123456789"),
            createTicketQrProperties("ticket-secret-0123456789"),
            createCorsProperties("https://ticket-war.example.com"));

    assertThatNoException().isThrownBy(validator::validate);
  }

  @Test
  @DisplayName("strict profile에서는 sandbox 결제 provider를 허용하지 않는다")
  void validate_shouldFailWhenSandboxProviderIsUsedOnStrictProfile() {
    MockEnvironment environment = new MockEnvironment();
    environment.setActiveProfiles("prod");
    PaymentCheckoutProperties checkoutProperties =
        createCheckoutProperties("checkout-secret-0123456789");
    checkoutProperties.setProvider("TICKET_WAR_SANDBOX");

    ProductionGuardrailsValidator validator =
        new ProductionGuardrailsValidator(
            environment,
            createJwtProperties("jwt-secret-0123456789012345678901234567"),
            createTrafficProperties(
                true, false, "queue-secret-0123456789", "captcha-secret-0123456789"),
            createWebhookProperties(true, "webhook-secret-0123456789"),
            checkoutProperties,
            createTicketQrProperties("ticket-secret-0123456789"),
            createCorsProperties("https://ticket-war.example.com"));

    assertThatThrownBy(validator::validate)
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("app.payment.checkout.provider must use TICKET_WAR_LIVE");
  }

  @Test
  @DisplayName("strict profile에서는 host가 없는 checkout URL을 허용하지 않는다")
  void validate_shouldFailWhenCheckoutUrlHasNoHostOnStrictProfile() {
    MockEnvironment environment = new MockEnvironment();
    environment.setActiveProfiles("prod");
    PaymentCheckoutProperties checkoutProperties =
        createCheckoutProperties("checkout-secret-0123456789");
    checkoutProperties.setLiveCheckoutBaseUrl("https://");

    ProductionGuardrailsValidator validator =
        new ProductionGuardrailsValidator(
            environment,
            createJwtProperties("jwt-secret-0123456789012345678901234567"),
            createTrafficProperties(
                true, false, "queue-secret-0123456789", "captcha-secret-0123456789"),
            createWebhookProperties(true, "webhook-secret-0123456789"),
            checkoutProperties,
            createTicketQrProperties("ticket-secret-0123456789"),
            createCorsProperties("https://ticket-war.example.com"));

    assertThatThrownBy(validator::validate)
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining(
            "app.payment.checkout.live-checkout-base-url must be a valid https URL");
  }

  private JwtProperties createJwtProperties(String secret) {
    JwtProperties properties = new JwtProperties();
    properties.setSecret(secret);
    properties.setRefreshTokenCookieName("refresh_token");
    properties.setRefreshTokenCookieSameSite("None");
    return properties;
  }

  private TrafficGuardProperties createTrafficProperties(
      boolean enabled, boolean captchaEnabled, String queueTokenSecret, String captchaSecret) {
    TrafficGuardProperties properties = new TrafficGuardProperties();
    properties.setEnabled(enabled);
    properties.setCaptchaEnabled(captchaEnabled);
    properties.setQueueTokenSecret(queueTokenSecret);
    properties.setCaptchaSecret(captchaSecret);
    return properties;
  }

  private PaymentWebhookProperties createWebhookProperties(boolean enabled, String secret) {
    PaymentWebhookProperties properties = new PaymentWebhookProperties();
    properties.setEnabled(enabled);
    properties.setSecret(secret);
    return properties;
  }

  private PaymentCheckoutProperties createCheckoutProperties(String tokenSecret) {
    PaymentCheckoutProperties properties = new PaymentCheckoutProperties();
    properties.setTokenSecret(tokenSecret);
    properties.setProvider("TICKET_WAR_LIVE");
    properties.setFrontendBaseUrl("https://ticket-war.example.com");
    properties.setLiveCheckoutBaseUrl("https://payments.example.com/checkout");
    return properties;
  }

  private TicketQrProperties createTicketQrProperties(String secret) {
    TicketQrProperties properties = new TicketQrProperties();
    properties.setSecret(secret);
    return properties;
  }

  private CorsProperties createCorsProperties(String origin) {
    CorsProperties properties = new CorsProperties();
    properties.setAllowedOrigins(List.of(origin));
    return properties;
  }
}
