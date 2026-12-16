# Booking window and checkout time policy

- Seat admission uses the queue session deadline (10 minutes in the local profile).
- Choosing seats is local selection, not a reservation hold.
- Proceeding to discounts creates the hold. The original server `holdExpiresAt` starts the payment window (8 minutes in the local profile).
- Discount, delivery and provider checkout share that deadline. Refreshing or preparing checkout must not renew it.
- Checkout preparation caps the signed token deadline at the earliest reservation hold deadline.
- The held-only payment entry API verifies user, game, seat, reservation identity, price and expiry. It cannot create a new hold and does not require another queue permit.
- Refresh restores owned holds through the reservation service, not the eventually consistent backend seat projection.
- Ticket type, coupon input, delivery choice, payment choice and stage are stored per game and original hold deadline. Refresh restores the draft; reentry, completion and explicit exit clear it.
- Retrying payment entry revalidates choices for existing READY payments without creating another payment or renewing the hold. Finalized payments cannot be edited.
- Returning to seat selection releases holds and reenters the queue. A new seat timer starts only after admission.
- Expired checkout blocks further payment actions and offers seat reentry. The server remains authoritative even if browser storage or time is modified.
- Explicit booking-window exit releases known holds before closing. Closing through browser chrome relies on the existing server hold TTL.

## UI hierarchy

- Home: upcoming game schedule first; auxiliary navigation below.
- Seats: section selection, seat workspace, selection summary.
- Discounts: ticket type and coupon request; original payment countdown in the header.
- Delivery: receipt method and payment choice, then provider checkout.
- Checkout: server order and amount, one final payment button.
- Result: completed, confirmation pending, failed/cancelled states and a prominent next action; technical details collapsed.
- Tickets: game, seat and entry instructions first; payment information collapsed.

## Local validation

Frontend tests cover 5-minute remaining time after refresh, expiry, deadline cleanup and reservation-owner restore without queue admission. Reservation tests cover owned hold reads, other-user rejection, expiry rejection and no renewal. Payment tests verify checkout deadline capping.

The opt-in Toss browser test checks discount refresh, original deadline persistence, held-only entry, responsive layout, real widget rendering and explicit exit cleanup. It does not approve a payment. SMTP is disabled during local verification.

Pricing configuration is separate: unconfigured ticket types retain the base price, and unregistered coupon changes are rejected rather than silently ignored. This change does not introduce discount policies or provider contracts.
