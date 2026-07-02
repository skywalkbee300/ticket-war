import { useEffect, useState } from "react";
import { getActiveBookingContentsApi } from "@/features/booking-ops/api/booking-ops-api";
import type {
  BookingNoticeTargetScreen,
  BookingOpsContent,
} from "@/features/booking-ops/model/types";

interface ContentGuidePanelProps {
  screen: BookingNoticeTargetScreen;
}

export function ContentGuidePanel({ screen }: ContentGuidePanelProps) {
  const [contents, setContents] = useState<BookingOpsContent[]>([]);

  useEffect(() => {
    let mounted = true;

    void (async () => {
      try {
        const response = await getActiveBookingContentsApi(screen);
        if (mounted) {
          setContents(response.contents);
        }
      } catch {
        if (mounted) {
          setContents([]);
        }
      }
    })();

    return () => {
      mounted = false;
    };
  }, [screen]);

  if (contents.length === 0) {
    return null;
  }

  return (
    <section className="mb-4 grid gap-3 md:grid-cols-2 xl:grid-cols-3">
      {contents.map((content) => (
        <article
          key={content.contentId}
          className="overflow-hidden rounded-2xl border border-line-200 bg-white shadow-sm"
        >
          {content.imageUrl ? (
            <img src={content.imageUrl} alt="" className="h-28 w-full object-cover" />
          ) : null}
          <div className="p-4">
            <p className="text-xs font-semibold uppercase tracking-[0.14em] text-brand-700">
              {content.contentType}
            </p>
            <h2 className="mt-1 font-semibold text-ink-900">{content.title}</h2>
            <p className="mt-2 whitespace-pre-line text-sm text-ink-700">{content.body}</p>
          </div>
        </article>
      ))}
    </section>
  );
}
