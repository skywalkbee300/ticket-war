package com.ticketwar.notificationservice.user.service;

import com.ticketwar.notificationservice.user.repository.UserAccountRepository;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationContactService {

  private static final OffsetDateTime LEGACY_EVENT_TIMESTAMP =
      OffsetDateTime.ofInstant(Instant.EPOCH, ZoneOffset.UTC);

  private final UserAccountRepository userAccountRepository;

  public NotificationContactService(UserAccountRepository userAccountRepository) {
    this.userAccountRepository = userAccountRepository;
  }

  @Transactional
  public void sync(Long userId, String email, String phoneNumber, OffsetDateTime contactUpdatedAt) {
    if (userId == null || email == null || email.isBlank()) {
      return;
    }
    userAccountRepository.upsertIfNewer(
        userId,
        email.trim(),
        phoneNumber == null || phoneNumber.isBlank() ? null : phoneNumber.trim(),
        contactUpdatedAt == null ? LEGACY_EVENT_TIMESTAMP : contactUpdatedAt);
  }
}
