package com.ticketwar.backend.integration.reportingservice;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.integration.notificationservice.ExternalNotificationOperationalSummary;
import com.ticketwar.backend.integration.notificationservice.ExternalNotificationServiceClient;
import com.ticketwar.backend.supportinquiry.entity.SupportInquiryStatus;
import com.ticketwar.backend.supportinquiry.repository.SupportInquiryRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.client.RestClientException;

@ExtendWith(MockitoExtension.class)
class ReportingOperationalProjectionSchedulerTest {

  private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-07-12T00:00:00Z");
  private static final List<SupportInquiryStatus> PENDING_STATUSES =
      List.of(SupportInquiryStatus.RECEIVED, SupportInquiryStatus.IN_PROGRESS);

  @Mock private ExternalNotificationServiceClient notificationClient;
  @Mock private SupportInquiryRepository supportInquiryRepository;
  @Mock private ReportingProjectionSyncService projectionSyncService;

  private ExternalReportingServiceProperties properties;
  private ReportingOperationalProjectionScheduler scheduler;

  @BeforeEach
  void setUp() {
    properties = new ExternalReportingServiceProperties();
    properties.setProjectionSyncEnabled(true);
    scheduler =
        new ReportingOperationalProjectionScheduler(
            properties,
            notificationClient,
            supportInquiryRepository,
            projectionSyncService,
            Clock.fixed(Instant.parse("2026-07-12T00:00:00Z"), ZoneOffset.UTC));
  }

  @Test
  void sync_shouldSkipAllSourcesWhenProjectionSyncIsDisabled() {
    properties.setProjectionSyncEnabled(false);

    scheduler.sync();

    verifyNoInteractions(notificationClient, supportInquiryRepository, projectionSyncService);
  }

  @Test
  void sync_shouldEnqueueOnlyWhenOperationalCountsChange() {
    when(notificationClient.getOperationalSummary())
        .thenReturn(new ExternalNotificationOperationalSummary(3));
    when(supportInquiryRepository.countByStatusIn(PENDING_STATUSES)).thenReturn(2L);

    scheduler.sync();
    scheduler.sync();

    verify(projectionSyncService, times(1)).syncOperational("notification", 3, 0, NOW);
    verify(projectionSyncService, times(1)).syncOperational("support-inquiry", 0, 2, NOW);
  }

  @Test
  void sync_shouldContinueWithSupportSourceWhenNotificationServiceIsUnavailable() {
    when(notificationClient.getOperationalSummary())
        .thenThrow(new RestClientException("notification unavailable"));
    when(supportInquiryRepository.countByStatusIn(PENDING_STATUSES)).thenReturn(4L);

    scheduler.sync();

    verify(projectionSyncService, never())
        .syncOperational(eq("notification"), anyLong(), anyLong(), any());
    verify(projectionSyncService).syncOperational("support-inquiry", 0, 4, NOW);
  }

  @Test
  void sync_shouldRetryUncommittedOperationalSnapshotOnNextRun() {
    when(notificationClient.getOperationalSummary())
        .thenReturn(new ExternalNotificationOperationalSummary(3));
    when(supportInquiryRepository.countByStatusIn(PENDING_STATUSES)).thenReturn(2L);
    doThrow(new IllegalStateException("outbox unavailable"))
        .doNothing()
        .when(projectionSyncService)
        .syncOperational("notification", 3, 0, NOW);

    scheduler.sync();
    scheduler.sync();

    verify(projectionSyncService, times(2)).syncOperational("notification", 3, 0, NOW);
    verify(projectionSyncService).syncOperational("support-inquiry", 0, 2, NOW);
  }
}
