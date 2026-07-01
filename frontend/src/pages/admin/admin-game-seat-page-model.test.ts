import { describe, expect, it } from "vitest";
import {
  parseSeatRows,
  parseTemplateRuleRows,
  toFormState,
  toGameStatusLabel,
} from "./admin-game-seat-page-model";

describe("admin game seat page model", () => {
  it("parses seat rows with and without seat id", () => {
    expect(parseSeatRows("1루,A,1,R,120000\n9,3루,B,2,S,90000")).toEqual([
      { section: "1루", rowLabel: "A", seatNumber: 1, grade: "R", price: 120000 },
      { seatId: 9, section: "3루", rowLabel: "B", seatNumber: 2, grade: "S", price: 90000 },
    ]);
  });

  it("rejects invalid seat rows", () => {
    expect(() => parseSeatRows("1루,A,1,X,120000")).toThrow(
      "grade는 VIP, R, S, A, B 중 하나여야 합니다."
    );
  });

  it("parses template rule rows", () => {
    expect(parseTemplateRuleRows("1루,1,2,1,10,R,120000")).toEqual([
      {
        section: "1루",
        rowStart: 1,
        rowEnd: 2,
        seatStart: 1,
        seatEnd: 10,
        grade: "R",
        price: 120000,
      },
    ]);
  });

  it("maps game status and form state", () => {
    expect(toGameStatusLabel("POSTPONED")).toBe("연기");
    expect(
      toFormState({
        gameId: 1,
        homeTeam: "홈",
        awayTeam: "원정",
        startsAt: "2026-07-01T10:00:00.000Z",
        stadiumName: "잠실",
        status: "SCHEDULED",
        statusReason: null,
      })
    ).toMatchObject({ homeTeam: "홈", awayTeam: "원정", stadiumName: "잠실" });
  });
});
