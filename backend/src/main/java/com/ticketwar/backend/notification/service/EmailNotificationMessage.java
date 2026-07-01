package com.ticketwar.backend.notification.service;

public record EmailNotificationMessage(String to, String subject, String body) {}
