# Authoring releases

How a release is built. Releases are published on `main`; their solutions live on `reference`.

## Parts of a release `rNN`

| Part | Where |
| --- | --- |
| Code | `app/src/main/java/dev/indexpractice/rNN/` — controllers, repositories, records. One package per release |
| Pages | `app/src/main/resources/templates/rNN/`, plus a link in `templates/fragments/layout.html` |
| Schema and data the release needs | `app/src/main/resources/db/migration/VNN_0xx__*.sql` |
| Notes, complaints, budget | `releases/rNN-name/RELEASE.md` |
| Requests | `releases/rNN-name/workload.yaml` |
| Budgets | `releases/rNN-name/budgets.yaml` |
| Hints | `releases/rNN-name/hints.md`, sections `## title`, from vague to specific |
| Expected answers | `releases/rNN-name/expected/{s,m}.json`, recorded by `lab snapshot` |
| Untouched marker | `releases/rNN-name/pristine.sha256`, written by `lab snapshot` |
| Solution and write-up | branch `reference`: `db/solution/VNN_1xx__*.sql`, code changes, `releases/rNN-name/why.md` |

Rules that keep student branches free of merge conflicts:

- a new release never edits files of an earlier release (its package, templates, migrations);
- shared files (`layout.html`, `README.md`) change only by appending lines;
- the shop's own migrations are `VNN_0xx`, students' are `VNN_1xx`.

Every endpoint the checker calls returns JSON (`/api/...`) and must be deterministic: every `ORDER BY` ends
with a unique key.

## Publishing a release

1. Write the code on `main`. The slow version is the published one.
2. Seed each scale and record the answers on the untouched code:
   ```bash
   lab seed --scale s && lab snapshot rNN
   lab seed --scale m && lab snapshot rNN
   ```
3. Measure the slow state and the reference solution with `lab measure rNN`. Budget: a few times above the
   reference, far below the slow state, on both scales.
4. On `reference`: merge `main`, add the solution and `why.md`, run `lab check --all --expect pass`.
5. On `main`: `lab check --all --expect not-started`.
6. CI does steps 4 and 5 on every push to those branches.

## Writing complaints

A complaint names a symptom the way a user would ("opening a customer takes long"), never a cause
("orders has no index on customer_id"). Hints go from where to look, to what to look at in the plan,
to the chapter of the book, to what to change — never the finished code.
