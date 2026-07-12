package com.ticketwar.backend.notification.preference.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import com.ticketwar.backend.integration.notificationservice.NotificationPreferenceProjectionSyncService;
import com.ticketwar.backend.notification.entity.NotificationType;
import com.ticketwar.backend.notification.preference.dto.NotificationPreferenceUpdateRequestDto;
import com.ticketwar.backend.notification.preference.entity.NotificationPreference;
import com.ticketwar.backend.notification.preference.repository.NotificationPreferenceRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class NotificationPreferenceServiceTest {

  @Mock private NotificationPreferenceRepository notificationPreferenceRepository;
  @Mock private NotificationPreferenceProjectionSyncService projectionSyncService;

  private NotificationPreferenceService service;

  @BeforeEach
  void setUp() {
    service =
        new NotificationPreferenceService(
            notificationPreferenceRepository,
            projectionSyncService,
            Clock.fixed(Instant.parse("2026-07-01T00:00:00Z"), ZoneOffset.UTC));
  }

  @Test
  void getMyPreference_shouldReturnDefaultWhenMissing() {
    when(notificationPreferenceRepository.findById(10L)).thenReturn(Optional.empty());

    var response = service.getMyPreference(10L);

    assertTrue(response.emailEnabled());
    assertFalse(response.smsEnabled());
    assertTrue(response.paymentNotificationsEnabled());
  }

  @Test
  void updateMyPreference_shouldCreateAndNormalizePhoneNumber() {
    when(notificationPreferenceRepository.findById(10L)).thenReturn(Optional.empty());
    when(notificationPreferenceRepository.save(any(NotificationPreference.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    var response =
        service.updateMyPreference(
            10L,
            new NotificationPreferenceUpdateRequestDto(
                true, true, " 01012345678 ", true, false, true, true, true));

    assertTrue(response.smsEnabled());
    assertEquals("01012345678", response.phoneNumber());
    assertFalse(response.refundNotificationsEnabled());
    verify(notificationPreferenceRepository).save(any(NotificationPreference.class));
    verify(projectionSyncService).sync(any(NotificationPreference.class));
  }

  @Test
  void allowsSms_shouldRequireSmsEnabledTypeAndPhoneNumber() {
    NotificationPreference preference =
        new NotificationPreference(10L, OffsetDateTime.parse("2026-07-01T00:00:00Z"));
    preference.update(
        true, true, "01012345678", true, false, true, true, true, preference.getUpdatedAt());
    when(notificationPreferenceRepository.findById(10L)).thenReturn(Optional.of(preference));

    assertTrue(service.allowsSms(10L, NotificationType.PAYMENT_SUCCESS));
    assertTrue(service.allowsSms(10L, NotificationType.PAYMENT_FAILED));
    assertFalse(service.allowsSms(10L, NotificationType.REFUND_COMPLETED));
    assertEquals("01012345678", service.getSmsPhoneNumber(10L));
  }

  @Test
  void getSmsPhoneNumber_shouldReturnNullWhenUserIdMissing() {
    assertNull(service.getSmsPhoneNumber(null));
  }

  @Test
  void getMyPreference_shouldThrowWhenUserIdMissing() {
    BusinessException exception =
        assertThrows(BusinessException.class, () -> service.getMyPreference(null));

    assertEquals(CommonErrorCode.UNAUTHORIZED, exception.getErrorCode());
  }
}
