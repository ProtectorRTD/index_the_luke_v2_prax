# R3 Support queue

**Book:** chapter 2, *The Where Clause*, the remaining parts: *Partial Indexes* and *NULL in the Oracle
Database* (read it for the contrast: PostgreSQL indexes `NULL`, Oracle does not).

Support moves from "look the customer up" to "work the queue". A ticket is in the queue while it is
`open` or `pending`; solved and closed tickets — more than nine out of ten — are history.

## What shipped

- **Unassigned queue** (`/queue`): how many open or pending tickets nobody has taken, and the 50 that waited
  longest. Team leads keep it open all day and refresh it constantly.
- **Agent queue** (`/queue/agents/{id}`): one agent's open and pending tickets, oldest first. Every agent's
  start page.
- **Load per agent** (`/queue/load`): how many queue tickets each agent has.
- A migration from the support team lead (ticket SUP-212): the index `tickets_status_idx` on `(status)`,
  "because the queue filters by status".

## What people say

> "We added an index on status like the ticket said. The queue is still slow. Did the index even
> work?" — support team lead

> "My start page takes a moment every time. I only have a couple of hundred tickets!" — support agent

> "Whatever you add, keep it small. The tickets table gets a lot of writes and the disk is not
> free." — DBA

## Budget

| Endpoint | Pages per request, `s` | Pages per request, `m` | SQL per request | Weight |
| --- | --- | --- | --- | --- |
| `unassigned-queue` | 100 | 100 | 2 | 40 |
| `agent-queue` | 100 | 100 | 1 | 40 |
| `agent-load` | 300 | 3000 | 1 | 20 |

## How to work

As before: reproduce, find the statements in the [lab panel](http://localhost:8080/lab), read the plans,
fix, `lab check r03`. Your migrations for this release are `V03_1xx__*.sql` in
`app/src/main/resources/db/solution/`; code changes, if any, go into `dev.indexpractice.r03`.

The DBA's wish is not checked by `lab check`, but compare the size of what you created with the size of the
table: the [indexes page](http://localhost:8080/lab/indexes) shows both.

Stuck? `lab hint r03`.
