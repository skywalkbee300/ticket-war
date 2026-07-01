import { describe, expect, it } from "vitest";
import type { SeatItem } from "./types";
import {
  filterAndSortSeats,
  findAdjacentSeatRecommendations,
  getSeatFilterOptions,
  getSelectedSeatSummary,
  groupSeatsBySectionRow,
} from "./seat-selection";

function seat(overrides: Partial<SeatItem>): SeatItem {
  return {
    seatId: 1,
    section: "A",
    rowLabel: "1",
    seatNumber: 1,
    grade: "R",
    price: 100000,
    status: "AVAILABLE",
    heldByMe: false,
    holdReservationId: null,
    holdExpiresAt: null,
    ...overrides,
  };
}

describe("seat-selection helpers", () => {
  it("builds unique filter options", () => {
    const options = getSeatFilterOptions([
      seat({ section: "B", grade: "S" }),
      seat({ section: "A", grade: "R" }),
      seat({ section: "A", grade: "R" }),
    ]);

    expect(options.sections).toEqual(["A", "B"]);
    expect(options.grades).toEqual(["R", "S"]);
  });

  it("filters available seats and sorts by low price", () => {
    const seats = [
      seat({ seatId: 1, section: "A", grade: "R", price: 120000 }),
      seat({ seatId: 2, section: "A", grade: "R", price: 90000 }),
      seat({ seatId: 3, section: "B", grade: "S", price: 70000 }),
      seat({ seatId: 5, section: "A", grade: "S", price: 60000 }),
      seat({ seatId: 4, section: "A", grade: "R", status: "BOOKED", price: 50000 }),
    ];

    const result = filterAndSortSeats(seats, {
      section: "A",
      grade: "R",
      availableOnly: true,
      priceSort: "LOW_FIRST",
      minPrice: "",
      maxPrice: "",
    });

    expect(result.map((item) => item.seatId)).toEqual([2, 1]);
  });

  it("sorts filtered seats by high price", () => {
    const result = filterAndSortSeats(
      [
        seat({ seatId: 1, price: 90000 }),
        seat({ seatId: 2, price: 120000 }),
        seat({ seatId: 3, price: 100000 }),
      ],
      {
        section: "ALL",
        grade: "ALL",
        availableOnly: false,
        priceSort: "HIGH_FIRST",
        minPrice: "",
        maxPrice: "",
      }
    );

    expect(result.map((item) => item.seatId)).toEqual([2, 3, 1]);
  });

  it("filters seats by price range", () => {
    const result = filterAndSortSeats(
      [
        seat({ seatId: 1, price: 50000 }),
        seat({ seatId: 2, price: 90000 }),
        seat({ seatId: 3, price: 130000 }),
      ],
      {
        section: "ALL",
        grade: "ALL",
        availableOnly: false,
        priceSort: "NONE",
        minPrice: "80000",
        maxPrice: "120000",
      }
    );

    expect(result.map((item) => item.seatId)).toEqual([2]);
  });

  it("groups seats by section and row", () => {
    const groups = groupSeatsBySectionRow([
      seat({ seatId: 2, section: "A", rowLabel: "1", seatNumber: 2 }),
      seat({ seatId: 1, section: "A", rowLabel: "1", seatNumber: 1 }),
      seat({ seatId: 4, section: "A", rowLabel: "2", seatNumber: 1 }),
      seat({ seatId: 3, section: "B", rowLabel: "2", seatNumber: 1 }),
    ]);

    expect(groups).toHaveLength(3);
    expect(groups[0].key).toBe("A-1");
    expect(groups[0].seats.map((item) => item.seatNumber)).toEqual([1, 2]);
    expect(groups[1].key).toBe("A-2");
  });

  it("summarizes selected seats", () => {
    const summary = getSelectedSeatSummary(
      [seat({ seatId: 1, price: 100000 }), seat({ seatId: 2, price: 120000 })],
      [2, 1]
    );

    expect(summary.seats.map((item) => item.seatId)).toEqual([2, 1]);
    expect(summary.totalPrice).toBe(220000);
  });

  it("finds adjacent seat recommendations", () => {
    const recommendations = findAdjacentSeatRecommendations(
      [
        seat({ seatId: 1, section: "A", rowLabel: "1", seatNumber: 1, price: 100000 }),
        seat({ seatId: 2, section: "A", rowLabel: "1", seatNumber: 2, price: 100000 }),
        seat({ seatId: 3, section: "A", rowLabel: "1", seatNumber: 4, price: 100000 }),
        seat({ seatId: 4, section: "B", rowLabel: "1", seatNumber: 1, price: 90000 }),
        seat({ seatId: 5, section: "B", rowLabel: "1", seatNumber: 2, price: 90000 }),
      ],
      2
    );

    expect(recommendations[0].section).toBe("B");
    expect(recommendations[0].seats.map((item) => item.seatId)).toEqual([4, 5]);
  });

  it("skips non-consecutive seats and sorts same-price recommendations by key", () => {
    const recommendations = findAdjacentSeatRecommendations(
      [
        seat({ seatId: 1, section: "A", rowLabel: "1", seatNumber: 1, price: 100000 }),
        seat({ seatId: 2, section: "A", rowLabel: "1", seatNumber: 3, price: 100000 }),
        seat({ seatId: 3, section: "B", rowLabel: "1", seatNumber: 1, price: 100000 }),
        seat({ seatId: 4, section: "B", rowLabel: "1", seatNumber: 2, price: 100000 }),
        seat({ seatId: 5, section: "C", rowLabel: "1", seatNumber: 1, price: 100000 }),
        seat({ seatId: 6, section: "C", rowLabel: "1", seatNumber: 2, price: 100000 }),
      ],
      2
    );

    expect(recommendations.map((item) => item.section)).toEqual(["B", "C"]);
  });
});
