import type {
  AdminGameItem,
  AdminStadiumSeatTemplate,
} from "@/features/admin-game/model/types";

export const GRADES = ["VIP", "R", "S", "A", "B"] as const;

const GAME_STATUS_LABEL: Record<string, string> = {
  SCHEDULED: "예정",
  POSTPONED: "연기",
  CANCELED: "취소",
};

export interface GameFormState {
  homeTeam: string;
  awayTeam: string;
  startsAt: string;
  stadiumName: string;
}

export const EMPTY_GAME_FORM: GameFormState = {
  homeTeam: "",
  awayTeam: "",
  startsAt: "",
  stadiumName: "",
};

export interface TemplateFormState {
  name: string;
  stadiumName: string;
  description: string;
  active: boolean;
}

export const EMPTY_TEMPLATE_FORM: TemplateFormState = {
  name: "",
  stadiumName: "",
  description: "",
  active: true,
};

export const DEFAULT_TEMPLATE_RULE_ROWS = "1루,1,3,1,10,R,120000\n3루,1,3,1,10,S,90000";

export function toGameStatusLabel(status: string): string {
  return GAME_STATUS_LABEL[status] ?? status;
}

export function gameStatusBadgeClass(status: string): string {
  if (status === "CANCELED") {
    return "border-red-200 bg-red-50 text-red-700";
  }
  if (status === "POSTPONED") {
    return "border-amber-200 bg-amber-50 text-amber-700";
  }
  return "border-emerald-200 bg-emerald-50 text-emerald-700";
}

export function toLocalDateTimeInputValue(value: string): string {
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) {
    return "";
  }

  const local = new Date(date.getTime() - date.getTimezoneOffset() * 60_000);
  return local.toISOString().slice(0, 16);
}

export function toPayloadDateTime(value: string): string | null {
  if (!value) {
    return null;
  }

  const parsed = new Date(value);
  if (Number.isNaN(parsed.getTime())) {
    return null;
  }

  return parsed.toISOString();
}

export function toFormState(game: AdminGameItem): GameFormState {
  return {
    homeTeam: game.homeTeam,
    awayTeam: game.awayTeam,
    startsAt: toLocalDateTimeInputValue(game.startsAt),
    stadiumName: game.stadiumName,
  };
}

export function toTemplateFormState(template: AdminStadiumSeatTemplate): TemplateFormState {
  return {
    name: template.name,
    stadiumName: template.stadiumName,
    description: template.description ?? "",
    active: template.active,
  };
}

export function toTemplateRuleRowsInput(template: AdminStadiumSeatTemplate): string {
  return template.rules
    .map(
      (rule) =>
        `${rule.section},${rule.rowStart},${rule.rowEnd},${rule.seatStart},${rule.seatEnd},${rule.grade},${rule.price}`
    )
    .join("\n");
}

export function parseSeatRows(input: string) {
  const lines = input
    .split(/\r?\n/)
    .map((line) => line.trim())
    .filter(Boolean);

  const seats: Array<{
    seatId?: number;
    section: string;
    rowLabel: string;
    seatNumber: number;
    grade: (typeof GRADES)[number];
    price: number;
  }> = [];

  for (const line of lines) {
    const columns = line.split(",").map((item) => item.trim());
    if (columns.length !== 5 && columns.length !== 6) {
      throw new Error(
        "좌석 입력 형식이 올바르지 않습니다. section,row,seatNumber,grade,price 또는 seatId,section,row,seatNumber,grade,price 형식으로 입력해 주세요."
      );
    }

    const withSeatId = columns.length === 6;
    const seatIdRaw = withSeatId ? columns[0] : null;
    const section = columns[withSeatId ? 1 : 0];
    const rowLabel = columns[withSeatId ? 2 : 1];
    const seatNumber = Number(columns[withSeatId ? 3 : 2]);
    const grade = columns[withSeatId ? 4 : 3] as (typeof GRADES)[number];
    const price = Number(columns[withSeatId ? 5 : 4]);

    if (!section || !rowLabel) {
      throw new Error("구역(section)과 열(rowLabel)은 비워둘 수 없습니다.");
    }
    if (!Number.isInteger(seatNumber) || seatNumber <= 0) {
      throw new Error("seatNumber는 1 이상의 정수여야 합니다.");
    }
    if (!GRADES.includes(grade)) {
      throw new Error("grade는 VIP, R, S, A, B 중 하나여야 합니다.");
    }
    if (!Number.isInteger(price) || price <= 0) {
      throw new Error("price는 1 이상의 정수여야 합니다.");
    }

    const seat: {
      seatId?: number;
      section: string;
      rowLabel: string;
      seatNumber: number;
      grade: (typeof GRADES)[number];
      price: number;
    } = {
      section,
      rowLabel,
      seatNumber,
      grade,
      price,
    };

    if (withSeatId) {
      const seatId = Number(seatIdRaw);
      if (!Number.isInteger(seatId) || seatId <= 0) {
        throw new Error("seatId를 입력할 때는 1 이상의 정수여야 합니다.");
      }
      seat.seatId = seatId;
    }

    seats.push(seat);
  }

  if (seats.length === 0) {
    throw new Error("등록/수정할 좌석 데이터를 1건 이상 입력해 주세요.");
  }

  return seats;
}

export function parseTemplateRuleRows(input: string) {
  const lines = input
    .split(/\r?\n/)
    .map((line) => line.trim())
    .filter(Boolean);

  const rules: Array<{
    section: string;
    rowStart: number;
    rowEnd: number;
    seatStart: number;
    seatEnd: number;
    grade: (typeof GRADES)[number];
    price: number;
  }> = [];

  for (const line of lines) {
    const columns = line.split(",").map((item) => item.trim());
    if (columns.length !== 7) {
      throw new Error(
        "템플릿 규칙 형식이 올바르지 않습니다. section,rowStart,rowEnd,seatStart,seatEnd,grade,price 형식으로 입력해 주세요."
      );
    }

    const section = columns[0];
    const rowStart = Number(columns[1]);
    const rowEnd = Number(columns[2]);
    const seatStart = Number(columns[3]);
    const seatEnd = Number(columns[4]);
    const grade = columns[5] as (typeof GRADES)[number];
    const price = Number(columns[6]);

    if (!section) {
      throw new Error("구역(section)은 비워둘 수 없습니다.");
    }
    if (
      !Number.isInteger(rowStart) ||
      !Number.isInteger(rowEnd) ||
      rowStart <= 0 ||
      rowEnd < rowStart
    ) {
      throw new Error("행 범위는 1 이상의 정수이며 종료 행은 시작 행보다 크거나 같아야 합니다.");
    }
    if (
      !Number.isInteger(seatStart) ||
      !Number.isInteger(seatEnd) ||
      seatStart <= 0 ||
      seatEnd < seatStart
    ) {
      throw new Error("좌석 번호 범위는 1 이상의 정수이며 종료 번호는 시작 번호보다 크거나 같아야 합니다.");
    }
    if (!GRADES.includes(grade)) {
      throw new Error("grade는 VIP, R, S, A, B 중 하나여야 합니다.");
    }
    if (!Number.isInteger(price) || price <= 0) {
      throw new Error("price는 1 이상의 정수여야 합니다.");
    }

    rules.push({ section, rowStart, rowEnd, seatStart, seatEnd, grade, price });
  }

  if (rules.length === 0) {
    throw new Error("템플릿 규칙을 1건 이상 입력해 주세요.");
  }

  return rules;
}
