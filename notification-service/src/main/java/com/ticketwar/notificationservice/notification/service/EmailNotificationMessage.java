package com.ticketwar.notificationservice.notification.service;

public record EmailNotificationMessage(String to, String subject, String body) {}
