package com.ticketwar.backend.reporting.entity;

import com.ticketwar.backend.game.entity.Game;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

@Entity
@Table(name = "game_settlements")
public class GameSettlement {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @OneToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "game_id", nullable = false, unique = true)
  private Game game;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 30)
  private SettlementStatus status;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 30)
  private SettlementValidationStatus validationStatus;

  @Column(nullable = false)
  private int blockingIssueCount;

  @Column(nullable = false)
  private int warningIssueCount;

  @Column(length = 500)
  private String validationMessage;

  @Column private Long closedBy;

  @Column private OffsetDateTime closedAt;

  @Column private Long reopenedBy;

  @Column private OffsetDateTime reopenedAt;

  @Column(length = 500)
  private String reason;

  @Column(nullable = false)
  private OffsetDateTime createdAt;

  @Column(nullable = false)
  private OffsetDateTime updatedAt;

  protected GameSettlement() {}

  public static GameSettlement open(Game game, OffsetDateTime now) {
    GameSettlement settlement = new GameSettlement();
    settlement.game = game;
    settlement.status = SettlementStatus.OPEN;
    settlement.validationStatus = SettlementValidationStatus.WARNING;
    settlement.validationMessage = "정산 검증이 아직 수행되지 않았습니다.";
    settlement.createdAt = now;
    settlement.updatedAt = now;
    return settlement;
  }

  public Long getId() {
    return id;
  }

  public Game getGame() {
    return game;
  }

  public SettlementStatus getStatus() {
    return status;
  }

  public SettlementValidationStatus getValidationStatus() {
    return validationStatus;
  }

  public int getBlockingIssueCount() {
    return blockingIssueCount;
  }

  public int getWarningIssueCount() {
    return warningIssueCount;
  }

  public String getValidationMessage() {
    return validationMessage;
  }

  public Long getClosedBy() {
    return closedBy;
  }

  public OffsetDateTime getClosedAt() {
    return closedAt;
  }

  public Long getReopenedBy() {
    return reopenedBy;
  }

  public OffsetDateTime getReopenedAt() {
    return reopenedAt;
  }

  public String getReason() {
    return reason;
  }

  public OffsetDateTime getUpdatedAt() {
    return updatedAt;
  }

  public void updateValidation(
      SettlementValidationStatus validationStatus,
      int blockingIssueCount,
      int warningIssueCount,
      String validationMessage,
      OffsetDateTime now) {
    this.validationStatus = validationStatus;
    this.blockingIssueCount = blockingIssueCount;
    this.warningIssueCount = warningIssueCount;
    this.validationMessage = normalize(validationMessage);
    if (status != SettlementStatus.CLOSED
        && validationStatus == SettlementValidationStatus.BLOCKED) {
      this.status = SettlementStatus.VALIDATION_REQUIRED;
    }
    if (status == SettlementStatus.VALIDATION_REQUIRED
        && validationStatus != SettlementValidationStatus.BLOCKED) {
      this.status = SettlementStatus.OPEN;
    }
    this.updatedAt = now;
  }

  public void close(Long adminId, String reason, OffsetDateTime now) {
    this.status = SettlementStatus.CLOSED;
    this.validationStatus = SettlementValidationStatus.PASS;
    this.blockingIssueCount = 0;
    this.validationMessage = "정산 마감이 완료되었습니다.";
    this.closedBy = adminId;
    this.closedAt = now;
    this.reopenedBy = null;
    this.reopenedAt = null;
    this.reason = normalize(reason);
    this.updatedAt = now;
  }

  public void reopen(Long adminId, String reason, OffsetDateTime now) {
    this.status = SettlementStatus.REOPENED;
    this.reopenedBy = adminId;
    this.reopenedAt = now;
    this.reason = normalize(reason);
    this.updatedAt = now;
  }

  private String normalize(String value) {
    if (value == null || value.isBlank()) {
      return null;
    }
    String normalized = value.trim();
    return normalized.length() > 500 ? normalized.substring(0, 500) : normalized;
  }
}
