package com.ticketwar.backend.game.entity;

import com.ticketwar.backend.global.entity.BaseTimeEntity;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "stadium_seat_templates")
public class StadiumSeatTemplate extends BaseTimeEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false, length = 120, unique = true)
  private String name;

  @Column(nullable = false, length = 120)
  private String stadiumName;

  @Column(length = 500)
  private String description;

  @Column(nullable = false)
  private boolean active;

  @OneToMany(mappedBy = "template", cascade = CascadeType.ALL, orphanRemoval = true)
  @OrderBy("section asc, rowStart asc, seatStart asc")
  private List<StadiumSeatTemplateRule> rules = new ArrayList<>();

  @Version
  @Column(nullable = false)
  private Long version;

  protected StadiumSeatTemplate() {}

  public static StadiumSeatTemplate create(
      String name, String stadiumName, String description, boolean active) {
    StadiumSeatTemplate template = new StadiumSeatTemplate();
    template.name = name;
    template.stadiumName = stadiumName;
    template.description = description;
    template.active = active;
    return template;
  }

  public Long getId() {
    return id;
  }

  public String getName() {
    return name;
  }

  public String getStadiumName() {
    return stadiumName;
  }

  public String getDescription() {
    return description;
  }

  public boolean isActive() {
    return active;
  }

  public List<StadiumSeatTemplateRule> getRules() {
    return rules;
  }

  public Long getVersion() {
    return version;
  }

  public void update(String name, String stadiumName, String description, boolean active) {
    this.name = name;
    this.stadiumName = stadiumName;
    this.description = description;
    this.active = active;
  }

  public void replaceRules(List<StadiumSeatTemplateRule> nextRules) {
    this.rules.clear();
    for (StadiumSeatTemplateRule rule : nextRules) {
      addRule(rule);
    }
  }

  public void addRule(StadiumSeatTemplateRule rule) {
    rule.assignTemplate(this);
    this.rules.add(rule);
  }
}
