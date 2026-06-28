import { useCallback, useEffect, useMemo, useState, type FormEvent } from "react";
import { Link } from "react-router";
import {
  cancelAdminGameApi,
  createAdminGameApi,
  createAdminStadiumSeatTemplateApi,
  generateAdminSeatTemplateApi,
  getAdminGamesApi,
  getAdminGameSeatsApi,
  getAdminStadiumSeatTemplatesApi,
  postponeAdminGameApi,
  previewAdminSeatTemplateApi,
  updateAdminGameApi,
  updateAdminGameSeatPriceApi,
  updateAdminStadiumSeatTemplateApi,
  upsertAdminGameSeatsApi,
} from "@/features/admin-game/api/admin-game-api";
import type {
  AdminGameItem,
  AdminSeatTemplatePreviewResponse,
  AdminStadiumSeatTemplate,
} from "@/features/admin-game/model/types";
import { getApiErrorMessage } from "@/shared/api";
import { Button, Card, FormField, Input } from "@/shared/ui";

const GRADES = ["VIP", "R", "S", "A", "B"] as const;

const GAME_STATUS_LABEL: Record<string, string> = {
  SCHEDULED: "예정",
  POSTPONED: "연기",
  CANCELED: "취소",
};

interface GameFormState {
  homeTeam: string;
  awayTeam: string;
  startsAt: string;
  stadiumName: string;
}

const EMPTY_GAME_FORM: GameFormState = {
  homeTeam: "",
  awayTeam: "",
  startsAt: "",
  stadiumName: "",
};

interface TemplateFormState {
  name: string;
  stadiumName: string;
  description: string;
  active: boolean;
}

const EMPTY_TEMPLATE_FORM: TemplateFormState = {
  name: "",
  stadiumName: "",
  description: "",
  active: true,
};

const DEFAULT_TEMPLATE_RULE_ROWS = "1루,1,3,1,10,R,120000\n3루,1,3,1,10,S,90000";

function toGameStatusLabel(status: string): string {
  return GAME_STATUS_LABEL[status] ?? status;
}

function gameStatusBadgeClass(status: string): string {
  if (status === "CANCELED") {
    return "border-red-200 bg-red-50 text-red-700";
  }
  if (status === "POSTPONED") {
    return "border-amber-200 bg-amber-50 text-amber-700";
  }
  return "border-emerald-200 bg-emerald-50 text-emerald-700";
}

function toLocalDateTimeInputValue(value: string): string {
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) {
    return "";
  }

  const local = new Date(date.getTime() - date.getTimezoneOffset() * 60_000);
  return local.toISOString().slice(0, 16);
}

function toPayloadDateTime(value: string): string | null {
  if (!value) {
    return null;
  }

  const parsed = new Date(value);
  if (Number.isNaN(parsed.getTime())) {
    return null;
  }

  return parsed.toISOString();
}

function toFormState(game: AdminGameItem): GameFormState {
  return {
    homeTeam: game.homeTeam,
    awayTeam: game.awayTeam,
    startsAt: toLocalDateTimeInputValue(game.startsAt),
    stadiumName: game.stadiumName,
  };
}

function toTemplateFormState(template: AdminStadiumSeatTemplate): TemplateFormState {
  return {
    name: template.name,
    stadiumName: template.stadiumName,
    description: template.description ?? "",
    active: template.active,
  };
}

function toTemplateRuleRowsInput(template: AdminStadiumSeatTemplate): string {
  return template.rules
    .map(
      (rule) =>
        `${rule.section},${rule.rowStart},${rule.rowEnd},${rule.seatStart},${rule.seatEnd},${rule.grade},${rule.price}`
    )
    .join("\n");
}

function parseSeatRows(input: string) {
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

function parseTemplateRuleRows(input: string) {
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

export function AdminGameSeatPage() {
  const [games, setGames] = useState<AdminGameItem[]>([]);
  const [selectedGameId, setSelectedGameId] = useState<number | null>(null);
  const [gameForm, setGameForm] = useState<GameFormState>(EMPTY_GAME_FORM);
  const [templates, setTemplates] = useState<AdminStadiumSeatTemplate[]>([]);
  const [selectedTemplateId, setSelectedTemplateId] = useState<number | null>(null);
  const [templateForm, setTemplateForm] = useState<TemplateFormState>(EMPTY_TEMPLATE_FORM);
  const [templateRuleRowsInput, setTemplateRuleRowsInput] = useState(DEFAULT_TEMPLATE_RULE_ROWS);
  const [templatePreview, setTemplatePreview] =
    useState<AdminSeatTemplatePreviewResponse | null>(null);

  const [seatRowsInput, setSeatRowsInput] = useState("");
  const [selectedGrade, setSelectedGrade] = useState<(typeof GRADES)[number]>("R");
  const [gradePrice, setGradePrice] = useState("");
  const [gameOperationReason, setGameOperationReason] = useState("");
  const [postponeStartsAt, setPostponeStartsAt] = useState("");

  const [seats, setSeats] = useState<
    Array<{
      seatId: number;
      section: string;
      rowLabel: string;
      seatNumber: number;
      grade: string;
      price: number;
      status: string;
    }>
  >([]);

  const [loadingGames, setLoadingGames] = useState(false);
  const [loadingSeats, setLoadingSeats] = useState(false);
  const [loadingTemplates, setLoadingTemplates] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  const selectedGame = useMemo(
    () => games.find((game) => game.gameId === selectedGameId) ?? null,
    [games, selectedGameId]
  );

  const selectedTemplate = useMemo(
    () => templates.find((template) => template.templateId === selectedTemplateId) ?? null,
    [selectedTemplateId, templates]
  );

  const syncGames = useCallback(async () => {
    setLoadingGames(true);
    setErrorMessage(null);

    try {
      const response = await getAdminGamesApi();
      setGames(response.games);

      if (response.games.length === 0) {
        setSelectedGameId(null);
        setGameForm(EMPTY_GAME_FORM);
        setSeats([]);
        return;
      }

      setSelectedGameId((prev) => (prev && response.games.some((g) => g.gameId === prev) ? prev : response.games[0].gameId));
      const firstGame = response.games[0];
      setGameForm((prev) =>
        prev.homeTeam || prev.awayTeam || prev.startsAt || prev.stadiumName
          ? prev
          : toFormState(firstGame)
      );
    } catch (error) {
      setErrorMessage(getApiErrorMessage(error, "경기 목록 조회 중 오류가 발생했습니다."));
    } finally {
      setLoadingGames(false);
    }
  }, []);

  const syncTemplates = useCallback(async (preferredTemplateId?: number | null) => {
    setLoadingTemplates(true);
    setErrorMessage(null);

    try {
      const response = await getAdminStadiumSeatTemplatesApi();
      setTemplates(response.templates);
      setSelectedTemplateId((prev) => {
        const targetId = preferredTemplateId ?? prev;
        if (targetId && response.templates.some((template) => template.templateId === targetId)) {
          return targetId;
        }
        return response.templates[0]?.templateId ?? null;
      });
    } catch (error) {
      setErrorMessage(getApiErrorMessage(error, "좌석 템플릿 목록 조회 중 오류가 발생했습니다."));
    } finally {
      setLoadingTemplates(false);
    }
  }, []);

  const loadSeats = useCallback(async (gameId: number) => {
    setLoadingSeats(true);
    setErrorMessage(null);

    try {
      const response = await getAdminGameSeatsApi(gameId);
      setSeats(response.seats);
    } catch (error) {
      setErrorMessage(getApiErrorMessage(error, "좌석 목록 조회 중 오류가 발생했습니다."));
      setSeats([]);
    } finally {
      setLoadingSeats(false);
    }
  }, []);

  useEffect(() => {
    void syncGames();
  }, [syncGames]);

  useEffect(() => {
    void syncTemplates();
  }, [syncTemplates]);

  useEffect(() => {
    if (!selectedGameId) {
      setSeats([]);
      return;
    }
    void loadSeats(selectedGameId);
  }, [loadSeats, selectedGameId]);

  useEffect(() => {
    if (!selectedTemplate) {
      setTemplateForm(EMPTY_TEMPLATE_FORM);
      setTemplateRuleRowsInput(DEFAULT_TEMPLATE_RULE_ROWS);
      setTemplatePreview(null);
      return;
    }
    setTemplateForm(toTemplateFormState(selectedTemplate));
    setTemplateRuleRowsInput(toTemplateRuleRowsInput(selectedTemplate));
    setTemplatePreview(null);
  }, [selectedTemplate]);

  const handleSelectGame = useCallback(
    (gameId: number) => {
      setSelectedGameId(gameId);
      const game = games.find((item) => item.gameId === gameId);
      if (game) {
        setGameForm(toFormState(game));
        setPostponeStartsAt(toLocalDateTimeInputValue(game.startsAt));
        setGameOperationReason(game.statusReason ?? "");
      }
    setNotice(null);
    setErrorMessage(null);
  },
  [games]
  );

  const handleSelectTemplate = useCallback((templateId: number) => {
    setSelectedTemplateId(templateId);
    setNotice(null);
    setErrorMessage(null);
  }, []);

  const handleCreateGame = useCallback(
    async (event: FormEvent<HTMLFormElement>) => {
      event.preventDefault();
      const startsAt = toPayloadDateTime(gameForm.startsAt);
      if (!startsAt) {
        setErrorMessage("시작 시각을 올바르게 입력해 주세요.");
        return;
      }

      setSubmitting(true);
      setErrorMessage(null);
      setNotice(null);

      try {
        const created = await createAdminGameApi({
          homeTeam: gameForm.homeTeam.trim(),
          awayTeam: gameForm.awayTeam.trim(),
          startsAt,
          stadiumName: gameForm.stadiumName.trim(),
        });

        setNotice(`경기를 생성했습니다. (gameId=${created.gameId})`);
        await syncGames();
        handleSelectGame(created.gameId);
      } catch (error) {
        setErrorMessage(getApiErrorMessage(error, "경기 생성 중 오류가 발생했습니다."));
      } finally {
        setSubmitting(false);
      }
    },
    [gameForm, handleSelectGame, syncGames]
  );

  const handleUpdateGame = useCallback(async () => {
    if (!selectedGameId) {
      setErrorMessage("수정할 경기를 먼저 선택해 주세요.");
      return;
    }
    const startsAt = toPayloadDateTime(gameForm.startsAt);
    if (!startsAt) {
      setErrorMessage("시작 시각을 올바르게 입력해 주세요.");
      return;
    }

    setSubmitting(true);
    setErrorMessage(null);
    setNotice(null);

    try {
      const updated = await updateAdminGameApi(selectedGameId, {
        homeTeam: gameForm.homeTeam.trim(),
        awayTeam: gameForm.awayTeam.trim(),
        startsAt,
        stadiumName: gameForm.stadiumName.trim(),
      });

      setNotice(`경기 정보를 수정했습니다. (gameId=${updated.gameId})`);
      await syncGames();
      handleSelectGame(updated.gameId);
    } catch (error) {
      setErrorMessage(getApiErrorMessage(error, "경기 수정 중 오류가 발생했습니다."));
    } finally {
      setSubmitting(false);
    }
  }, [gameForm, handleSelectGame, selectedGameId, syncGames]);

  const handleUpsertSeats = useCallback(async () => {
    if (!selectedGameId) {
      setErrorMessage("좌석을 관리할 경기를 먼저 선택해 주세요.");
      return;
    }

    let parsedSeats: ReturnType<typeof parseSeatRows>;
    try {
      parsedSeats = parseSeatRows(seatRowsInput);
    } catch (error) {
      setErrorMessage(error instanceof Error ? error.message : "좌석 입력 형식이 올바르지 않습니다.");
      return;
    }

    setSubmitting(true);
    setErrorMessage(null);
    setNotice(null);

    try {
      const response = await upsertAdminGameSeatsApi(selectedGameId, {
        seats: parsedSeats,
      });

      setSeats(response.seats);
      setNotice(`좌석 반영 완료: 생성 ${response.createdCount}건 / 수정 ${response.updatedCount}건`);
      setSeatRowsInput("");
    } catch (error) {
      setErrorMessage(getApiErrorMessage(error, "좌석 반영 중 오류가 발생했습니다."));
    } finally {
      setSubmitting(false);
    }
  }, [seatRowsInput, selectedGameId]);

  const handleUpdateGradePrice = useCallback(async () => {
    if (!selectedGameId) {
      setErrorMessage("가격을 수정할 경기를 먼저 선택해 주세요.");
      return;
    }

    const parsedPrice = Number(gradePrice);
    if (!Number.isInteger(parsedPrice) || parsedPrice <= 0) {
      setErrorMessage("가격은 1 이상의 정수여야 합니다.");
      return;
    }

    setSubmitting(true);
    setErrorMessage(null);
    setNotice(null);

    try {
      const response = await updateAdminGameSeatPriceApi(selectedGameId, {
        grade: selectedGrade,
        price: parsedPrice,
      });
      setNotice(`${response.grade} 등급 가격을 ${response.price.toLocaleString()}원으로 반영했습니다.`);
      await loadSeats(selectedGameId);
    } catch (error) {
      setErrorMessage(getApiErrorMessage(error, "등급 가격 수정 중 오류가 발생했습니다."));
    } finally {
      setSubmitting(false);
    }
  }, [gradePrice, loadSeats, selectedGameId, selectedGrade]);

  const buildTemplatePayload = useCallback(() => {
    const rules = parseTemplateRuleRows(templateRuleRowsInput);
    return {
      name: templateForm.name.trim(),
      stadiumName: templateForm.stadiumName.trim(),
      description: templateForm.description.trim() || null,
      active: templateForm.active,
      rules,
    };
  }, [templateForm, templateRuleRowsInput]);

  const handleCreateTemplate = useCallback(async () => {
    let payload: ReturnType<typeof buildTemplatePayload>;
    try {
      payload = buildTemplatePayload();
    } catch (error) {
      setErrorMessage(
        error instanceof Error ? error.message : "좌석 템플릿 입력 형식이 올바르지 않습니다."
      );
      return;
    }

    setSubmitting(true);
    setErrorMessage(null);
    setNotice(null);

    try {
      const created = await createAdminStadiumSeatTemplateApi(payload);
      setNotice(`좌석 템플릿을 생성했습니다. (${created.name})`);
      await syncTemplates(created.templateId);
    } catch (error) {
      setErrorMessage(getApiErrorMessage(error, "좌석 템플릿 생성 중 오류가 발생했습니다."));
    } finally {
      setSubmitting(false);
    }
  }, [buildTemplatePayload, syncTemplates]);

  const handleUpdateTemplate = useCallback(async () => {
    if (!selectedTemplateId) {
      setErrorMessage("수정할 좌석 템플릿을 먼저 선택해 주세요.");
      return;
    }

    let payload: ReturnType<typeof buildTemplatePayload>;
    try {
      payload = buildTemplatePayload();
    } catch (error) {
      setErrorMessage(
        error instanceof Error ? error.message : "좌석 템플릿 입력 형식이 올바르지 않습니다."
      );
      return;
    }

    setSubmitting(true);
    setErrorMessage(null);
    setNotice(null);

    try {
      const updated = await updateAdminStadiumSeatTemplateApi(selectedTemplateId, payload);
      setNotice(`좌석 템플릿을 수정했습니다. (${updated.name})`);
      await syncTemplates(updated.templateId);
    } catch (error) {
      setErrorMessage(getApiErrorMessage(error, "좌석 템플릿 수정 중 오류가 발생했습니다."));
    } finally {
      setSubmitting(false);
    }
  }, [buildTemplatePayload, selectedTemplateId, syncTemplates]);

  const handlePreviewTemplate = useCallback(async () => {
    if (!selectedGameId) {
      setErrorMessage("템플릿을 적용할 경기를 먼저 선택해 주세요.");
      return;
    }
    if (!selectedTemplateId) {
      setErrorMessage("미리보기할 좌석 템플릿을 먼저 선택해 주세요.");
      return;
    }

    setSubmitting(true);
    setErrorMessage(null);
    setNotice(null);

    try {
      const response = await previewAdminSeatTemplateApi(selectedGameId, {
        templateId: selectedTemplateId,
      });
      setTemplatePreview(response);
      setNotice(
        response.blocked
          ? `좌석 생성 차단: ${response.blockedReason}`
          : `템플릿 미리보기 완료: ${response.totalSeatCount.toLocaleString()}석 생성 예정`
      );
    } catch (error) {
      setErrorMessage(getApiErrorMessage(error, "좌석 템플릿 미리보기 중 오류가 발생했습니다."));
    } finally {
      setSubmitting(false);
    }
  }, [selectedGameId, selectedTemplateId]);

  const handleGenerateFromTemplate = useCallback(async () => {
    if (!selectedGameId) {
      setErrorMessage("좌석을 생성할 경기를 먼저 선택해 주세요.");
      return;
    }
    if (!selectedTemplateId) {
      setErrorMessage("적용할 좌석 템플릿을 먼저 선택해 주세요.");
      return;
    }
    if (!window.confirm("선택 경기의 좌석을 템플릿 기준으로 생성할까요? 이미 좌석이 있으면 차단됩니다.")) {
      return;
    }

    setSubmitting(true);
    setErrorMessage(null);
    setNotice(null);

    try {
      const response = await generateAdminSeatTemplateApi(selectedGameId, {
        templateId: selectedTemplateId,
      });
      setSeats(response.seats);
      setTemplatePreview(null);
      setNotice(`템플릿 좌석 생성 완료: ${response.createdCount.toLocaleString()}석`);
    } catch (error) {
      setErrorMessage(getApiErrorMessage(error, "좌석 템플릿 생성 적용 중 오류가 발생했습니다."));
    } finally {
      setSubmitting(false);
    }
  }, [selectedGameId, selectedTemplateId]);

  const handleCancelGame = useCallback(async () => {
    if (!selectedGameId) {
      setErrorMessage("취소할 경기를 먼저 선택해 주세요.");
      return;
    }
    if (!gameOperationReason.trim()) {
      setErrorMessage("경기 취소 사유를 입력해 주세요.");
      return;
    }
    if (!window.confirm("선택 경기를 취소하고 관련 결제/티켓을 일괄 취소할까요?")) {
      return;
    }

    setSubmitting(true);
    setErrorMessage(null);
    setNotice(null);

    try {
      const response = await cancelAdminGameApi(selectedGameId, {
        reason: gameOperationReason.trim(),
      });
      setGames((prev) =>
        prev.map((game) => (game.gameId === response.game.gameId ? response.game : game))
      );
      setGameForm(toFormState(response.game));
      setNotice(
        `경기 취소 완료: 결제 취소 ${response.cancelledPaymentCount}건 / 환불 ${response.refundedPaymentCount}건 / 티켓 취소 ${response.ticketCancelledCount}건`
      );
      await loadSeats(selectedGameId);
    } catch (error) {
      setErrorMessage(getApiErrorMessage(error, "경기 취소 처리 중 오류가 발생했습니다."));
    } finally {
      setSubmitting(false);
    }
  }, [gameOperationReason, loadSeats, selectedGameId]);

  const handlePostponeGame = useCallback(async () => {
    if (!selectedGameId) {
      setErrorMessage("연기할 경기를 먼저 선택해 주세요.");
      return;
    }
    const startsAt = toPayloadDateTime(postponeStartsAt);
    if (!startsAt) {
      setErrorMessage("변경 경기 시작 시각을 올바르게 입력해 주세요.");
      return;
    }
    if (!gameOperationReason.trim()) {
      setErrorMessage("경기 연기 사유를 입력해 주세요.");
      return;
    }

    setSubmitting(true);
    setErrorMessage(null);
    setNotice(null);

    try {
      const response = await postponeAdminGameApi(selectedGameId, {
        startsAt,
        reason: gameOperationReason.trim(),
      });
      setGames((prev) =>
        prev.map((game) => (game.gameId === response.game.gameId ? response.game : game))
      );
      setGameForm(toFormState(response.game));
      setPostponeStartsAt(toLocalDateTimeInputValue(response.game.startsAt));
      setNotice(`경기 연기 완료: ${new Date(response.game.startsAt).toLocaleString()}`);
    } catch (error) {
      setErrorMessage(getApiErrorMessage(error, "경기 연기 처리 중 오류가 발생했습니다."));
    } finally {
      setSubmitting(false);
    }
  }, [gameOperationReason, postponeStartsAt, selectedGameId]);

  return (
    <main className="app-shell">
      <header className="mb-8 rounded-2xl border border-brand-100 bg-brand-50 p-6">
        <p className="text-xs font-semibold uppercase tracking-[0.16em] text-brand-700">admin</p>
        <h1 className="section-title mt-3">경기/좌석 운영 관리</h1>
        <p className="section-desc">
          관리자 권한으로 경기 생성/수정, 좌석 일괄 등록/수정, 등급별 가격 일괄 변경을 수행합니다.
        </p>
      </header>

      <div className="mb-4 flex flex-wrap gap-3">
        <Link to="/">
          <Button type="button" variant="ghost">
            홈으로
          </Button>
        </Link>
        <Link to="/admin/policies">
          <Button type="button" variant="ghost">
            관리자 정책 페이지
          </Button>
        </Link>
        <Link to="/admin/ops">
          <Button type="button" variant="ghost">
            운영 수동조치 콘솔
          </Button>
        </Link>
      </div>

      <section className="grid gap-4 xl:grid-cols-[minmax(0,420px)_1fr]">
        <Card title="경기 관리" description="경기 생성/수정과 대상 경기 선택을 처리합니다.">
          <form className="space-y-3" onSubmit={handleCreateGame}>
            <FormField label="홈팀" htmlFor="adminGameHomeTeam">
              <Input
                id="adminGameHomeTeam"
                value={gameForm.homeTeam}
                onChange={(event) =>
                  setGameForm((prev) => ({ ...prev, homeTeam: event.target.value }))
                }
              />
            </FormField>

            <FormField label="원정팀" htmlFor="adminGameAwayTeam">
              <Input
                id="adminGameAwayTeam"
                value={gameForm.awayTeam}
                onChange={(event) =>
                  setGameForm((prev) => ({ ...prev, awayTeam: event.target.value }))
                }
              />
            </FormField>

            <FormField label="경기 시작 시각" htmlFor="adminGameStartsAt">
              <Input
                id="adminGameStartsAt"
                type="datetime-local"
                value={gameForm.startsAt}
                onChange={(event) =>
                  setGameForm((prev) => ({ ...prev, startsAt: event.target.value }))
                }
              />
            </FormField>

            <FormField label="경기장 이름" htmlFor="adminGameStadiumName">
              <Input
                id="adminGameStadiumName"
                value={gameForm.stadiumName}
                onChange={(event) =>
                  setGameForm((prev) => ({ ...prev, stadiumName: event.target.value }))
                }
              />
            </FormField>

            <div className="flex flex-wrap gap-2">
              <Button type="submit" disabled={submitting || loadingGames}>
                경기 생성
              </Button>
              <Button
                type="button"
                variant="ghost"
                disabled={!selectedGameId || submitting || loadingGames}
                onClick={() => void handleUpdateGame()}
              >
                선택 경기 수정
              </Button>
              <Button
                type="button"
                variant="ghost"
                disabled={loadingGames}
                onClick={() => void syncGames()}
              >
                새로고침
              </Button>
            </div>
          </form>

          <div className="mt-4 space-y-2">
            <p className="text-sm font-medium text-ink-900">운영 대상 경기</p>
            {loadingGames ? (
              <p className="text-sm text-ink-600">경기 목록 로딩 중...</p>
            ) : games.length === 0 ? (
              <p className="text-sm text-ink-600">등록된 경기가 없습니다.</p>
            ) : (
              <div className="max-h-56 space-y-2 overflow-auto pr-1">
                {games.map((game) => (
                  <button
                    key={game.gameId}
                    type="button"
                    className={`w-full rounded-xl border px-3 py-2 text-left text-sm transition ${
                      selectedGameId === game.gameId
                        ? "border-brand-300 bg-brand-50"
                        : "border-line-200 bg-white hover:bg-slate-50"
                    }`}
                    onClick={() => handleSelectGame(game.gameId)}
                  >
                    <p className="font-semibold text-ink-900">
                      {game.homeTeam} vs {game.awayTeam}
                    </p>
                    <div className="mt-1 flex flex-wrap items-center gap-2">
                      <span
                        className={`rounded-full border px-2 py-0.5 text-xs font-semibold ${gameStatusBadgeClass(
                          game.status
                        )}`}
                      >
                        {toGameStatusLabel(game.status)}
                      </span>
                      <span className="text-ink-600">
                        {new Date(game.startsAt).toLocaleString()}
                      </span>
                    </div>
                    <p className="text-ink-500">{game.stadiumName}</p>
                    {game.statusReason ? (
                      <p className="mt-1 text-xs text-ink-500">사유: {game.statusReason}</p>
                    ) : null}
                  </button>
                ))}
              </div>
            )}
          </div>

          <div className="mt-5 rounded-2xl border border-line-200 bg-slate-50 p-4">
            <div className="mb-3 flex flex-wrap items-center gap-2">
              <p className="text-sm font-semibold text-ink-900">경기 취소/연기 일괄 처리</p>
              {selectedGame ? (
                <span
                  className={`rounded-full border px-2 py-0.5 text-xs font-semibold ${gameStatusBadgeClass(
                    selectedGame.status
                  )}`}
                >
                  {toGameStatusLabel(selectedGame.status)}
                </span>
              ) : null}
            </div>

            <div className="grid gap-3">
              <FormField label="처리 사유" htmlFor="adminGameOperationReason">
                <Input
                  id="adminGameOperationReason"
                  value={gameOperationReason}
                  onChange={(event) => setGameOperationReason(event.target.value)}
                  placeholder="예: 우천 취소 / 우천 연기"
                />
              </FormField>

              <FormField label="연기 후 경기 시작 시각" htmlFor="adminGamePostponeStartsAt">
                <Input
                  id="adminGamePostponeStartsAt"
                  type="datetime-local"
                  value={postponeStartsAt}
                  onChange={(event) => setPostponeStartsAt(event.target.value)}
                />
              </FormField>

              <div className="flex flex-wrap gap-2">
                <Button
                  type="button"
                  variant="ghost"
                  disabled={!selectedGameId || submitting}
                  onClick={() => void handlePostponeGame()}
                >
                  선택 경기 연기
                </Button>
                <Button
                  type="button"
                  variant="ghost"
                  className="border-red-200 text-red-700 hover:bg-red-50"
                  disabled={!selectedGameId || submitting || selectedGame?.status === "CANCELED"}
                  onClick={() => void handleCancelGame()}
                >
                  선택 경기 취소
                </Button>
              </div>
            </div>
          </div>
        </Card>

        <div className="grid gap-4">
          <Card
            title="경기장 좌석 템플릿"
            description="경기장별 좌석 구조를 저장하고 선택 경기 좌석을 한 번에 생성합니다."
          >
            <div className="grid gap-4 lg:grid-cols-[minmax(0,1fr)_minmax(0,1fr)]">
              <div className="space-y-3">
                <FormField label="템플릿 선택" htmlFor="adminSeatTemplateSelect">
                  <select
                    id="adminSeatTemplateSelect"
                    className="h-11 w-full rounded-xl border border-line-200 bg-white px-3 text-sm text-ink-900"
                    value={selectedTemplateId ?? ""}
                    onChange={(event) => handleSelectTemplate(Number(event.target.value))}
                    disabled={loadingTemplates || templates.length === 0}
                  >
                    {templates.length === 0 ? (
                      <option value="">등록된 템플릿 없음</option>
                    ) : (
                      templates.map((template) => (
                        <option key={template.templateId} value={template.templateId}>
                          {template.stadiumName} - {template.name}
                        </option>
                      ))
                    )}
                  </select>
                </FormField>

                <div className="grid gap-3 sm:grid-cols-2">
                  <FormField label="템플릿 이름" htmlFor="adminTemplateName">
                    <Input
                      id="adminTemplateName"
                      value={templateForm.name}
                      onChange={(event) =>
                        setTemplateForm((prev) => ({ ...prev, name: event.target.value }))
                      }
                      placeholder="예: 잠실 기본 좌석"
                    />
                  </FormField>

                  <FormField label="경기장 이름" htmlFor="adminTemplateStadiumName">
                    <Input
                      id="adminTemplateStadiumName"
                      value={templateForm.stadiumName}
                      onChange={(event) =>
                        setTemplateForm((prev) => ({ ...prev, stadiumName: event.target.value }))
                      }
                      placeholder="예: 잠실 야구장"
                    />
                  </FormField>
                </div>

                <FormField label="설명" htmlFor="adminTemplateDescription">
                  <Input
                    id="adminTemplateDescription"
                    value={templateForm.description}
                    onChange={(event) =>
                      setTemplateForm((prev) => ({ ...prev, description: event.target.value }))
                    }
                    placeholder="운영자가 알아볼 수 있는 설명"
                  />
                </FormField>

                <label className="flex items-center gap-2 text-sm font-medium text-ink-700">
                  <input
                    type="checkbox"
                    checked={templateForm.active}
                    onChange={(event) =>
                      setTemplateForm((prev) => ({ ...prev, active: event.target.checked }))
                    }
                  />
                  활성 템플릿
                </label>

                <FormField
                  label="템플릿 규칙"
                  htmlFor="adminTemplateRuleRows"
                  helperText="section,rowStart,rowEnd,seatStart,seatEnd,grade,price 형식으로 입력합니다."
                >
                  <textarea
                    id="adminTemplateRuleRows"
                    className="min-h-32 w-full rounded-xl border border-line-200 bg-white px-3 py-2 text-sm text-ink-900 outline-none transition focus:ring-2 focus:ring-brand-100"
                    value={templateRuleRowsInput}
                    onChange={(event) => setTemplateRuleRowsInput(event.target.value)}
                    placeholder={DEFAULT_TEMPLATE_RULE_ROWS}
                  />
                </FormField>

                <div className="flex flex-wrap gap-2">
                  <Button type="button" disabled={submitting} onClick={() => void handleCreateTemplate()}>
                    템플릿 생성
                  </Button>
                  <Button
                    type="button"
                    variant="ghost"
                    disabled={!selectedTemplateId || submitting}
                    onClick={() => void handleUpdateTemplate()}
                  >
                    선택 템플릿 수정
                  </Button>
                  <Button
                    type="button"
                    variant="ghost"
                    disabled={loadingTemplates}
                    onClick={() => void syncTemplates(selectedTemplateId)}
                  >
                    템플릿 새로고침
                  </Button>
                </div>
              </div>

              <div className="space-y-3 rounded-2xl border border-line-200 bg-slate-50 p-4">
                <div>
                  <p className="text-sm font-semibold text-ink-900">선택 경기 적용</p>
                  <p className="mt-1 text-xs text-ink-500">
                    좌석이 이미 있거나 예약/Hold/결제 이력이 있으면 생성이 차단됩니다.
                  </p>
                </div>

                {selectedTemplate ? (
                  <div className="rounded-xl border border-line-200 bg-white p-3 text-sm text-ink-700">
                    <p className="font-semibold text-ink-900">{selectedTemplate.name}</p>
                    <p className="mt-1">{selectedTemplate.stadiumName}</p>
                    <p className="mt-1">
                      총 {selectedTemplate.totalSeatCount.toLocaleString()}석 / 규칙{" "}
                      {selectedTemplate.rules.length.toLocaleString()}개 /{" "}
                      {selectedTemplate.active ? "활성" : "비활성"}
                    </p>
                  </div>
                ) : (
                  <p className="rounded-xl border border-line-200 bg-white p-3 text-sm text-ink-600">
                    적용할 좌석 템플릿을 먼저 생성하거나 선택해 주세요.
                  </p>
                )}

                <div className="flex flex-wrap gap-2">
                  <Button
                    type="button"
                    variant="ghost"
                    disabled={!selectedGameId || !selectedTemplateId || submitting}
                    onClick={() => void handlePreviewTemplate()}
                  >
                    생성 미리보기
                  </Button>
                  <Button
                    type="button"
                    disabled={!selectedGameId || !selectedTemplateId || submitting}
                    onClick={() => void handleGenerateFromTemplate()}
                  >
                    선택 경기 좌석 생성
                  </Button>
                </div>

                {templatePreview ? (
                  <div
                    className={`rounded-xl border p-3 text-sm ${
                      templatePreview.blocked
                        ? "border-red-200 bg-red-50 text-red-700"
                        : "border-emerald-200 bg-emerald-50 text-emerald-700"
                    }`}
                  >
                    <p className="font-semibold">
                      {templatePreview.templateName} 미리보기:{" "}
                      {templatePreview.totalSeatCount.toLocaleString()}석
                    </p>
                    {templatePreview.blocked ? (
                      <p className="mt-1">차단 사유: {templatePreview.blockedReason}</p>
                    ) : (
                      <p className="mt-1">생성 가능 상태입니다.</p>
                    )}
                    <ul className="mt-2 space-y-1">
                      {templatePreview.rules.map((rule) => (
                        <li key={`${rule.section}-${rule.rowStart}-${rule.seatStart}`}>
                          {rule.section} {rule.rowStart}-{rule.rowEnd}행 / {rule.seatStart}-
                          {rule.seatEnd}번 / {rule.grade} / {rule.price.toLocaleString()}원 /{" "}
                          {rule.seatCount.toLocaleString()}석
                        </li>
                      ))}
                    </ul>
                  </div>
                ) : null}
              </div>
            </div>
          </Card>

          <Card
            title="좌석 일괄 등록/수정"
            description="한 줄에 한 좌석씩 입력해 좌석을 일괄 반영합니다."
          >
            <FormField
              label="좌석 데이터"
              htmlFor="adminSeatRows"
              helperText="신규: section,row,seatNumber,grade,price / 수정: seatId,section,row,seatNumber,grade,price"
            >
              <textarea
                id="adminSeatRows"
                className="min-h-28 w-full rounded-xl border border-line-200 bg-white px-3 py-2 text-sm text-ink-900 outline-none transition focus:ring-2 focus:ring-brand-100"
                value={seatRowsInput}
                onChange={(event) => setSeatRowsInput(event.target.value)}
                placeholder={"1루,A,1,R,120000\n1루,A,2,S,90000"}
              />
            </FormField>

            <div className="flex flex-wrap gap-2">
              <Button
                type="button"
                disabled={!selectedGameId || submitting}
                onClick={() => void handleUpsertSeats()}
              >
                좌석 일괄 반영
              </Button>
              <Button
                type="button"
                variant="ghost"
                disabled={!selectedGameId || loadingSeats}
                onClick={() => selectedGameId && void loadSeats(selectedGameId)}
              >
                좌석 목록 새로고침
              </Button>
            </div>
          </Card>

          <Card title="등급별 가격 일괄 변경" description="선택 경기의 특정 등급 좌석 가격을 한 번에 수정합니다.">
            <div className="grid gap-3 sm:grid-cols-[140px_1fr_auto]">
              <FormField label="좌석 등급" htmlFor="adminSeatGrade">
                <select
                  id="adminSeatGrade"
                  className="h-11 w-full rounded-xl border border-line-200 bg-white px-3 text-sm text-ink-900"
                  value={selectedGrade}
                  onChange={(event) => setSelectedGrade(event.target.value as (typeof GRADES)[number])}
                >
                  {GRADES.map((grade) => (
                    <option key={grade} value={grade}>
                      {grade}
                    </option>
                  ))}
                </select>
              </FormField>

              <FormField label="가격" htmlFor="adminSeatGradePrice">
                <Input
                  id="adminSeatGradePrice"
                  type="number"
                  min={1}
                  value={gradePrice}
                  onChange={(event) => setGradePrice(event.target.value)}
                  placeholder="예: 110000"
                />
              </FormField>

              <div className="flex items-end">
                <Button
                  type="button"
                  disabled={!selectedGameId || submitting}
                  onClick={() => void handleUpdateGradePrice()}
                >
                  가격 반영
                </Button>
              </div>
            </div>
          </Card>

          <Card
            title={`좌석 현황 ${selectedGame ? `(${selectedGame.homeTeam} vs ${selectedGame.awayTeam})` : ""}`}
            description="운영 반영 결과를 즉시 확인할 수 있습니다."
          >
            {loadingSeats ? (
              <p className="text-sm text-ink-600">좌석 목록 로딩 중...</p>
            ) : seats.length === 0 ? (
              <p className="text-sm text-ink-600">선택된 경기 좌석이 없습니다.</p>
            ) : (
              <div className="max-h-[420px] overflow-auto">
                <table className="w-full border-collapse text-left text-sm">
                  <thead>
                    <tr className="border-b border-line-200 text-ink-700">
                      <th className="px-2 py-2 font-medium">seatId</th>
                      <th className="px-2 py-2 font-medium">구역</th>
                      <th className="px-2 py-2 font-medium">열</th>
                      <th className="px-2 py-2 font-medium">번호</th>
                      <th className="px-2 py-2 font-medium">등급</th>
                      <th className="px-2 py-2 font-medium">가격</th>
                      <th className="px-2 py-2 font-medium">상태</th>
                    </tr>
                  </thead>
                  <tbody>
                    {seats.map((seat) => (
                      <tr key={seat.seatId} className="border-b border-line-100">
                        <td className="px-2 py-2">{seat.seatId}</td>
                        <td className="px-2 py-2">{seat.section}</td>
                        <td className="px-2 py-2">{seat.rowLabel}</td>
                        <td className="px-2 py-2">{seat.seatNumber}</td>
                        <td className="px-2 py-2">{seat.grade}</td>
                        <td className="px-2 py-2">{seat.price.toLocaleString()}</td>
                        <td className="px-2 py-2">{seat.status}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </Card>
        </div>
      </section>

      {errorMessage ? <p className="mt-4 text-sm text-red-600">{errorMessage}</p> : null}
      {notice ? <p className="mt-4 text-sm text-blue-700">{notice}</p> : null}
    </main>
  );
}
