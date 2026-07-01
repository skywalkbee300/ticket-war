import type { SeatItem } from "./types";

export type SeatPriceSort = "NONE" | "LOW_FIRST" | "HIGH_FIRST";

export interface SeatFilterState {
  section: string;
  grade: string;
  availableOnly: boolean;
  priceSort: SeatPriceSort;
  minPrice: string;
  maxPrice: string;
}

export interface SeatGroup {
  key: string;
  seats: SeatItem[];
}

export interface SeatSelectionSummary {
  seats: SeatItem[];
  totalPrice: number;
}

export interface AdjacentSeatRecommendation {
  key: string;
  section: string;
  rowLabel: string;
  seats: SeatItem[];
  totalPrice: number;
}

export function getSeatFilterOptions(seats: SeatItem[]) {
  return {
    sections: Array.from(new Set(seats.map((seat) => seat.section))).sort(),
    grades: Array.from(new Set(seats.map((seat) => seat.grade))).sort(),
  };
}

export function filterAndSortSeats(seats: SeatItem[], filters: SeatFilterState): SeatItem[] {
  const filtered = seats.filter((seat) => {
    if (filters.section !== "ALL" && seat.section !== filters.section) {
      return false;
    }
    if (filters.grade !== "ALL" && seat.grade !== filters.grade) {
      return false;
    }
    if (filters.availableOnly && (seat.status !== "AVAILABLE" || seat.heldByMe)) {
      return false;
    }
    const minPrice = Number(filters.minPrice);
    if (filters.minPrice.trim() && !Number.isNaN(minPrice) && seat.price < minPrice) {
      return false;
    }
    const maxPrice = Number(filters.maxPrice);
    if (filters.maxPrice.trim() && !Number.isNaN(maxPrice) && seat.price > maxPrice) {
      return false;
    }
    return true;
  });

  return [...filtered].sort((a, b) => {
    if (filters.priceSort === "LOW_FIRST" && a.price !== b.price) {
      return a.price - b.price;
    }
    if (filters.priceSort === "HIGH_FIRST" && a.price !== b.price) {
      return b.price - a.price;
    }
    return compareSeatPosition(a, b);
  });
}

export function groupSeatsBySectionRow(seats: SeatItem[]): SeatGroup[] {
  const map = new Map<string, SeatItem[]>();
  seats.forEach((seat) => {
    const key = `${seat.section}-${seat.rowLabel}`;
    const list = map.get(key) ?? [];
    list.push(seat);
    map.set(key, list);
  });

  return Array.from(map.entries())
    .map(([key, value]) => ({
      key,
      seats: [...value].sort((a, b) => a.seatNumber - b.seatNumber),
    }))
    .sort((a, b) => a.key.localeCompare(b.key));
}

export function getSelectedSeatSummary(
  seats: SeatItem[],
  selectedSeatIds: number[]
): SeatSelectionSummary {
  const seatById = new Map(seats.map((seat) => [seat.seatId, seat]));
  const selectedSeats = selectedSeatIds.flatMap((seatId) => {
    const seat = seatById.get(seatId);
    return seat ? [seat] : [];
  });

  return {
    seats: selectedSeats,
    totalPrice: selectedSeats.reduce((sum, seat) => sum + seat.price, 0),
  };
}

export function findAdjacentSeatRecommendations(
  seats: SeatItem[],
  desiredCount: number,
  excludedSeatIds = new Set<number>(),
  limit = 3
): AdjacentSeatRecommendation[] {
  if (desiredCount <= 0) {
    return [];
  }

  const groups = groupSeatsBySectionRow(
    seats.filter(
      (seat) =>
        seat.status === "AVAILABLE" && !seat.heldByMe && !excludedSeatIds.has(seat.seatId)
    )
  );

  const recommendations: AdjacentSeatRecommendation[] = [];
  for (const group of groups) {
    const sortedSeats = [...group.seats].sort((a, b) => a.seatNumber - b.seatNumber);
    for (let start = 0; start <= sortedSeats.length - desiredCount; start += 1) {
      const candidate = sortedSeats.slice(start, start + desiredCount);
      if (!isConsecutive(candidate)) {
        continue;
      }
      recommendations.push({
        key: `${group.key}-${candidate.map((seat) => seat.seatNumber).join("-")}`,
        section: candidate[0].section,
        rowLabel: candidate[0].rowLabel,
        seats: candidate,
        totalPrice: candidate.reduce((sum, seat) => sum + seat.price, 0),
      });
      break;
    }
  }

  return recommendations
    .sort((a, b) => {
      if (a.totalPrice !== b.totalPrice) {
        return a.totalPrice - b.totalPrice;
      }
      return a.key.localeCompare(b.key);
    })
    .slice(0, limit);
}

function isConsecutive(seats: SeatItem[]): boolean {
  return seats.every((seat, index) => {
    if (index === 0) {
      return true;
    }
    return seat.seatNumber === seats[index - 1].seatNumber + 1;
  });
}

function compareSeatPosition(a: SeatItem, b: SeatItem): number {
  const sectionCompare = a.section.localeCompare(b.section);
  if (sectionCompare !== 0) {
    return sectionCompare;
  }
  const rowCompare = a.rowLabel.localeCompare(b.rowLabel);
  if (rowCompare !== 0) {
    return rowCompare;
  }
  return a.seatNumber - b.seatNumber;
}
