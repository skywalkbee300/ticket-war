package com.ticketwar.backend.traffic.service;

import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

@Service
public class HcaptchaTrafficCaptchaVerificationClient implements TrafficCaptchaVerificationClient {

  private final RestClient restClient;

  public HcaptchaTrafficCaptchaVerificationClient() {
    this.restClient = RestClient.create();
  }

  @Override
  public boolean verify(String verifyUrl, String secret, String captchaToken, String clientIp) {
    MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
    form.add("secret", secret);
    form.add("response", captchaToken);
    if (clientIp != null && !clientIp.isBlank()) {
      form.add("remoteip", clientIp);
    }

    try {
      HcaptchaVerifyResponse response =
          restClient
              .post()
              .uri(verifyUrl)
              .contentType(MediaType.APPLICATION_FORM_URLENCODED)
              .body(form)
              .retrieve()
              .body(HcaptchaVerifyResponse.class);
      return response != null && Boolean.TRUE.equals(response.success());
    } catch (RuntimeException exception) {
      throw new IllegalStateException("Failed to verify captcha token", exception);
    }
  }

  private record HcaptchaVerifyResponse(Boolean success) {}
}
