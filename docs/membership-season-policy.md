# Membership season policy

- Public membership plans are `PRESALE_BASIC` (presale) and `SEASON_TICKET_MEMBERSHIP` (season-ticket booking eligibility).
- Membership uses the current calendar season in `Asia/Seoul`: January 1 inclusive through January 1 of the next year exclusive.
- Joining in July or October does not extend the membership into the next year. Actual game schedules are independent of these administrative validity dates.
- A membership grants booking eligibility only for games in the same Korea-time season year. It does not automatically issue tickets or cover another season.
- The current API subscribes to the current season; next-season advance sales are not enabled.
- Season-ticket history remains available and is grouped by the game's season year in the portal.
- Retired membership plans and benefits are disabled. Historical subscriptions are retained, not deleted.
- Migration V49 aligns existing subscriptions for the two supported plans to the calendar year of their original start date. Their old rolling-duration end dates can consequently become earlier.
- `durationDays` remains for API compatibility and reports 365 or 366 days; the UI displays the season year instead.

Paid membership checkout and specific club/game coverage remain separate policy work. The season-ticket membership here is booking eligibility, not a promise of a paid all-games admission product.
