# Coupon Wallet and Checkout Discounts

## Runtime ownership

The active MSA gateway cutover profile routes `/api/v1/coupons/**` and
`/api/v1/admin/coupons/**` to reservation-service. Its Flyway V5 migration owns
`reservation_coupons`, `reservation_coupon_wallet`, and `reservation_discount_policies`.
No service reads another service's coupon tables. The historical backend
`/api/v1/admin/pricing/promotions` API remains a legacy-only API; its records are
not automatically copied into the isolated Reservation database. Create new
campaigns at `/admin/coupons`. Shared-monolith mode does not expose the new wallet.

## Usage policies

- PUBLIC_REPEATABLE: shared code, repeat usage allowed.
- PUBLIC_ONCE_PER_USER: shared code, one active or confirmed order per account.
- UNIQUE_ONCE: one generated code, bound to the first account registering it.
  Generate additional coupons to distribute additional unique codes.

Registration is idempotent and does not consume a coupon. A registration stores
the original expiry; later campaign edits cannot extend existing grants.
Coupon row locks serialize registration and checkout validation.

## Price and lifecycle

One coupon applies to an entire order (maximum two seats), not once per seat.
Ticket-target discounts apply first, then a single fixed/percentage coupon.
The server quotes prices and revalidates those exact amounts when preparing the
existing holds. A changed quote fails rather than accepting a client amount.
The discounted amounts are allocated to individual seats; no seat payment may
be zero. Free orders are not implemented.

Coupon usage is derived from Reservation's own authoritative state:
active HOLDING/PAYMENT_PENDING = reserved; CONFIRMED = used;
all seats cancelled/failed/expired = restored. A partial cancellation does not
restore the coupon while another seat in that order remains active/confirmed.
Restoration never changes the original expiry. Expired coupons are omitted from
the default wallet list but remain visible in history.

Changing options after a payment order has already been prepared requires
releasing the checkout and selecting seats again. Existing orders cannot be
silently repriced. Retries with identical options reuse the original price.

## Eligibility and payment

Discount rates default to 0%, never an invented legal or stadium entitlement.
Administrators configure rates and proof requirements. Proof-required targets
use PAPER_PICKUP; no online verification or document upload is claimed.
Receipt method is selected before the PG; actual payment method is selected in
the PG widget. The receipt screen no longer asks for it or displays a guessed
method in its summary.

## Validation

- Reservation CouponServiceTest covers registration, per-order amount,
  repeated/unique usage, whole versus partial cancellation, expiry, and proof.
- Frontend CouponWallet tests cover registration inside checkout, selecting a
  wallet coupon, scope mismatch, and expired-history visibility.
- Existing Reservation and frontend test suites remain required.
