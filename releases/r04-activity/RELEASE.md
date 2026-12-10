# R4 Activity

**Book:** chapter 3, *Performance and Scalability*: *Data Volume* (and the difference between an access
predicate and an index filter predicate), *System Load*, *Response Time and Throughput*.

The site has logged every page view, search, add to cart and purchase since January. Two million rows at
scale `s`, twenty million at `m`, and it only grows. Now the back office starts reading it.

## What shipped

- **User activity** (`/activity/users/{id}`): the user's last 20 purchases, and a timeline of everything they
  did between two dates.
- **Daily numbers** (`/activity/daily`): how many events and how many different users on one day.
- A migration from the growth team: the index `events_user_created_at_idx` on `(user_id, created_at)` for
  the timeline.

## What people say

> "The timeline is quick. Last purchases are on the same page and somehow they are not — for our best
> customers it's the worst." — account manager

> "Daily numbers uses an index, I checked the plan. In staging it was fine; staging has a tenth of the
> data." — growth team

> "Every new month of events makes the daily numbers a bit slower. Nothing else on the site behaves like
> that." — operations

## Budget

| Endpoint | Pages per request, `s` | Pages per request, `m` | SQL per request | Weight |
| --- | --- | --- | --- | --- |
| `user-purchases` | 60 | 60 | 1 | 40 |
| `user-timeline` | 40 | 40 | 1 | 20 |
| `daily-numbers` | 150 | 1 500 | 1 | 40 |

The `m` budget of `daily-numbers` is ten times the `s` one: a day at `m` has ten times as many events, and
there is no way around reading them. A good fix grows with the *result*, not with the *table*.

## How to work

As before: reproduce, find the statements in the [lab panel](http://localhost:8080/lab), read the plans,
fix, `lab check r04`. Your migrations for this release are `V04_1xx__*.sql` in
`app/src/main/resources/db/solution/`; code changes, if any, go into `dev.indexpractice.r04`.

If you have half an hour, run this release at scale `m` too (`lab seed m`, see the README): the numbers that
change tenfold and the numbers that do not are the point of the chapter.

Stuck? `lab hint r04`.
