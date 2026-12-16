# Baseball booking schedule

- The schedule shows upcoming games within 14 Korea-time calendar dates, including today. Games that have started or reached booking close are excluded.
- Unopened games remain visible in that window with their opening time and a disabled action.
- Selecting a team filters by `homeTeam`, not appearances as an away team. A home team must be selected before any schedule rows appear; there is no all-teams option. Resetting filters also clears the team selection.
- With the default 10080-minute policy, general booking opens at 11:00 Korea time on the calendar date seven days before the game, regardless of game start hour.
- Presale opens at 10:00 on that date and requires server-verified priority booking eligibility. No priority user can bypass the earlier opening boundary.
- Explicit non-default stadium lead-minute policies remain overrides; existing closing deadlines remain in force.
- Queue token issuance and gateway hold admission both check the same backend schedule and eligibility. Backend compatibility holds and administrative calendars use the same opening calculation.
- Game list metadata carries general, presale and close timestamps; the UI uses those values, with a default fallback for older responses.

## Related safety fixes

- Sports home-team selection is stored in the `homeTeam` URL query parameter. Reloads, shared links and browser back/forward restore the selection. Unknown teams show the selection prompt; resetting removes only this parameter.

- Toss context reentry reuses an existing READY order only when user, game, payment set and amount match. Payment rows are locked in stable order before order rows in context and confirmation.
- Uncorrelated reservation cancellation/expiry without a payment Saga is processed as normal hold termination. Events identifying a payment still fail/retry if their Saga is missing.
- Unpaid positive-price membership creation is rejected on the server; valid existing membership access is unaffected.
