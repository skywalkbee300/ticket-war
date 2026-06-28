package com.ticketwar.backend.game.entity;

import com.ticketwar.backend.global.entity.BaseTimeEntity;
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
import jakarta.persistence.Version;

@Entity
@Table(name = "stadium_seat_template_rules")
public class StadiumSeatTemplateRule extends BaseTimeEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "template_id", nullable = false)
  private StadiumSeatTemplate template;

  @Column(nullable = false, length = 30)
  private String section;

  @Column(nullable = false)
  private Integer rowStart;

  @Column(nullable = false)
  private Integer rowEnd;

  @Column(nullable = false)
  private Integer seatStart;

  @Column(nullable = false)
  private Integer seatEnd;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 30)
  private SeatGrade grade;

  @Column(nullable = false)
  private Integer price;

  @Version
  @Column(nullable = false)
  private Long version;

  protected StadiumSeatTemplateRule() {}

  public static StadiumSeatTemplateRule create(
      String section,
      Integer rowStart,
      Integer rowEnd,
      Integer seatStart,
      Integer seatEnd,
      SeatGrade grade,
      Integer price) {
    StadiumSeatTemplateRule rule = new StadiumSeatTemplateRule();
    rule.section = section;
    rule.rowStart = rowStart;
    rule.rowEnd = rowEnd;
    rule.seatStart = seatStart;
    rule.seatEnd = seatEnd;
    rule.grade = grade;
    rule.price = price;
    return rule;
  }

  void assignTemplate(StadiumSeatTemplate template) {
    this.template = template;
  }

  public Long getId() {
    return id;
  }

  public StadiumSeatTemplate getTemplate() {
    return template;
  }

  public String getSection() {
    return section;
  }

  public Integer getRowStart() {
    return rowStart;
  }

  public Integer getRowEnd() {
    return rowEnd;
  }

  public Integer getSeatStart() {
    return seatStart;
  }

  public Integer getSeatEnd() {
    return seatEnd;
  }

  public SeatGrade getGrade() {
    return grade;
  }

  public Integer getPrice() {
    return price;
  }

  public Long getVersion() {
    return version;
  }

  public int seatCount() {
    return (rowEnd - rowStart + 1) * (seatEnd - seatStart + 1);
  }
}
