# R4 Activity — why the reference solution works

The reference is one migration, `V04_101__activity.sql`, with two indexes. No code changes.

## Last purchases: 594 → 16 pages

With the growth team's index `(user_id, created_at)` the plan is:

```
Bitmap Heap Scan on events
  Recheck Cond: (user_id = 7)
  Filter: (type = 'purchase')
  Rows Removed by Filter: 926
  Heap Blocks: exact=957
  ->  Bitmap Index Scan on events_user_created_at_idx
        Index Cond: (user_id = 7)
```

The index finds all of the user's events — 977 for a heavy user — and the database reads each of them from
the table to look at `type`. The events of one user are spread over the whole year, so that is almost one
table page per event. Then it throws away 95% of them. The cost is proportional to the *user's whole history*,
not to the 20 rows shown — that is why the best customers have the slowest page, and why it would keep
getting slower.

`(user_id, type, created_at)`: both equalities first, then the sort column. The scan starts at the newest
purchase of the user and reads 20 entries; `type` became an access predicate.

The timeline keeps its index `(user_id, created_at)`; it was not the problem.

## Daily numbers: 7 664 → 25 pages

```
Index Only Scan using events_user_created_at_idx on events
  Index Cond: ((created_at >= '2025-06-02') AND (created_at < '2025-06-03'))
  Buffers: shared read=7648
```

This plan is the trap of the chapter. It does use an index, and PostgreSQL even calls the condition an
`Index Cond`. But the index starts with `user_id`: the entries of one day are scattered between all users, so
the scan has to read the whole index (7 648 pages) and check `created_at` in each entry. In the book's terms
`created_at` is an *index filter predicate* here: it filters, it does not limit the scan. Twice the data —
twice the pages; with ten times the data at `m` the "fast index-only scan" reads 76 000 pages. In a staging
database with a tenth of the data it looked fine.

`(created_at, user_id)`: the day is one contiguous range at the start of the key — an access predicate — and
`user_id` is in the index, so the count needs no table pages. The scan reads the 5 480 entries of that day,
about 25 pages, at any table size. At `m` a day has ten times the events, so it reads ten times the pages:
proportional to the result, not to the table.

A plain index on `(created_at)` reads ~75 pages at `s`: the entries plus the table pages for `user_id`. It
fits the budget too; the covering one is just cheaper.
