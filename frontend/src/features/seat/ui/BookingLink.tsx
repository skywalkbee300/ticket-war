import { Link, type LinkProps, useLocation } from "react-router";
import { isBookingWindow } from "./booking-window";
import { useState } from "react";

function openInMainWindow(path: string): boolean {
  const url = new URL(path, window.location.origin);
  try {
    if (window.opener && !window.opener.closed && window.opener.location.origin === window.location.origin) {
      window.opener.location.assign(url.href);
      window.opener.focus();
      return true;
    }
  } catch { /* Cross-origin openers must not be reused. */ }
  return false;
}

export function BookingLink({ to, onClick, ...props }: LinkProps) {
  const [showFallback, setShowFallback] = useState(false);
  const { pathname } = useLocation();
  const dedicated = isBookingWindow(pathname);
  const path = typeof to === "string" ? to : null;
  const seats = path?.match(/^\/games\/(\d+)\/seats(.*)$/);
  const destination = dedicated && seats ? `/seat-window/games/${seats[1]}${seats[2] || "?reenter=1"}` : to;
  const mainWindow = dedicated && path !== null && !seats && !path.startsWith("/payments/") && !path.startsWith("/seat-window/");
  return <><Link {...props} target={props.target ?? (mainWindow ? "_blank" : undefined)} rel={mainWindow ? "noopener noreferrer" : props.rel} to={destination} onClick={(event) => {
    onClick?.(event);
    if (!event.defaultPrevented && mainWindow && path && event.button === 0 && !event.ctrlKey && !event.metaKey && !event.shiftKey && !event.altKey && !props.target) {
      if (openInMainWindow(path)) event.preventDefault();
      else setShowFallback(true);
    }
  }} />{showFallback && path ? <span className="basis-full text-xs leading-6 text-ink-600">새 창이 열리지 않았나요? <a className="inline-flex min-h-10 items-center font-semibold underline" href={path} target="_self">현재 창에서 보기</a></span> : null}</>;
}
