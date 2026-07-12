package com.ticketwar.backend.integration.reportingservice;

import com.ticketwar.backend.integration.notificationservice.ExternalNotificationOperationalSummary;
import com.ticketwar.backend.integration.notificationservice.ExternalNotificationServiceClient;
import com.ticketwar.backend.supportinquiry.entity.SupportInquiryStatus;
import com.ticketwar.backend.supportinquiry.repository.SupportInquiryRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class ReportingOperationalProjectionScheduler {

  private static final Logger log =
      LoggerFactory.getLogger(ReportingOperationalProjectionScheduler.class);

  private final ExternalReportingServiceProperties reportingProperties;
  private final ExternalNotificationServiceClient notificationClient;
  private final SupportInquiryRepository supportInquiryRepository;
  private final ReportingProjectionSyncService projectionSyncService;
  private final Clock clock;
  private final AtomicLong lastNotificationFailures = new AtomicLong(Long.MIN_VALUE);
  private final AtomicLong lastPendingInquiries = new AtomicLong(Long.MIN_VALUE);

  public ReportingOperationalProjectionScheduler(
      ExternalReportingServiceProperties reportingProperties,
      ExternalNotificationServiceClient notificationClient,
      SupportInquiryRepository supportInquiryRepository,
      ReportingProjectionSyncService projectionSyncService,
      Clock clock) {
    this.reportingProperties = reportingProperties;
    this.notificationClient = notificationClient;
    this.supportInquiryRepository = supportInquiryRepository;
    this.projectionSyncService = projectionSyncService;
    this.clock = clock;
  }

  @Scheduled(fixedDelayString = "${app.reporting.operational-sync-ms:30000}")
  public void sync() {
    if (!reportingProperties.isProjectionSyncEnabled()) {
      return;
    }
    OffsetDateTime now = OffsetDateTime.now(clock);
    syncNotificationFailures(now);
    syncPendingInquiries(now);
  }

  private void syncNotificationFailures(OffsetDateTime now) {
    try {
      ExternalNotificationOperationalSummary summary = notificationClient.getOperationalSummary();
      if (summary != null && lastNotificationFailures.get() != summary.failureCount()) {
        projectionSyncService.syncOperational("notification", summary.failureCount(), 0, now);
        lastNotificationFailures.set(summary.failureCount());
      }
    } catch (RuntimeException exception) {
      log.warn(
          "Notification operational projection sync failed: reason={}", exception.getMessage());
    }
  }

  private void syncPendingInquiries(OffsetDateTime now) {
    try {
      long pending =
          supportInquiryRepository.countByStatusIn(
              List.of(SupportInquiryStatus.RECEIVED, SupportInquiryStatus.IN_PROGRESS));
      if (lastPendingInquiries.get() != pending) {
        projectionSyncService.syncOperational("support-inquiry", 0, pending, now);
        lastPendingInquiries.set(pending);
      }
    } catch (RuntimeException exception) {
      log.warn(
          "Support inquiry operational projection sync failed: reason={}", exception.getMessage());
    }
  }
}
