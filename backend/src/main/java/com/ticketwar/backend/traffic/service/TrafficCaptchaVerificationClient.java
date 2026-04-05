package com.ticketwar.backend.traffic.service;

public interface TrafficCaptchaVerificationClient {

  boolean verify(String verifyUrl, String secret, String captchaToken, String clientIp);
}
