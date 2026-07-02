package com.ticketwar.backend.bookingops.entity;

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
@Table(name = "booking_ops_csv_jobs")
public class BookingOpsCsvJob {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 40)
  private BookingOpsCsvJobType jobType;

  @Column(nullable = false, length = 200)
  private String fileName;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 30)
  private BookingOpsCsvJobStatus status;

  @Column(nullable = false)
  private int totalRows;

  @Column(nullable = false)
  private int validRows;

  @Column(nullable = false)
  private int invalidRows;

  @Column(nullable = false, columnDefinition = "TEXT")
  private String previewJson;

  @Column(columnDefinition = "TEXT")
  private String failureReport;

  @Column(nullable = false)
  private int appliedRows;

  @Column(columnDefinition = "TEXT")
  private String applyReport;

  @Column private Long createdBy;

  @Column private Long appliedBy;

  @Column(nullable = false)
  private OffsetDateTime createdAt;

  @Column private OffsetDateTime appliedAt;

  protected BookingOpsCsvJob() {}

  public static BookingOpsCsvJob create(
      BookingOpsCsvJobType jobType,
      String fileName,
      BookingOpsCsvJobStatus status,
      int totalRows,
      int validRows,
      int invalidRows,
      String previewJson,
      String failureReport,
      Long createdBy,
      OffsetDateTime createdAt) {
    BookingOpsCsvJob job = new BookingOpsCsvJob();
    job.jobType = jobType;
    job.fileName = fileName;
    job.status = status;
    job.totalRows = totalRows;
    job.validRows = validRows;
    job.invalidRows = invalidRows;
    job.previewJson = previewJson;
    job.failureReport = failureReport;
    job.createdBy = createdBy;
    job.createdAt = createdAt;
    return job;
  }

  public void markApplied(
      BookingOpsCsvJobStatus status,
      int appliedRows,
      String applyReport,
      Long appliedBy,
      OffsetDateTime appliedAt) {
    this.status = status;
    this.appliedRows = appliedRows;
    this.applyReport = applyReport;
    this.appliedBy = appliedBy;
    this.appliedAt = appliedAt;
  }

  public Long getId() {
    return id;
  }

  public BookingOpsCsvJobType getJobType() {
    return jobType;
  }

  public String getFileName() {
    return fileName;
  }

  public BookingOpsCsvJobStatus getStatus() {
    return status;
  }

  public int getTotalRows() {
    return totalRows;
  }

  public int getValidRows() {
    return validRows;
  }

  public int getInvalidRows() {
    return invalidRows;
  }

  public String getPreviewJson() {
    return previewJson;
  }

  public String getFailureReport() {
    return failureReport;
  }

  public int getAppliedRows() {
    return appliedRows;
  }

  public String getApplyReport() {
    return applyReport;
  }

  public Long getCreatedBy() {
    return createdBy;
  }

  public Long getAppliedBy() {
    return appliedBy;
  }

  public OffsetDateTime getCreatedAt() {
    return createdAt;
  }

  public OffsetDateTime getAppliedAt() {
    return appliedAt;
  }
}
