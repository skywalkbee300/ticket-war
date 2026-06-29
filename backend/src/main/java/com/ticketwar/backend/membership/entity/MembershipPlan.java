package com.ticketwar.backend.membership.entity;

import com.ticketwar.backend.global.entity.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "membership_plans")
public class MembershipPlan extends BaseTimeEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false, unique = true, length = 60)
  private String code;

  @Column(nullable = false, length = 120)
  private String name;

  @Column(length = 500)
  private String description;

  @Column(nullable = false)
  private Integer price;

  @Column(nullable = false)
  private Integer durationDays;

  @Column(nullable = false)
  private Boolean active;

  protected MembershipPlan() {}

  private MembershipPlan(
      String code,
      String name,
      String description,
      Integer price,
      Integer durationDays,
      Boolean active) {
    this.code = code;
    this.name = name;
    this.description = description;
    this.price = price == null ? 0 : price;
    this.durationDays = durationDays == null ? 365 : durationDays;
    this.active = active == null ? Boolean.TRUE : active;
  }

  public static MembershipPlan create(
      String code,
      String name,
      String description,
      Integer price,
      Integer durationDays,
      Boolean active) {
    return new MembershipPlan(code, name, description, price, durationDays, active);
  }

  public Long getId() {
    return id;
  }

  public String getCode() {
    return code;
  }

  public String getName() {
    return name;
  }

  public String getDescription() {
    return description;
  }

  public Integer getPrice() {
    return price;
  }

  public Integer getDurationDays() {
    return durationDays;
  }

  public Boolean getActive() {
    return active;
  }
}
