package com.ticketwar.backend.account.entity;

import com.ticketwar.backend.global.entity.BaseTimeEntity;
import com.ticketwar.backend.user.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

@Entity
@Table(name = "user_agreement_consents")
public class UserAgreementConsent extends BaseTimeEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "user_id", nullable = false)
  private User user;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 40)
  private LegalDocumentType documentType;

  @Column(nullable = false, length = 40)
  private String version;

  @Column(nullable = false)
  private boolean agreed;

  @Column(nullable = false, length = 40)
  private String source;

  @Column(nullable = false)
  private OffsetDateTime agreedAt;

  protected UserAgreementConsent() {}

  public UserAgreementConsent(
      User user,
      LegalDocumentType documentType,
      String version,
      boolean agreed,
      String source,
      OffsetDateTime agreedAt) {
    this.user = user;
    this.documentType = documentType;
    this.version = version;
    this.agreed = agreed;
    this.source = source;
    this.agreedAt = agreedAt;
  }

  public Long getId() {
    return id;
  }

  public LegalDocumentType getDocumentType() {
    return documentType;
  }

  public String getVersion() {
    return version;
  }

  public boolean isAgreed() {
    return agreed;
  }

  public String getSource() {
    return source;
  }

  public OffsetDateTime getAgreedAt() {
    return agreedAt;
  }
}
