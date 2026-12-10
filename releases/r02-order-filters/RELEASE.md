# R2 Order filters

**Book:** chapter 2, *The Where Clause*, second half: *Functions* (case-insensitive search, user-defined
functions), *Searching for Ranges* (greater, less and between; indexing `LIKE` filters) and *Obfuscated
Conditions* (numeric strings, dates).

The back office finally gets an orders screen. Support and finance both live in it from now on.

## What shipped

- **Orders screen** (`/orders`) with four ways in:
  - by **order number**, typed as it is printed on the invoice (`#830947` or just `830947`);
  - by **customer email**, case does not matter;
  - by **status and period**: how many orders are in that status between two dates (both inclusive), and
    the newest 50 of them;
  - an **email suggestion** list under the email field: the first ten emails that start with what has
    been typed so far.
- A migration from finance: the index `orders_created_at_status_idx` on `(created_at, status)` for their
  daily report.

## What people say

> "Opening an order by its number is not instant, and it's the number one thing we do." — support agent

> "Searching by email hangs for half a second. Customers write to us from `John.Smith@...` and we type it
> however we like." — support agent

> "Finance asked for an index on status and date, we have one. Still, the stuck-orders view is not
> exactly snappy." — operations

> "The email suggestions show up after I have already finished typing." — support agent

> "Our daily report must stay fast." — finance

## Budget

| Endpoint | Pages per request, `s` | Pages per request, `m` | SQL per request | Weight |
| --- | --- | --- | --- | --- |
| `order-by-number` | 10 | 10 | 1 | 30 |
| `orders-by-customer-email` | 200 | 200 | 1 | 20 |
| `orders-by-status-and-period` | 150 | 150 | 2 | 30 |
| `customer-email-suggest` | 400 | 400 | 1 | 20 |

## How to work

Same loop as before: reproduce, find the statement in the [lab panel](http://localhost:8080/lab), read its
plan, fix, `lab check r02`. Your migrations for this release are `V02_1xx__*.sql` in
`app/src/main/resources/db/solution/`; code changes go into `dev.indexpractice.r02`.

This release is the first where an index alone may not be enough: sometimes the query has to change.
The answers must stay exactly the same — `lab check` compares them.

The finance index came with the release. You may replace it, as long as nothing gets slower.

Stuck? `lab hint r02`.
