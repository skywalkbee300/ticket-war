package com.ticketwar.backend.membership.entity;

import java.util.Arrays;

public enum MembershipTeam {
  DOOSAN("두산 베어스"),
  LG("LG 트윈스"),
  SSG("SSG 랜더스"),
  KT("kt wiz"),
  KIWOOM("키움 히어로즈"),
  SAMSUNG("삼성 라이온즈"),
  LOTTE("롯데 자이언츠"),
  KIA("KIA 타이거즈"),
  HANWHA("한화 이글스"),
  NC("NC 다이노스");

  private final String teamName;

  MembershipTeam(String teamName) {
    this.teamName = teamName;
  }

  public String teamName() {
    return teamName;
  }

  public static MembershipTeam fromCode(String code) {
    return Arrays.stream(values()).filter(t -> t.name().equals(code)).findFirst().orElse(null);
  }
}
