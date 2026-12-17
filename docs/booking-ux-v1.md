# Booking UX

Page and section titles stand on their own without decorative uppercase/eyebrow labels. Booking steps, status badges, deadlines and error messages remain visible; red is reserved for meaningful emphasis rather than repeated title ornaments.

- Sports starts with required home-team buttons. Selection remains in the `homeTeam` URL parameter.
- Guest booking clicks navigate to login in the original window, retaining the selected team URL. After login the schedule is restored with guidance; a fresh seat-selection click opens the dedicated popup, avoiding automatic-popup blocking.
- Login and the public-only route guard share the same validated return destination. Becoming authenticated must not replace a seat-window or schedule return path with the home page. External and cyclic login/signup return URLs are rejected.
- The team picker is a non-scrolling grid: two columns on mobile and five from 768px. Local KBO emblems accompany smaller visible team names; image failures retain the name/action. Original emblem sources and rights notes are in `frontend/public/team-logos/`.
- General booking, presale and unopened games are quick filters. Detailed conditions are collapsed on desktop and mobile.
- Selecting a different team clears detailed conditions. No-result recovery can preserve the team.
- The seat action bar shows selection count, estimated total and a next-step action. Selecting seats alone does not reserve them.
- Advancing from seats creates the hold before discount/delivery steps. The payment deadline stays server-authoritative.
- Explicit option-edit links return with `review=1` and a saved draft bound to the original deadline. This path preserves the hold; it must not consume pending-checkout release records.
- Returning to select different seats uses the existing release/reentry flow. Option edits never restart either countdown.
- Final checkout shows saved choices and the server order amount, with one payment action.
- Successful but partially applied or pending confirmation results prioritize booking status and never suggest another payment.
- Failed/cancelled results prioritize the schedule; selecting seats again remains secondary.
- Ticket actions distinguish mobile entry QR, paper pickup information and inactive-ticket details.
- Ticket lists and details load entry information independently of refund eligibility. Refund outages must not hide existing tickets or QR access.
- Refund submission requires a native modal confirmation with the game and affected seats; keeping tickets or pressing Escape must not submit cancellation. Failed post-refund refreshes are distinguished from failed cancellation requests.
- Cross-window auth uses BroadcastChannel plus a storage-event fallback, transmitting only random event/source IDs and a sign-in/out type. Tokens are never persisted or sent in those signals. Sign-in signals revalidate with the server; sign-out invalidates pending responses so they cannot restore an old session.
- Empty schedules distinguish no upcoming home games from filter-hidden games. Only the latter offers detail-filter reset.
- Completion pages prioritize selected seats, price and delivery choices; technical metadata remains collapsed. Display dates share the Korean/Korea-time formatter across user and admin screens.

## Local KBO names

The nine stadium templates already use real KBO club names. The operations fixture uses LG Twins at home against Doosan Bears at Jamsil, completing the ten home teams without inventing an eleventh club. These are fictional demonstration fixtures, not the official KBO schedule.

Run `./scripts/ops-simulation/normalize-kbo-fixture-names.ps1` to upgrade old local fixture labels in existing game and ticket/reporting snapshots without deleting reservations or changing IDs. The script is idempotent. Do not rerun the destructive simulation seed just to rename teams. New simulation seeds identify their fixture using `status_reason` as well as names, so ordinary LG/Doosan games are not selected for cleanup.

## Verification

- `npm --prefix frontend test`
- `npm --prefix frontend run lint`
- `npm --prefix frontend run build`
- `npm --prefix frontend run test:browser-e2e -- booking-ux.spec.ts`
- `npm --prefix frontend run test:browser-e2e -- account-ticket-ux.spec.ts`

The isolated browser UX test mocks all API requests. It does not approve a payment or send mail. Set `PLAYWRIGHT_BASE_URL` to a running frontend preview when Docker is unavailable.
