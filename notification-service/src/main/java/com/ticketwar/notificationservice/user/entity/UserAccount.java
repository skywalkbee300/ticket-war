package com.ticketwar.notificationservice.user.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "notification_user_contacts")
public class UserAccount {

  @Id private Long id;

  @Column(nullable = false, length = 120)
  private String email;

  @Column(length = 30)
  private String phoneNumber;

  protected UserAccount() {}

  public Long getId() {
    return id;
  }

  public String getEmail() {
    return email;
  }

  public String getPhoneNumber() {
    return phoneNumber;
  }
}
