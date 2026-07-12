# Virtual stadium operational validation v1

The nine stadium templates are synthetic test fixtures, not licensed reproductions of official
stadium inventories. They provide production-sized cardinality and deterministic section/row/seat
keys for booking, queue, WebSocket, and migration rehearsal.

Run the static migration contract through the release preflight. With the local PostgreSQL service
running, validate the migrated rows as well:

```powershell
powershell -ExecutionPolicy Bypass -File scripts/release-candidate/check-virtual-stadium-operational-data.ps1
```

The database check requires:

- exactly 9 virtual games and 9 active virtual templates;
- 13 sections and 4,084 seats per game, 36,756 seats in total;
- positive prices and seat numbers;
- unique `(game, section, row, number)` keys;
- contiguous numbering within every row;
- only supported seat statuses;
- 13 valid generation rules per template.

Before replacing a virtual template with licensed stadium data, preserve stable section identifiers,
run the same validator with the new expected capacity, and review price/accessible-seat metadata with
the club operator. Do not infer official capacity or pricing from these fixtures.
