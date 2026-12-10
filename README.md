# Index Practice

A slow online shop to fix, one release per chapter of
[*Use The Index, Luke*](https://use-the-index-luke.com/) by Markus Winand.

Luke Shop is a small back office: customers, orders, a support desk. It works, but some pages are slow.
Every release adds screens and brings complaints from the people who use them. You find out why a page is
slow and fix it — with an index, a better query, or better code — without changing what the page returns.
Nobody tells you which statement is the problem: the complaint, the lab panel and the plans are all you get.

- Java 21, Spring Boot 3, Spring JDBC (no ORM: every statement is written by hand), Thymeleaf + htmx.
- PostgreSQL 16 with fixed settings and the `C.UTF-8` collation, so every machine gets the same plans and the
  same sort order.
- Deterministic data: 100k customers, 1M orders, 3M order lines, 500k support tickets at scale `s`; ten times
  more at scale `m`.

## Contents

1. [What you need](#1-what-you-need)
2. [First start](#2-first-start)
3. [How a release works](#3-how-a-release-works)
4. [Commands](#4-commands)
5. [What you may change](#5-what-you-may-change)
6. [How the check works](#6-how-the-check-works)
7. [Branches](#7-branches)
8. [Connecting a database client](#8-connecting-a-database-client)
9. [Troubleshooting](#9-troubleshooting)
10. [Releases](#10-releases)
11. [For authors](#11-for-authors)

## 1. What you need

- **Docker Desktop** (Windows: with the WSL 2 backend), about 6 GB of free disk for scale `s`, 25 GB for `m`.
- **Git**.
- An IDE for Java if you want to run the shop outside Docker (optional).

Nothing else: the shop, PostgreSQL and the lab tools all run in containers.

## 2. First start

```bash
git clone https://github.com/ProtectorRTD/index_the_luke_v2_prax.git
cd index_the_luke_v2_prax
git checkout solution/<your-name>     # see "Branches"

./lab seed --scale s                  # Windows: .\lab.cmd seed --scale s
```

`seed` starts PostgreSQL, generates the data (about a minute) and starts the shop. The first run also
downloads the Docker images and builds the shop, which takes a few minutes.

Then open:

- the shop: http://localhost:8080
- the lab panel: http://localhost:8080/lab

On Windows every command below is `.\lab.cmd <command>` instead of `./lab <command>`.

## 3. How a release works

Releases live in `releases/`. Each one ships new screens and comes with:

| File | What it is |
| --- | --- |
| `RELEASE.md` | what shipped, what users complain about, the budget. Start here |
| `workload.yaml` | the requests the checker sends, and how often users make them |
| `budgets.yaml` | the limits a release must meet to pass |
| `hints.md` | hints, one at a time through `lab hint` |

The loop:

1. Read the chapter of the book, then `RELEASE.md`.
2. `./lab up`, reproduce the complaint in the shop.
3. Find the expensive statement in the [lab panel](http://localhost:8080/lab): the requests, the statements
   each one ran, the plan of any statement, the most expensive statements overall, all tables and indexes.
4. Fix it (see [What you may change](#5-what-you-may-change)).
5. `./lab check r00` (the release you work on). Repeat until it passes, then try to lower the score.
6. Commit to your branch and push. CI runs the same check.

The shop at `http://localhost:8080` runs the code of your branch as it was at the last `lab up` or
`lab check`. After changing code or migrations, run one of them again.

## 4. Commands

| Command | What it does |
| --- | --- |
| `lab seed --scale s` | generate the data (`s` or `m`) and (re)start the shop |
| `lab up` | rebuild the shop from your code, re-apply all migrations to a clean database, start it |
| `lab check r01` | rebuild, then check one release; `lab check --all` checks all of them |
| `lab hint r01` | the next hint for a release; `--again` repeats the last one |
| `lab status` | scale, whether the shop runs, which releases you changed |
| `lab psql` | psql inside the lab container |
| `lab reset` | drop every index and table that migrations created |
| `lab logs` | follow the shop's log |
| `lab down` | stop everything (the data stays) |

## 5. What you may change

| You may | You may not |
| --- | --- |
| add migrations in `app/src/main/resources/db/solution/`: indexes, statistics, schema changes | change what an endpoint returns: rows, order, fields |
| change the SQL in the repositories of a release (`dev.indexpractice.rNN`) | cache answers in the shop or anywhere else |
| change how a release's services load data: one statement instead of one per row, batching | change the data generator, workloads, budgets or the lab tools |
| | change PostgreSQL settings, unless a release says you may |

Your migrations are named `V<release>_1xx__what_it_does.sql`, for example `V01_101__customers_email.sql` for
release 1. The shop's own migrations use `V<release>_0xx`, so the two never collide and run in release order.

`lab up` and `lab check` start from a clean database every time, so you can edit or delete your migrations
freely.

## 6. How the check works

For every release, `lab check`:

1. **Compares answers.** Calls every endpoint in `workload.yaml` with its parameters and compares each
   answer with the answer the shop gave before any fix (`expected/<scale>.json`). A faster wrong answer fails.
2. **Measures.** Calls every endpoint again and reads `pg_stat_statements`: how many pages
   (`shared_blks_hit + shared_blks_read`) and how many SQL statements one request costs on average. Only the
   shop's own statements count: it connects as role `shop`, you connect as `lab`.
3. **Compares with the budget.** Over budget on pages or on statements: FAIL.
4. **Scores.** The score is the sum over endpoints of pages per request times the endpoint's weight. Lower is
   better. Time per request is shown for interest only: it depends on your machine, pages do not.

| Status | Meaning |
| --- | --- |
| PASS | every answer is right and every budget is met |
| FAIL | a wrong answer or a budget exceeded; the report says which endpoint and by how much |
| not started | nothing in the release changed yet |
| ERROR | the shop did not start or crashed; see `lab logs` |

Budgets are generous: a few times above a good solution, far below the slow start. Passing means you found
the real problem. How good your fix is shows in the score — compare with your friend.

## 7. Branches

| Branch | What it is |
| --- | --- |
| `main` | the shop with all released releases, slow. Only new releases land here |
| `solution/yehor`, `solution/dima` | your work. Bring a new release in with `git merge main` |
| `reference` | the reference solutions and write-ups. Do not open it before you finish a release |

Merges from `main` do not conflict: a new release only adds its own package, templates and migrations, and
never touches the code of earlier releases.

## 8. Connecting a database client

DataGrip, DBeaver or psql on your machine: host `localhost`, port `5432`, database `lab`, user `lab`,
password `lab`. Port taken by another PostgreSQL? Set `LAB_PG_PORT=5433` before `lab up`.

Connect as `lab`, not as `shop`: statements from `lab` do not count in the measurements.

## 9. Troubleshooting

| Problem | Fix |
| --- | --- |
| `The database is empty` | run `lab seed --scale s` |
| `The shop did not start` | `lab logs` shows why; a broken migration or a compile error is the usual cause |
| Port 8080 or 5432 is taken | set `LAB_APP_PORT` or `LAB_PG_PORT`, then `lab up` |
| `failed to connect to the docker API` | start Docker Desktop and wait until it says it is running |
| Wrong answers right after a re-seed | the checker compares with answers for the same scale; reseed with the scale you check |
| Plans differ from what you expect | do not change PostgreSQL settings in a session you measure with; `RESET ALL` |

## 10. Releases

| Release | Book chapter | Status |
| --- | --- | --- |
| [R0 Launch](releases/r00-launch/RELEASE.md) | 1. Anatomy of an Index | ready |
| [R1 Customer search](releases/r01-customer-search/RELEASE.md) | 2. The Where Clause: equals, concatenated keys | ready |
| [R2 Order filters](releases/r02-order-filters/RELEASE.md) | 2. The Where Clause: functions, ranges, LIKE, obfuscated conditions | ready |
| [R3 Support queue](releases/r03-support-queue/RELEASE.md) | 2. The Where Clause: partial indexes, NULL | ready |
| [R4 Activity](releases/r04-activity/RELEASE.md) | 3. Performance and Scalability: data volume, filter predicates | ready |

## 11. For authors

See [AUTHORING.md](AUTHORING.md): how a release is built, recorded and verified.
