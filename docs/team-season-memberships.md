# Team and Season Memberships

## Scope

- Each of the ten KBO clubs has a presale plan and a season-ticket plan.
- `membership_plans.team_code` owns the club scope. The plan code must match that club.
- Subscriptions belong to one club plan and one calendar season in Asia/Seoul.
- A member can join multiple clubs. Joining one club never grants access to another club's home games, including away games played in the same stadium.
- Presale admission checks both the membership's club and the game's season. Seat assignment for `SEASON_TICKET` also requires the matching club's season-ticket entitlement.
- Display names include the season and club. Product selection is retained in `/memberships?team=LG`.

## Existing Accounts

V51 removes invalid unscoped demo plans, their benefits and their subscriptions. They are not retained as membership history or presented as selectable products. `team_code` is mandatory in the database, and the entity factory requires a valid matching club plan. No club is inferred from user activity, and no account is automatically enrolled. Users must explicitly join a club plan.

All new plans remain free demo products, matching the previous setup. Positive-price products still cannot be enrolled without a payment flow. Existing issued tickets are not cancelled or modified by this migration.

## Season Ticket Seats

After enrollment, the member chooses a fixed seat in the membership page. The authenticated backend verifies the club/season entitlement and resolves the selected game-seat ID to a physical seat. Reservation-service owns the resulting allocation, keyed by club, calendar season, stadium, section, row and seat number. One subscription can have one immutable fixed seat. This feature requires reservation-service runtime mode.

The allocation automatically excludes that physical seat from ordinary bookings in all matching home games, including games added later. Away games, other stadiums and other seasons are independent. The game-seat API synchronizes seat identities and overlays allocated seats as unavailable. The ordinary hold path checks allocations again while holding the same catalog row locks used by allocation. Missing seat identity or unavailable reservation-service fails closed, never silently falling back to ordinary availability.

Catalog sync and season allocations share a database lock. Allocation also locks all existing matching future game-seat rows before checking both authoritative reservations and source catalog occupancy. Any active hold, confirmed reservation or unavailable source seat aborts allocation with no partial claims. Repeating the same request is idempotent; a different seat or a competing owner's request is rejected.

This reservation is independent of individual match reservation expiry/cancellation, so those operations cannot accidentally release a whole-season seat. No automatic self-service release/change is provided. Staff must reconcile season-ticket termination before deliberately removing an allocation.

Game-specific ticket issuance remains the existing administrator flow, restricted to the fixed seat's owner when a season allocation exists. Automatic whole-season ticket issuance, season-ticket payment, renewals and proration are not included. Already issued tickets are not changed.

## Checks

- LG membership permits LG home games, not Doosan home games at Jamsil.
- Unscoped legacy plans and next-year games grant no access.
- Unavailable seats and non-members cannot receive season-ticket assignments.
- Same-club duplicate enrollment is idempotent; each club's subscription is independent.
- Existing membership dates remain unchanged. New enrollment ends at January 1 of the next year (exclusive).

With the local isolated stack running, `./scripts/msa/smoke-season-fixed-seat.ps1` verifies the PostgreSQL allocation, duplicate rejection, new-game projection and ordinary hold guard with temporary synthetic seats. It does not create payments or tickets and removes its fixture rows after the check.
