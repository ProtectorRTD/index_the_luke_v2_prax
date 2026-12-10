## Where to look

Three pages, four statements. Open each page and look at the requests in the lab panel: they all read about
the whole tickets table, whatever they return.

## What to look at in the plan

- Is `tickets_status_idx` used at all? How many rows does `status IN ('open', 'pending')` match, out of
  how many? Look at the planner's estimate on a `Seq Scan` and think about what the index would cost:
  one table page per matching row, in random order.
- Once you have an index that starts with `assignee_id`: for the agent queue, is there a `Sort` above the
  index scan? For the unassigned queue? `assignee_id = 5` and `assignee_id IS NULL` look alike, but the
  planner does not treat them alike when it decides whether the rows already come in `ORDER BY` order.

## Which part of the book

- *Partial Indexes*: an index can hold only the rows a `WHERE` clause selects. The condition that is the same
  in every query — here, "in the queue" — goes into the index's `WHERE`, not into its columns.
- *NULL in the Oracle Database*: Oracle leaves rows with all-`NULL` keys out of the index, PostgreSQL does not:
  `IS NULL` can be an `Index Cond` here.
- Chapter 2, *Concatenated Keys*, again: what the index is ordered by decides whether `ORDER BY ... LIMIT 50`
  can stop after 50 rows.

## What to change

- Drop the status index: it does not help and it costs space and writes.
- A partial index for the agent queue: `WHERE status IN ('open', 'pending')`, ordered by agent, then by the
  `ORDER BY` columns. Check that the load page can read it alone (`Index Only Scan`).
- The unassigned queue needs the order `created_at, id` among unassigned queue tickets. One more partial
  index whose `WHERE` also says `assignee_id IS NULL` is tiny and gives exactly that order.
