# Ticket gift policy

- A pending gift does not transfer ownership. Declining, revoking or expiring a pending gift does not consume the transfer.
- A successful acceptance transfers ownership once and rotates the QR nonce. Further gift requests are rejected.
- The current recipient of an accepted, unused mobile ticket can return it to the original sender. This is a return of ownership, not a refund or a new gift. Checked-in tickets, canceled tickets and tickets for canceled games cannot be returned.
- Return is an authenticated POST to `/api/v1/tickets/{ticketNumber}/gift/return` with no request body. It rotates the QR nonce again and retains the accepted-transfer timestamp in the `RETURNED` state. The returned ticket cannot be gifted again.
- The ticket row lock serializes gift acceptance, return and check-in. After ownership moves, only the current owner can fetch the new entry QR.
