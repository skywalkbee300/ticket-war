package com.ticketwar.backend.bookingops.controller;

import com.ticketwar.backend.bookingops.dto.AdminApprovalDecisionRequestDto;
import com.ticketwar.backend.bookingops.dto.AdminApprovalListResponseDto;
import com.ticketwar.backend.bookingops.dto.AdminApprovalRequestDto;
import com.ticketwar.backend.bookingops.dto.AdminApprovalResponseDto;
import com.ticketwar.backend.bookingops.dto.AdminBookingCalendarItemResponseDto;
import com.ticketwar.backend.bookingops.dto.AdminBookingCalendarResponseDto;
import com.ticketwar.backend.bookingops.dto.AdminBookingCalendarUpdateRequestDto;
import com.ticketwar.backend.bookingops.dto.AdminBookingOpsContentRequestDto;
import com.ticketwar.backend.bookingops.dto.AdminBookingOpsNoticeRequestDto;
import com.ticketwar.backend.bookingops.dto.AdminCsvJobListResponseDto;
import com.ticketwar.backend.bookingops.dto.AdminCsvJobResponseDto;
import com.ticketwar.backend.bookingops.dto.AdminCsvPreviewRequestDto;
import com.ticketwar.backend.bookingops.dto.BookingOpsContentListResponseDto;
import com.ticketwar.backend.bookingops.dto.BookingOpsContentResponseDto;
import com.ticketwar.backend.bookingops.dto.BookingOpsNoticeListResponseDto;
import com.ticketwar.backend.bookingops.dto.BookingOpsNoticeResponseDto;
import com.ticketwar.backend.bookingops.service.BookingOpsGovernanceService;
import com.ticketwar.backend.global.security.AdminAuthorizationService;
import com.ticketwar.backend.global.security.Role;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/booking-ops")
public class BookingOpsGovernanceAdminController {

  private final BookingOpsGovernanceService bookingOpsGovernanceService;
  private final AdminAuthorizationService adminAuthorizationService;

  public BookingOpsGovernanceAdminController(
      BookingOpsGovernanceService bookingOpsGovernanceService,
      AdminAuthorizationService adminAuthorizationService) {
    this.bookingOpsGovernanceService = bookingOpsGovernanceService;
    this.adminAuthorizationService = adminAuthorizationService;
  }

  @GetMapping("/calendar")
  public ResponseEntity<AdminBookingCalendarResponseDto> getCalendar(
      Authentication authentication) {
    adminAuthorizationService.requireAny(
        authentication, Role.GAME_ADMIN, Role.POLICY_ADMIN, Role.OPS_ADMIN, Role.AUDITOR);
    return ResponseEntity.ok(bookingOpsGovernanceService.getBookingCalendar());
  }

  @PutMapping("/calendar/{gameId}")
  public ResponseEntity<AdminBookingCalendarItemResponseDto> updateCalendar(
      @AuthenticationPrincipal Long adminId,
      Authentication authentication,
      @PathVariable Long gameId,
      @Valid @RequestBody AdminBookingCalendarUpdateRequestDto request) {
    adminAuthorizationService.requireAny(authentication, Role.GAME_ADMIN, Role.POLICY_ADMIN);
    String actorRole =
        adminAuthorizationService.resolveActorRole(
            authentication, Role.GAME_ADMIN, Role.POLICY_ADMIN);
    return ResponseEntity.ok(
        bookingOpsGovernanceService.updateBookingSchedule(adminId, actorRole, gameId, request));
  }

  @GetMapping("/notices")
  public ResponseEntity<BookingOpsNoticeListResponseDto> getNotices(Authentication authentication) {
    adminAuthorizationService.requireAny(
        authentication, Role.OPS_ADMIN, Role.GAME_ADMIN, Role.POLICY_ADMIN, Role.AUDITOR);
    return ResponseEntity.ok(bookingOpsGovernanceService.getAdminNotices());
  }

  @PostMapping("/notices")
  public ResponseEntity<BookingOpsNoticeResponseDto> createNotice(
      @AuthenticationPrincipal Long adminId,
      Authentication authentication,
      @Valid @RequestBody AdminBookingOpsNoticeRequestDto request) {
    adminAuthorizationService.requireAny(authentication, Role.OPS_ADMIN, Role.GAME_ADMIN);
    String actorRole =
        adminAuthorizationService.resolveActorRole(authentication, Role.OPS_ADMIN, Role.GAME_ADMIN);
    return ResponseEntity.ok(bookingOpsGovernanceService.createNotice(adminId, actorRole, request));
  }

  @PutMapping("/notices/{noticeId}")
  public ResponseEntity<BookingOpsNoticeResponseDto> updateNotice(
      @AuthenticationPrincipal Long adminId,
      Authentication authentication,
      @PathVariable Long noticeId,
      @Valid @RequestBody AdminBookingOpsNoticeRequestDto request) {
    adminAuthorizationService.requireAny(authentication, Role.OPS_ADMIN, Role.GAME_ADMIN);
    String actorRole =
        adminAuthorizationService.resolveActorRole(authentication, Role.OPS_ADMIN, Role.GAME_ADMIN);
    return ResponseEntity.ok(
        bookingOpsGovernanceService.updateNotice(adminId, actorRole, noticeId, request));
  }

  @GetMapping("/contents")
  public ResponseEntity<BookingOpsContentListResponseDto> getContents(
      Authentication authentication) {
    adminAuthorizationService.requireAny(
        authentication, Role.OPS_ADMIN, Role.GAME_ADMIN, Role.SEAT_ADMIN, Role.AUDITOR);
    return ResponseEntity.ok(bookingOpsGovernanceService.getAdminContents());
  }

  @PostMapping("/contents")
  public ResponseEntity<BookingOpsContentResponseDto> createContent(
      @AuthenticationPrincipal Long adminId,
      Authentication authentication,
      @Valid @RequestBody AdminBookingOpsContentRequestDto request) {
    adminAuthorizationService.requireAny(authentication, Role.OPS_ADMIN, Role.SEAT_ADMIN);
    String actorRole =
        adminAuthorizationService.resolveActorRole(authentication, Role.OPS_ADMIN, Role.SEAT_ADMIN);
    return ResponseEntity.ok(
        bookingOpsGovernanceService.createContent(adminId, actorRole, request));
  }

  @PutMapping("/contents/{contentId}")
  public ResponseEntity<BookingOpsContentResponseDto> updateContent(
      @AuthenticationPrincipal Long adminId,
      Authentication authentication,
      @PathVariable Long contentId,
      @Valid @RequestBody AdminBookingOpsContentRequestDto request) {
    adminAuthorizationService.requireAny(authentication, Role.OPS_ADMIN, Role.SEAT_ADMIN);
    String actorRole =
        adminAuthorizationService.resolveActorRole(authentication, Role.OPS_ADMIN, Role.SEAT_ADMIN);
    return ResponseEntity.ok(
        bookingOpsGovernanceService.updateContent(adminId, actorRole, contentId, request));
  }

  @GetMapping("/approvals")
  public ResponseEntity<AdminApprovalListResponseDto> getApprovals(
      Authentication authentication, @RequestParam(required = false) String status) {
    adminAuthorizationService.requireAny(
        authentication,
        Role.OPS_ADMIN,
        Role.GAME_ADMIN,
        Role.POLICY_ADMIN,
        Role.SEAT_ADMIN,
        Role.AUDITOR);
    return ResponseEntity.ok(bookingOpsGovernanceService.getApprovals(status));
  }

  @PostMapping("/approvals")
  public ResponseEntity<AdminApprovalResponseDto> createApproval(
      @AuthenticationPrincipal Long adminId,
      Authentication authentication,
      @Valid @RequestBody AdminApprovalRequestDto request) {
    adminAuthorizationService.requireAny(
        authentication, Role.GAME_ADMIN, Role.POLICY_ADMIN, Role.SEAT_ADMIN);
    String actorRole =
        adminAuthorizationService.resolveActorRole(
            authentication, Role.GAME_ADMIN, Role.POLICY_ADMIN, Role.SEAT_ADMIN);
    return ResponseEntity.ok(
        bookingOpsGovernanceService.createApprovalRequest(adminId, actorRole, request));
  }

  @PostMapping("/approvals/{approvalId}/approve")
  public ResponseEntity<AdminApprovalResponseDto> approve(
      @AuthenticationPrincipal Long adminId,
      Authentication authentication,
      @PathVariable Long approvalId,
      @Valid @RequestBody AdminApprovalDecisionRequestDto request) {
    adminAuthorizationService.requireAny(authentication, Role.OPS_ADMIN, Role.POLICY_ADMIN);
    String actorRole =
        adminAuthorizationService.resolveActorRole(
            authentication, Role.OPS_ADMIN, Role.POLICY_ADMIN);
    return ResponseEntity.ok(
        bookingOpsGovernanceService.approve(adminId, actorRole, approvalId, request));
  }

  @PostMapping("/approvals/{approvalId}/reject")
  public ResponseEntity<AdminApprovalResponseDto> reject(
      @AuthenticationPrincipal Long adminId,
      Authentication authentication,
      @PathVariable Long approvalId,
      @Valid @RequestBody AdminApprovalDecisionRequestDto request) {
    adminAuthorizationService.requireAny(authentication, Role.OPS_ADMIN, Role.POLICY_ADMIN);
    String actorRole =
        adminAuthorizationService.resolveActorRole(
            authentication, Role.OPS_ADMIN, Role.POLICY_ADMIN);
    return ResponseEntity.ok(
        bookingOpsGovernanceService.reject(adminId, actorRole, approvalId, request));
  }

  @PostMapping("/approvals/{approvalId}/apply")
  public ResponseEntity<AdminApprovalResponseDto> apply(
      @AuthenticationPrincipal Long adminId,
      Authentication authentication,
      @PathVariable Long approvalId) {
    adminAuthorizationService.requireAny(authentication, Role.OPS_ADMIN, Role.POLICY_ADMIN);
    String actorRole =
        adminAuthorizationService.resolveActorRole(
            authentication, Role.OPS_ADMIN, Role.POLICY_ADMIN);
    return ResponseEntity.ok(bookingOpsGovernanceService.apply(adminId, actorRole, approvalId));
  }

  @PostMapping("/csv/preview")
  public ResponseEntity<AdminCsvJobResponseDto> previewCsv(
      @AuthenticationPrincipal Long adminId,
      Authentication authentication,
      @Valid @RequestBody AdminCsvPreviewRequestDto request) {
    adminAuthorizationService.requireAny(
        authentication, Role.OPS_ADMIN, Role.GAME_ADMIN, Role.POLICY_ADMIN, Role.SEAT_ADMIN);
    String actorRole =
        adminAuthorizationService.resolveActorRole(
            authentication, Role.OPS_ADMIN, Role.GAME_ADMIN, Role.POLICY_ADMIN, Role.SEAT_ADMIN);
    return ResponseEntity.ok(bookingOpsGovernanceService.previewCsv(adminId, actorRole, request));
  }

  @GetMapping("/csv")
  public ResponseEntity<AdminCsvJobListResponseDto> getCsvJobs(Authentication authentication) {
    adminAuthorizationService.requireAny(
        authentication,
        Role.OPS_ADMIN,
        Role.GAME_ADMIN,
        Role.POLICY_ADMIN,
        Role.SEAT_ADMIN,
        Role.AUDITOR);
    return ResponseEntity.ok(bookingOpsGovernanceService.getCsvJobs());
  }

  @GetMapping("/csv/{jobId}/download")
  public ResponseEntity<String> downloadCsvReport(
      Authentication authentication, @PathVariable Long jobId) {
    adminAuthorizationService.requireAny(
        authentication,
        Role.OPS_ADMIN,
        Role.GAME_ADMIN,
        Role.POLICY_ADMIN,
        Role.SEAT_ADMIN,
        Role.AUDITOR);
    String csv = bookingOpsGovernanceService.downloadCsvJobReport(jobId);
    return ResponseEntity.ok()
        .contentType(MediaType.parseMediaType("text/csv"))
        .header(
            HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"booking-ops-csv-report.csv\"")
        .body(csv);
  }

  @PostMapping("/csv/{jobId}/apply")
  public ResponseEntity<AdminCsvJobResponseDto> applyCsv(
      @AuthenticationPrincipal Long adminId,
      Authentication authentication,
      @PathVariable Long jobId) {
    adminAuthorizationService.requireAny(
        authentication, Role.OPS_ADMIN, Role.GAME_ADMIN, Role.POLICY_ADMIN, Role.SEAT_ADMIN);
    String actorRole =
        adminAuthorizationService.resolveActorRole(
            authentication, Role.OPS_ADMIN, Role.GAME_ADMIN, Role.POLICY_ADMIN, Role.SEAT_ADMIN);
    return ResponseEntity.ok(bookingOpsGovernanceService.applyCsv(adminId, actorRole, jobId));
  }
}
