import { useLocation, useNavigate } from "react-router";
import { useAuth } from "@/features/auth/model";
import { openSeatSelectionWindow } from "./open-seat-selection-window";

export function useSeatSelectionEntry() {
  const { isAuthenticated } = useAuth();
  const location = useLocation();
  const navigate = useNavigate();
  const pendingId: unknown = location.state?.bookingGameId;
  const pendingGameId = typeof pendingId === "number" && Number.isSafeInteger(pendingId) && pendingId > 0 ? pendingId : null;

  function enterSeats(gameId: number) {
    if (!Number.isSafeInteger(gameId) || gameId <= 0) return;
    if (!isAuthenticated) {
      void navigate("/login", { state: {
        from: `${location.pathname}${location.search}`,
        bookingGameId: gameId,
        message: "로그인 후 원래 경기 목록에서 예매를 계속할 수 있습니다.",
      } });
      return;
    }
    // Open only from a fresh click, not an async login callback blocked by browsers.
    openSeatSelectionWindow(gameId);
    if (pendingGameId) void navigate(`${location.pathname}${location.search}`, { replace: true, state: null });
  }

  return { enterSeats, pendingGameId: isAuthenticated ? pendingGameId : null };
}
