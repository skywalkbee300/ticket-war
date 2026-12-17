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

  @Column(nullable = false, length = 20)
  private String teamCode;

  public String getTeamCode() {
    return teamCode;
  }

  public String getTeamName() {
    MembershipTeam team = MembershipTeam.fromCode(teamCode);
    return team == null ? null : team.teamName();
  }

  public static MembershipPlan createForTeam(
      String code,
      String name,
      String description,
      Integer price,
      Integer durationDays,
      Boolean active,
      MembershipTeam team) {
    if (team == null
        || !(team.name() + "_PRESALE_BASIC").equals(code)
            && !(team.name() + "_SEASON_TICKET_MEMBERSHIP").equals(code)) {
      throw new IllegalArgumentException("Membership must belong to a matching club plan.");
    }
    MembershipPlan plan = new MembershipPlan(code, name, description, price, durationDays, active);
    plan.teamCode = team.name();
    return plan;
  }

  public boolean appliesToHomeTeam(String homeTeam) {
    return getTeamName() != null && getTeamName().equals(homeTeam);
  }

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
