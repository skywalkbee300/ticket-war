import { useEffect, useState } from "react";
import { getActiveBookingNoticesApi } from "@/features/booking-ops/api/booking-ops-api";
import type {
  BookingNoticeTargetScreen,
  BookingOpsNotice,
} from "@/features/booking-ops/model/types";

interface NoticeBannerProps {
  screen: BookingNoticeTargetScreen;
}

export function NoticeBanner({ screen }: NoticeBannerProps) {
  const [notices, setNotices] = useState<BookingOpsNotice[]>([]);

  useEffect(() => {
    let mounted = true;

    void (async () => {
      try {
        const response = await getActiveBookingNoticesApi(screen);
        if (mounted) {
          setNotices(response.notices);
        }
      } catch {
        if (mounted) {
          setNotices([]);
        }
      }
    })();

    return () => {
      mounted = false;
    };
  }, [screen]);

  if (notices.length === 0) {
    return null;
  }

  return (
    <section className="mb-6 space-y-2">
      {notices.map((notice) => (
        <article
          key={notice.noticeId}
          className="rounded-2xl border border-amber-200 bg-amber-50 px-4 py-3 text-sm text-amber-900"
        >
          <p className="font-semibold">{notice.title}</p>
          <p className="mt-1 whitespace-pre-line">{notice.message}</p>
        </article>
      ))}
    </section>
  );
}
