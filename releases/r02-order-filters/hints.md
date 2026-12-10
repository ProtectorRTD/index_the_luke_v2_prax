## Where to look

Each of the four ways in is one or two statements. Try all four on the orders screen, then open the requests
in the lab panel and sort them by pages in your head: three of them read far more than they return.

## What to look at in the plan

- Order number: which column is compared, and with what type? Is there an `Index Cond` or a `Filter`?
- Customer email: the index on `email` exists. Does the plan use it for `lower(email) = ...`? And once you
  have an index that fits, compare the planner's row estimate with the actual rows — before and after
  `ANALYZE`.
- Status and period: the plan uses the finance index. Look at its `Index Cond`: which part of it limits
  where the scan starts and stops, and which part is only checked row by row?
- Suggestions: is the prefix in `Index Cond`, or is the index walked in full and filtered?

## Which part of the book

- *Obfuscated Conditions → Numeric Strings*: a column wrapped in a conversion is a different expression;
  the index on the column does not help.
- *Functions → Case-Insensitive Search*: index the expression the query uses. Note that an index on an
  expression gets statistics of its own only after `ANALYZE`.
- *Searching for Ranges → Greater, Less and Between*: equality columns first, the range column last.
- *Indexing LIKE Filters*: only the part before the first wildcard can be used as an access predicate.
  In PostgreSQL, a B-tree can serve `LIKE 'abc%'` only under the `C` collation or with a special
  operator class; look up `text_pattern_ops`.

## What to change

- Order number: compare `id` with a number, not `CAST(id AS text)` with a string. That is a change in
  `OrderSearchRepository`; keep the answers identical for input that is not a valid number.
- Customer email: an index on `lower(email)`, then `ANALYZE customers` in the same migration.
- Status and period: an index on `(status, created_at)`. Keep or drop the finance one.
- Suggestions: one index on `lower(email)` can serve both the email lookup and the prefix search if you
  pick the right operator class.
