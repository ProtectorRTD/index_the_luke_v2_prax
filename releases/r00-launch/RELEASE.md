# R0 Launch

**Book:** chapter 1, *Anatomy of an Index*. Read it before you start.

Luke Shop goes live. This release is the warm-up: one screen, one complaint, and the tools you will use in
every release after it.

## What shipped

- **Customer page** (`/customers/{id}`): profile, how much the customer has spent, their 20 newest orders.
  Support opens it dozens of times an hour, whenever someone calls.

## What people say

> "Opening a customer takes noticeably long, and for our big wholesale customers it is worse.
> When the phone queue is long, it adds up." — support team lead

## Budget

| Endpoint | Pages per request, scale `s` | Pages per request, scale `m` | SQL statements per request |
| --- | --- | --- | --- |
| `customer-page` | 300 | 400 | 3 |

The checker calls `/api/customers/{id}` for 25 customers, small and big, and compares every answer with the
answer the shop gave before your changes. Then it measures how many pages (`shared_blks_hit + shared_blks_read`
in `pg_stat_statements`) one request touches on average.

## How to work

1. `lab up`, open http://localhost:8080 and open a customer page. Try customer 17: it is one of the big ones.
2. Open the [lab panel](http://localhost:8080/lab): find the request, look at its statements and at the plan
   of the expensive one.
3. Fix it. Indexes go into a migration in `app/src/main/resources/db/solution/`, named
   `V00_101__what_it_does.sql` for this release (`V<release>_1xx`). Code changes, if you need any, go into
   the package `dev.indexpractice.r00`.
4. `lab check r00`. It rebuilds the shop from your code, applies your migrations to a clean database and
   measures.

Stuck? `lab hint r00` gives one hint at a time.
