package com.ticketwar.notificationservice.user.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

@Entity
@Table(name = "notification_user_contacts")
public class UserAccount {

  @Id private Long id;

  @Column(nullable = false, length = 120)
  private String email;

  @Column(length = 30)
  private String phoneNumber;

  @Column(nullable = false)
  private OffsetDateTime updatedAt;

  protected UserAccount() {}

  public UserAccount(Long id, String email, String phoneNumber, OffsetDateTime updatedAt) {
    this.id = id;
    updateContact(email, phoneNumber, updatedAt);
  }

  public void updateContact(String email, String phoneNumber, OffsetDateTime updatedAt) {
    if (email == null || email.isBlank()) {
      throw new IllegalArgumentException("Notification contact email is required.");
    }
    this.email = email.trim();
    this.phoneNumber = phoneNumber == null || phoneNumber.isBlank() ? null : phoneNumber.trim();
    this.updatedAt = updatedAt;
  }

  public Long getId() {
    return id;
  }

  public String getEmail() {
    return email;
  }

  public String getPhoneNumber() {
    return phoneNumber;
  }

  public OffsetDateTime getUpdatedAt() {
    return updatedAt;
  }
}
