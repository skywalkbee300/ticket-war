package com.ticketwar.backend.account.controller;

import com.ticketwar.backend.account.dto.AgreementStatusResponseDto;
import com.ticketwar.backend.account.dto.ChangePasswordRequestDto;
import com.ticketwar.backend.account.dto.DeactivateAccountRequestDto;
import com.ticketwar.backend.account.dto.MyAccountResponseDto;
import com.ticketwar.backend.account.dto.PasswordResetConfirmRequestDto;
import com.ticketwar.backend.account.dto.PasswordResetRequestDto;
import com.ticketwar.backend.account.dto.PasswordResetRequestResponseDto;
import com.ticketwar.backend.account.dto.UpdateAgreementRequestDto;
import com.ticketwar.backend.account.dto.UpdateMyAccountRequestDto;
import com.ticketwar.backend.account.service.AccountService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/account")
public class AccountController {

  private final AccountService accountService;

  public AccountController(AccountService accountService) {
    this.accountService = accountService;
  }

  @GetMapping("/me")
  public ResponseEntity<MyAccountResponseDto> getMe(@AuthenticationPrincipal Long userId) {
    return ResponseEntity.ok(accountService.getMyAccount(userId));
  }

  @PatchMapping("/me")
  public ResponseEntity<MyAccountResponseDto> updateMe(
      @AuthenticationPrincipal Long userId, @Valid @RequestBody UpdateMyAccountRequestDto request) {
    return ResponseEntity.ok(accountService.updateMyAccount(userId, request));
  }

  @PostMapping("/password")
  public ResponseEntity<Void> changePassword(
      @AuthenticationPrincipal Long userId, @Valid @RequestBody ChangePasswordRequestDto request) {
    accountService.changePassword(userId, request);
    return ResponseEntity.noContent().build();
  }

  @PostMapping("/password-reset/request")
  public ResponseEntity<PasswordResetRequestResponseDto> requestPasswordReset(
      @Valid @RequestBody PasswordResetRequestDto request) {
    return ResponseEntity.status(HttpStatus.ACCEPTED)
        .body(accountService.requestPasswordReset(request));
  }

  @PostMapping("/password-reset/confirm")
  public ResponseEntity<Void> confirmPasswordReset(
      @Valid @RequestBody PasswordResetConfirmRequestDto request) {
    accountService.confirmPasswordReset(request);
    return ResponseEntity.noContent().build();
  }

  @PostMapping("/logout-all")
  public ResponseEntity<Void> logoutAll(@AuthenticationPrincipal Long userId) {
    accountService.logoutAllSessions(userId);
    return ResponseEntity.noContent().build();
  }

  @PostMapping("/deactivate")
  public ResponseEntity<MyAccountResponseDto> deactivate(
      @AuthenticationPrincipal Long userId,
      @Valid @RequestBody DeactivateAccountRequestDto request) {
    return ResponseEntity.ok(accountService.deactivate(userId, request));
  }

  @GetMapping("/agreements")
  public ResponseEntity<AgreementStatusResponseDto> getAgreements(
      @AuthenticationPrincipal Long userId) {
    return ResponseEntity.ok(accountService.getAgreementStatus(userId));
  }

  @PutMapping("/agreements")
  public ResponseEntity<AgreementStatusResponseDto> updateAgreement(
      @AuthenticationPrincipal Long userId, @Valid @RequestBody UpdateAgreementRequestDto request) {
    return ResponseEntity.ok(accountService.updateAgreement(userId, request));
  }
}
