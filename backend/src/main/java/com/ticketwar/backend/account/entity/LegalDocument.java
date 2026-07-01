package com.ticketwar.backend.account.entity;

import com.ticketwar.backend.global.entity.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

@Entity
@Table(name = "legal_documents")
public class LegalDocument extends BaseTimeEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 40)
  private LegalDocumentType documentType;

  @Column(nullable = false, length = 40)
  private String version;

  @Column(nullable = false, length = 120)
  private String title;

  @Column(columnDefinition = "TEXT")
  private String summary;

  @Column(nullable = false)
  private boolean required;

  @Column(nullable = false)
  private boolean active;

  @Column(nullable = false)
  private OffsetDateTime effectiveAt;

  protected LegalDocument() {}

  public Long getId() {
    return id;
  }

  public LegalDocumentType getDocumentType() {
    return documentType;
  }

  public String getVersion() {
    return version;
  }

  public String getTitle() {
    return title;
  }

  public String getSummary() {
    return summary;
  }

  public boolean isRequired() {
    return required;
  }

  public boolean isActive() {
    return active;
  }

  public OffsetDateTime getEffectiveAt() {
    return effectiveAt;
  }
}
