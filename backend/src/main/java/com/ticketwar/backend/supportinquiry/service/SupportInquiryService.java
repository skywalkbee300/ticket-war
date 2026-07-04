package com.ticketwar.backend.supportinquiry.service;

import com.ticketwar.backend.admin.audit.service.AdminAuditLogService;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import com.ticketwar.backend.global.security.AdminAuthorizationService;
import com.ticketwar.backend.global.security.Role;
import com.ticketwar.backend.integration.notification.NotificationRequestPort;
import com.ticketwar.backend.supportinquiry.dto.SupportInquiryAnswerRequestDto;
import com.ticketwar.backend.supportinquiry.dto.SupportInquiryCreateRequestDto;
import com.ticketwar.backend.supportinquiry.dto.SupportInquiryItemResponseDto;
import com.ticketwar.backend.supportinquiry.dto.SupportInquiryListResponseDto;
import com.ticketwar.backend.supportinquiry.dto.SupportInquiryStatusUpdateRequestDto;
import com.ticketwar.backend.supportinquiry.entity.SupportInquiry;
import com.ticketwar.backend.supportinquiry.entity.SupportInquiryStatus;
import com.ticketwar.backend.supportinquiry.entity.SupportInquiryType;
import com.ticketwar.backend.supportinquiry.repository.SupportInquiryRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class SupportInquiryService {

  private static final int MAX_ADMIN_SEARCH_SIZE = 100;

  private final SupportInquiryRepository supportInquiryRepository;
  private final NotificationRequestPort notificationRequestPort;
  private final AdminAuditLogService adminAuditLogService;
  private final AdminAuthorizationService adminAuthorizationService;
  private final Clock clock;

  public SupportInquiryService(
      SupportInquiryRepository supportInquiryRepository,
      NotificationRequestPort notificationRequestPort,
      AdminAuditLogService adminAuditLogService,
      AdminAuthorizationService adminAuthorizationService,
      Clock clock) {
    this.supportInquiryRepository = supportInquiryRepository;
    this.notificationRequestPort = notificationRequestPort;
    this.adminAuditLogService = adminAuditLogService;
    this.adminAuthorizationService = adminAuthorizationService;
    this.clock = clock;
  }

  public SupportInquiryItemResponseDto create(Long userId, SupportInquiryCreateRequestDto request) {
    validateUserId(userId);
    SupportInquiry inquiry =
        new SupportInquiry(
            userId,
            parseType(request.type()),
            request.subject().trim(),
            request.body().trim(),
            request.bookingReference(),
            request.ticketNumber(),
            now());
    return toResponse(supportInquiryRepository.save(inquiry));
  }

  @Transactional(readOnly = true)
  public SupportInquiryListResponseDto getMyInquiries(Long userId) {
    validateUserId(userId);
    return new SupportInquiryListResponseDto(
        supportInquiryRepository.findByUserIdOrderByCreatedAtDescIdDesc(userId).stream()
            .map(this::toResponse)
            .toList());
  }

  @Transactional(readOnly = true)
  public SupportInquiryItemResponseDto getMyInquiry(Long userId, Long inquiryId) {
    validateUserId(userId);
    return toResponse(
        supportInquiryRepository
            .findByIdAndUserId(inquiryId, userId)
            .orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND)));
  }

  @Transactional(readOnly = true)
  public SupportInquiryListResponseDto searchAdmin(
      String status, String type, String keyword, int size) {
    int normalizedSize = Math.min(Math.max(1, size), MAX_ADMIN_SEARCH_SIZE);
    return new SupportInquiryListResponseDto(
        supportInquiryRepository
            .search(
                parseNullableStatus(status),
                parseNullableType(type),
                normalizeKeyword(keyword),
                PageRequest.of(0, normalizedSize))
            .stream()
            .map(this::toResponse)
            .toList());
  }

  public SupportInquiryItemResponseDto answer(
      Long adminId,
      Authentication authentication,
      Long inquiryId,
      SupportInquiryAnswerRequestDto request) {
    SupportInquiry inquiry = getInquiry(inquiryId);
    inquiry.answer(adminId, request.response().trim(), now());
    notificationRequestPort.notifyInquiryAnswered(
        inquiry.getUserId(), inquiry.getId(), inquiry.getSubject());
    recordAdminAction(adminId, authentication, "SUPPORT_INQUIRY_ANSWERED", inquiry, "문의 답변 등록");
    return toResponse(inquiry);
  }

  public SupportInquiryItemResponseDto updateStatus(
      Long adminId,
      Authentication authentication,
      Long inquiryId,
      SupportInquiryStatusUpdateRequestDto request) {
    SupportInquiry inquiry = getInquiry(inquiryId);
    SupportInquiryStatus nextStatus = parseStatus(request.status());
    inquiry.changeStatus(nextStatus, now());
    recordAdminAction(
        adminId, authentication, "SUPPORT_INQUIRY_STATUS_CHANGED", inquiry, request.reason());
    return toResponse(inquiry);
  }

  private SupportInquiry getInquiry(Long inquiryId) {
    return supportInquiryRepository
        .findById(inquiryId)
        .orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND));
  }

  private void recordAdminAction(
      Long adminId,
      Authentication authentication,
      String action,
      SupportInquiry inquiry,
      String reason) {
    String actorRole =
        adminAuthorizationService.resolveActorRole(authentication, Role.OPS_ADMIN, Role.AUDITOR);
    adminAuditLogService.record(
        adminId,
        actorRole,
        action,
        "SUPPORT_INQUIRY",
        String.valueOf(inquiry.getId()),
        reason,
        null,
        "USER",
        String.valueOf(inquiry.getUserId()));
  }

  private SupportInquiryType parseType(String value) {
    try {
      return SupportInquiryType.valueOf(value.trim().toUpperCase());
    } catch (RuntimeException exception) {
      throw new BusinessException(CommonErrorCode.INVALID_REQUEST);
    }
  }

  private SupportInquiryStatus parseStatus(String value) {
    try {
      return SupportInquiryStatus.valueOf(value.trim().toUpperCase());
    } catch (RuntimeException exception) {
      throw new BusinessException(CommonErrorCode.INVALID_REQUEST);
    }
  }

  private SupportInquiryType parseNullableType(String value) {
    if (value == null || value.isBlank()) {
      return null;
    }
    return parseType(value);
  }

  private SupportInquiryStatus parseNullableStatus(String value) {
    if (value == null || value.isBlank()) {
      return null;
    }
    return parseStatus(value);
  }

  private String normalizeKeyword(String keyword) {
    if (keyword == null || keyword.isBlank()) {
      return null;
    }
    return keyword.trim();
  }

  private SupportInquiryItemResponseDto toResponse(SupportInquiry inquiry) {
    return new SupportInquiryItemResponseDto(
        inquiry.getId(),
        inquiry.getUserId(),
        inquiry.getType().name(),
        inquiry.getStatus().name(),
        inquiry.getSubject(),
        inquiry.getBody(),
        inquiry.getBookingReference(),
        inquiry.getTicketNumber(),
        inquiry.getAdminResponse(),
        inquiry.getAnsweredBy(),
        inquiry.getAnsweredAt(),
        inquiry.getClosedAt(),
        inquiry.getCreatedAt(),
        inquiry.getUpdatedAt());
  }

  private void validateUserId(Long userId) {
    if (userId == null) {
      throw new BusinessException(CommonErrorCode.UNAUTHORIZED);
    }
  }

  private OffsetDateTime now() {
    return OffsetDateTime.now(clock);
  }
}
