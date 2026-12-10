## Where to look

Open a user page for a user with a low id (say 7) and one for a user with a high id (say 50000), then the
daily numbers. In the lab panel, compare pages read with rows returned for each statement.

## What to look at in the plan

- Both slow statements use `events_user_created_at_idx`. For each, find which conditions are in
  `Index Cond` and which are in `Filter`, and read `Rows Removed by Filter`.
- For the daily numbers: the `Index Cond` does mention `created_at` — and yet the scan reads every page of
  the index. Which column does the index start with? PostgreSQL prints a condition on a later column as
  `Index Cond` even when it cannot limit where the scan starts and stops: in the book's terms it is an
  index filter predicate. Would this scan read more or less with twice the data?
- For the purchases: why is a user with a thousand events slower than a user with ten?

## Which part of the book

Chapter 3, *Data Volume*: the same index, the same query — and a response time that depends on how much
data there is, because part of the `WHERE` clause is checked only after rows are read (an index filter
predicate). Access predicates decide where a scan starts and stops; filter predicates only throw rows away.

## What to change

- Purchases: the type is an equality; put it in an index before the range/sort column, so it becomes an
  access predicate. Keep the timeline within its budget.
- Daily numbers: the range is on `created_at`; it needs an index that *starts* with `created_at`. If that
  index also contains `user_id`, the count does not need the table at all.
