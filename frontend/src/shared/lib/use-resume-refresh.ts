import { useEffect, useState, type RefObject } from "react";

export function useResumeRefresh(busy: RefObject<boolean>): number {
  const [version, setVersion] = useState(0);
  useEffect(() => {
    let last = -Infinity;
    const refresh = () => {
      if (document.visibilityState === "hidden" || busy.current || Date.now() - last < 300) return;
      last = Date.now();
      setVersion((value) => value + 1);
    };
    window.addEventListener("focus", refresh);
    window.addEventListener("online", refresh);
    document.addEventListener("visibilitychange", refresh);
    return () => {
      window.removeEventListener("focus", refresh);
      window.removeEventListener("online", refresh);
      document.removeEventListener("visibilitychange", refresh);
    };
  }, [busy]);
  return version;
}
