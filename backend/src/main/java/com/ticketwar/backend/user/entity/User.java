package com.ticketwar.backend.user.entity;

import com.ticketwar.backend.global.entity.BaseTimeEntity;
import com.ticketwar.backend.global.security.Role;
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
@Table(name = "users")
public class User extends BaseTimeEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false, unique = true, length = 120)
  private String email;

  @Column(nullable = false, length = 255)
  private String password;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private Role role;

  @Column(length = 80)
  private String displayName;

  @Column(length = 30)
  private String phoneNumber;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private UserStatus status = UserStatus.ACTIVE;

  private OffsetDateTime deactivatedAt;

  @Column(length = 255)
  private String deactivationReason;

  protected User() {}

  public User(String email, String password, Role role) {
    this.email = email;
    this.password = password;
    this.role = role;
    this.status = UserStatus.ACTIVE;
  }

  public Long getId() {
    return id;
  }

  public String getEmail() {
    return email;
  }

  public String getPassword() {
    return password;
  }

  public Role getRole() {
    return role;
  }

  public String getDisplayName() {
    return displayName;
  }

  public String getPhoneNumber() {
    return phoneNumber;
  }

  public UserStatus getStatus() {
    return status;
  }

  public OffsetDateTime getDeactivatedAt() {
    return deactivatedAt;
  }

  public String getDeactivationReason() {
    return deactivationReason;
  }

  public boolean isActive() {
    return status == UserStatus.ACTIVE;
  }

  public void updateProfile(String displayName, String phoneNumber) {
    this.displayName = normalize(displayName);
    this.phoneNumber = normalize(phoneNumber);
  }

  public void changePassword(String encodedPassword) {
    this.password = encodedPassword;
  }

  public void changeRole(Role role) {
    this.role = role;
  }

  public void deactivate(String reason, OffsetDateTime now) {
    this.status = UserStatus.INACTIVE;
    this.deactivatedAt = now;
    this.deactivationReason = normalize(reason);
  }

  public void maskPersonalData(String maskedEmail, String encodedPassword, OffsetDateTime now) {
    this.email = maskedEmail;
    this.password = encodedPassword;
    this.displayName = null;
    this.phoneNumber = null;
    this.status = UserStatus.DELETED;
    this.deactivatedAt = now;
    this.deactivationReason = "USER_DELETED";
  }

  private static String normalize(String value) {
    if (value == null || value.isBlank()) {
      return null;
    }
    return value.trim();
  }
}
