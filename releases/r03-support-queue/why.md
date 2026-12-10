# R3 Support queue — why the reference solution works

The reference is one migration, `V03_101__support_queue.sql`. No code changes.

## Why the status index did nothing: 6 972 pages before and after

`status IN ('open', 'pending')` matches about 30 000 of 500 000 tickets, 6%. They were created over five
years and are spread over the whole table: an index scan would visit nearly every table page anyway, one
random read per row. The planner knows that from the statistics and reads the table sequentially. The
index on `status` is never used — and it is 426 pages, a third of the table's primary key, updated on every
status change.

A column with a handful of values is a poor index on its own. Here, the useful thing is not to *search* by
status but to *leave out* the 94% of tickets that are history.

## Agent queue: 6 972 → 49 pages, load per agent: 6 972 → 145 pages

`CREATE INDEX ... ON tickets (assignee_id, created_at, id) WHERE status IN ('open', 'pending')` holds only
queue tickets: 149 pages against roughly 1 500 for the same index over all tickets.

The agent queue uses it like any concatenated index: equality on `assignee_id`, rows already in
`created_at, id` order, stop after 50. The planner may use a partial index only when it can prove that the
query's `WHERE` implies the index's `WHERE`; here the query has the very same condition, written as a
literal in the SQL. With `status IN (:a, :b)` bound as parameters, that proof could fail.

The load page needs `assignee_id` and a count — all in the index, so it is an `Index Only Scan` over the
whole (small) index, no table pages at all.

Compare with full indexes:

| Index | unassigned | agent queue | load |
| --- | --- | --- | --- |
| `(assignee_id, status, created_at)` | 837 | 1 047 | 6 972 |
| `(status, assignee_id, created_at)` | 837 | 1 121 | 150 |
| partial `(assignee_id, created_at, id)` | 829 | 49 | 145 |

With `status` among the columns, `IN` with two values turns the scan into two ranges; the rows of each range
are in date order, but the two together are not, so the database reads all of an agent's queue tickets and
sorts them. With `status` in the index's `WHERE`, there is one range in the right order.

## Unassigned queue: 13 944 → 54 pages

The partial index above contains the unassigned tickets too, and `assignee_id IS NULL` is a perfectly good
`Index Cond` in PostgreSQL (unlike Oracle, which does not index all-`NULL` keys). But the plan reads all 869
unassigned queue tickets and sorts them: the planner treats `assignee_id = 5` as "this column is a constant,
the rows are in `created_at` order", and does not do the same for `assignee_id IS NULL`.

A second partial index, `(created_at, id) WHERE assignee_id IS NULL AND status IN ('open', 'pending')`, holds
exactly the unassigned queue, in queue order: six pages. The list reads 50 entries and their table rows; the
count is an `Index Only Scan` of those six pages.

Together the two new indexes take 155 pages — a third of the status index they replace.
