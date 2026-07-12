package com.ticketwar.notificationservice.user.service;

import static org.mockito.Mockito.verify;

import com.ticketwar.notificationservice.user.repository.UserAccountRepository;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class NotificationContactServiceTest {

  @Mock private UserAccountRepository userAccountRepository;

  @Test
  void sync_shouldUpsertContactProjectionWithSourceTimestamp() {
    NotificationContactService service = new NotificationContactService(userAccountRepository);
    OffsetDateTime sourceUpdatedAt = OffsetDateTime.parse("2026-07-12T00:00:00Z");

    service.sync(10L, " fan@example.com ", " 010-1234-5678 ", sourceUpdatedAt);

    verify(userAccountRepository)
        .upsertIfNewer(10L, "fan@example.com", "010-1234-5678", sourceUpdatedAt);
  }
}
