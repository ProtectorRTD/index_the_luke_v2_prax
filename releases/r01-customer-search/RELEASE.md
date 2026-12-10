# R1 Customer search

**Book:** chapter 2, *The Where Clause*, the part about the equals operator: primary keys, concatenated keys,
slow indexes.

Support stops asking customers for their customer number: now they can look people up.

## What shipped

- **Customer search** (`/search/customers`): by email, by phone, by last and first name, optionally within
  a country. Every field is an exact match.
- **Tickets tab** of a customer (`/customers/{id}/tickets`): the customer's tickets in one status, newest first.
  Agents open it with status `open` on every call.
- A migration from the analytics team: the index `customers_country_name_idx` on
  `(country, last_name, first_name)` for their "customers by country" report.

## What people say

> "Looking someone up by email or phone takes noticeably long. We do it on every single call."
> — support agent

> "Name search is fast when I pick the country. Customers usually don't tell us their country, though,
> and without it the search is much slower. Isn't there an index on names already?" — support agent

> "The tickets tab is the slowest thing I open all day." — support team lead

> "Please don't break our country report." — analytics team

## Budget

| Endpoint | Pages per request, `s` | Pages per request, `m` | SQL per request | Weight |
| --- | --- | --- | --- | --- |
| `search-by-email` | 20 | 20 | 1 | 30 |
| `search-by-phone` | 20 | 20 | 1 | 20 |
| `search-by-name` | 150 | 1000 | 1 | 20 |
| `search-by-name-in-country` | 60 | 400 | 1 | 10 |
| `customer-open-tickets` | 100 | 100 | 1 | 20 |

## How to work

Same loop as in R0: reproduce, find the statement in the [lab panel](http://localhost:8080/lab), read its plan,
fix, `lab check r01`. Your migrations for this release are `V01_1xx__*.sql` in
`app/src/main/resources/db/solution/`; code changes, if any, go into `dev.indexpractice.r01`.

The analytics index came with the release: you may drop or replace it in your migration, as long as the
country search keeps its budget.

Stuck? `lab hint r01`.
