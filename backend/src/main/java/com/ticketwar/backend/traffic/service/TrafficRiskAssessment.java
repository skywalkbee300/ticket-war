package com.ticketwar.backend.traffic.service;

public record TrafficRiskAssessment(int riskScore, boolean captchaRequired, String message) {}
