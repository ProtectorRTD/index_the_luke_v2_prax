# R2 Order filters — why the reference solution works

The reference is one migration, `V02_101__order_filters.sql`, and one code change in
`OrderSearchRepository.byNumber`.

## Order by number: 10 304 → 4 pages

`WHERE CAST(id AS text) = :number` compares an expression, not the column. The primary key index is on `id`,
so the database reads every order, converts its id to text and compares strings. This is the *numeric
strings* case from the book, turned around: here the column is the number and the code made it a string.

The fix is in the code: parse the number once and compare `id = :id`. The plan becomes an `Index Scan` on
`orders_pkey`, about four pages: three levels of the index and one table page.

The answers must not change for input that is not a canonical number: `CAST(id AS text)` never produces
leading zeros, a sign or spaces, so `0830947` or `+830947` never matched. The reference rejects such input
before it reaches the database, so it still returns nothing.

## Orders by customer email: 289 228 → 87 pages

Two problems stacked on top of each other.

The first one is the familiar one: `lower(email) = lower(:email)` cannot use the index on `email`. An index on
`lower(email)` fixes the access to customers.

The second one is the one that made it take half a second. Without statistics on `lower(email)` the planner
guesses how many customers match — and it guesses a fraction of a percent of the table, hundreds of rows. For
that many customers it thinks the fastest way to "the newest 50 orders" is to walk the orders by
`created_at` backwards and check each one. In reality there is one customer, so the walk goes through most of
the table.

An index on an expression gets statistics of its own, but only after `ANALYZE`. The migration runs
`ANALYZE customers` right after creating the index. Now the planner knows the expression is unique enough,
finds the customer first, then uses the R0 index on `orders (customer_id, created_at)`.

## Status and period: 831 → 89 pages

Finance's index is `(created_at, status)`. For `status = 'pending' AND created_at BETWEEN ...` the scan starts
at the first date and stops at the last one; `status` is only checked inside that range. The scan reads all
orders of the period, whatever their status — and pending orders are a few percent of them.

The book's rule: **equality first, range last**. On `(status, created_at)` the scan starts at
`('pending', from)` and stops at `('pending', to)`: only the orders it returns. The count and the list both
use it. The finance index stays — its report filters on a date first.

## Email suggestions: 1 408 → 230 pages

`lower(email) LIKE 'martin.or%'` can use a B-tree as an access predicate only if the index order is plain
byte order. The database runs with the `C.UTF-8` collation, which PostgreSQL does not treat as plain `C`
for this purpose, so a default `lower(email)` index cannot serve `LIKE`. The plan then walks the whole
`email` index (it is sorted by `email`, the `ORDER BY` column) and filters.

`text_pattern_ops` builds the index in byte order regardless of collation. The prefix becomes a range:
`lower(email) ~>=~ 'martin.or' AND lower(email) ~<~ 'martin.os'`. One index serves both the exact lookup
and the prefix search.

What is left — about 230 pages — is the top-N sort: the index is ordered by `lower(email)`, the query by
`email`, so the database reads every matching customer (around a hundred for a nine-letter prefix) and
sorts. Changing `ORDER BY` to `lower(email)` would avoid that, but it would change the answers when two
emails differ only in case.
