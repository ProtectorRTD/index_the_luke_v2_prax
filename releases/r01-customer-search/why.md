# R1 Customer search: write-up

## What was wrong

| Endpoint | Before | Why |
| --- | --- | --- |
| `search-by-email`, `search-by-phone` | 1 408 pages | no index on `email` or `phone`: a `Seq Scan` of all customers for one row |
| `search-by-name` | 256 pages | the only index with the name columns is `(country, last_name, first_name)`; without a country the scan cannot start at one place and reads the whole index |
| `search-by-name-in-country` | 31 pages | fine: all three columns of the index are known |
| `customer-open-tickets` | 7 040 pages | no index on `tickets.customer_id`: a `Seq Scan` of 500 000 tickets |

The name search is the lesson of the release. The plan does show the analytics index, so it looks fine at a
glance. Look closer: `Index Cond` holds `last_name` and `first_name`, but the scan starts at the first entry
of the index and walks to the last one, checking every entry. An index on `(a, b, c)` is sorted by `a`
first; entries with the same `(b, c)` are spread over all values of `a`.

## The reference fix

```sql
CREATE INDEX customers_email_idx ON customers (email);
CREATE INDEX customers_phone_idx ON customers (phone);
DROP INDEX customers_country_name_idx;
CREATE INDEX customers_name_country_idx ON customers (last_name, first_name, country);
CREATE INDEX tickets_customer_status_created_idx ON tickets (customer_id, status, created_at);
```

Score 2 307 instead of 216 641.

- Names first: one index serves the search with a country (all three columns) and without it (the first two).
  The analytics report filters by country and lists by name, so it keeps an index it can use — the name
  columns plus country — it just is not the leading column any more.
- The tickets tab knows `customer_id` and `status` and sorts by `created_at`: with all three in that order,
  the 20 newest open tickets are the last 20 entries of one contiguous range. 4 pages.

## Other solutions that pass

| Choice | Effect |
| --- | --- |
| Keep the analytics index, add `(last_name, first_name)` | passes; one more index to maintain on every insert |
| `(first_name, last_name)` | passes too: both are equality conditions, the order between them does not matter for this search |
| `tickets (customer_id)` only | ~58 pages instead of 4: reads every ticket of a big customer, then filters and sorts |

The name search stays at ~86 pages: a name like `novak jana` matches ~80 customers, and the page sorts them by
`id` after the name, which forces reading all of them before taking 50. An index on
`(last_name, first_name, id)` returns them already in that order. Try it and compare the score.

## In production

"Add the index the report needs" without looking at the other queries on the table is how a database ends up
with five indexes that start with the wrong column. Order the columns of a composite index by how the
queries use them: the columns that every query knows, first.
