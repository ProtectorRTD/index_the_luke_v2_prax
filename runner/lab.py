#!/usr/bin/env python3
"""Index Practice lab tools.

Runs inside the `lab` container (see ./lab and lab.cmd). Talks to PostgreSQL through psql
and to the shop over HTTP; needs nothing beyond python3 and PyYAML.

Commands for you:   seed, reset, check, hint, status, psql
Commands for authors: snapshot, measure, wait
"""

import argparse
import csv
import hashlib
import io
import json
import os
import re
import subprocess
import sys
import time
import traceback
import urllib.error
import urllib.parse
import urllib.request
import xml.etree.ElementTree as ET
from pathlib import Path

import yaml

ROOT = Path(os.environ.get("LAB_ROOT") or Path(__file__).resolve().parent.parent)
RELEASES = ROOT / "releases"
APP_SRC = ROOT / "app" / "src" / "main"
STATE_FILE = ROOT / ".lab" / "state.json"
APP_URL = os.environ.get("APP_URL", "http://app:8080").rstrip("/")
APP_DB_ROLE = os.environ.get("APP_DB_ROLE", "shop")

SCALES = {
    "s": dict(n_customers=100_000, n_products=10_000, n_orders=1_000_000, n_events=2_000_000, n_tickets=500_000),
    "m": dict(n_customers=1_000_000, n_products=50_000, n_orders=10_000_000, n_events=20_000_000,
              n_tickets=5_000_000),
}

USE_COLOR = sys.stdout.isatty() and os.environ.get("NO_COLOR") is None


def color(text, code):
    return f"\033[{code}m{text}\033[0m" if USE_COLOR else text


def green(t):
    return color(t, "32")


def red(t):
    return color(t, "31")


def yellow(t):
    return color(t, "33")


def dim(t):
    return color(t, "2")


def bold(t):
    return color(t, "1")


class LabError(Exception):
    """Something outside your solution failed: the database, the shop did not start, the lab itself."""


# ---------------------------------------------------------------------------
# psql
# ---------------------------------------------------------------------------

def psql(script, *, csv_out=False, variables=None, file=None, timeout=None):
    args = ["psql", "-X", "-q", "-v", "ON_ERROR_STOP=1", "-P", "pager=off"]
    args += ["--csv", "-t"] if csv_out else ["-A", "-t"]
    for k, v in (variables or {}).items():
        args += ["-v", f"{k}={v}"]
    if file:
        args += ["-f", str(file)]
    try:
        p = subprocess.run(args, input=None if file else script, text=True, capture_output=True, timeout=timeout)
    except subprocess.TimeoutExpired:
        raise LabError("psql timed out")
    if p.returncode != 0:
        raise LabError(p.stderr.strip() or f"psql exited with code {p.returncode}")
    return p.stdout


def scalar(sql):
    return psql(sql).strip()


def rows(sql):
    return list(csv.reader(io.StringIO(psql(sql, csv_out=True))))


def current_scale():
    try:
        return scalar("SELECT value FROM lab_meta.settings WHERE key = 'scale'")
    except LabError:
        return ""


def require_seed():
    scale = current_scale()
    if not scale:
        raise LabError("The database is empty. Run first: lab seed --scale s")
    return scale


def write_manifest():
    psql("""
        CREATE TABLE IF NOT EXISTS lab_meta.manifest (kind text, name text);
        TRUNCATE lab_meta.manifest;
        INSERT INTO lab_meta.manifest
        SELECT c.relkind::text, c.relname
        FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace
        WHERE n.nspname = 'public' AND c.relkind IN ('r','i','S','v','m','p');
        CREATE TABLE IF NOT EXISTS lab_meta.table_stats AS
            SELECT relname, 0::bigint AS changes FROM pg_stat_user_tables WHERE false;
        TRUNCATE lab_meta.table_stats;
        SELECT pg_stat_force_next_flush();
        INSERT INTO lab_meta.table_stats
        SELECT relname, n_tup_upd + n_tup_del + n_tup_ins
        FROM pg_stat_user_tables WHERE schemaname = 'public';
        GRANT SELECT ON ALL TABLES IN SCHEMA lab_meta TO shop;
    """)


# Drops everything that the seed did not create: indexes and tables from migrations (the shop's and
# yours) and the Flyway history. The shop re-applies all migrations when it starts again.
RESET_SQL = """
DO $$
DECLARE r record;
BEGIN
    FOR r IN
        SELECT c.relname, c.relkind FROM pg_class c
        JOIN pg_namespace n ON n.oid = c.relnamespace
        WHERE n.nspname = 'public' AND c.relkind IN ('v','m')
          AND NOT EXISTS (SELECT 1 FROM lab_meta.manifest m WHERE m.name = c.relname)
          AND NOT EXISTS (SELECT 1 FROM pg_depend d WHERE d.objid = c.oid AND d.deptype = 'e')
    LOOP
        EXECUTE format('DROP %s IF EXISTS public.%I CASCADE',
                       CASE r.relkind WHEN 'v' THEN 'VIEW' ELSE 'MATERIALIZED VIEW' END, r.relname);
    END LOOP;
    FOR r IN
        SELECT c.relname FROM pg_class c
        JOIN pg_namespace n ON n.oid = c.relnamespace
        WHERE n.nspname = 'public' AND c.relkind IN ('r','p')
          AND NOT EXISTS (SELECT 1 FROM lab_meta.manifest m WHERE m.name = c.relname)
          AND NOT EXISTS (SELECT 1 FROM pg_depend d WHERE d.objid = c.oid AND d.deptype = 'e')
    LOOP
        EXECUTE format('DROP TABLE IF EXISTS public.%I CASCADE', r.relname);
    END LOOP;
    FOR r IN
        SELECT c.relname FROM pg_class c
        JOIN pg_namespace n ON n.oid = c.relnamespace
        WHERE n.nspname = 'public' AND c.relkind = 'i'
          AND NOT EXISTS (SELECT 1 FROM lab_meta.manifest m WHERE m.name = c.relname)
    LOOP
        EXECUTE format('DROP INDEX IF EXISTS public.%I CASCADE', r.relname);
    END LOOP;
    FOR r IN
        SELECT s.stxname FROM pg_statistic_ext s
        JOIN pg_namespace n ON n.oid = s.stxnamespace WHERE n.nspname = 'public'
    LOOP
        EXECUTE format('DROP STATISTICS IF EXISTS public.%I', r.stxname);
    END LOOP;
    FOR r IN
        SELECT p.oid::regprocedure AS sig FROM pg_proc p
        JOIN pg_namespace n ON n.oid = p.pronamespace
        WHERE n.nspname = 'public'
          AND NOT EXISTS (SELECT 1 FROM pg_depend d WHERE d.objid = p.oid AND d.deptype = 'e')
    LOOP
        EXECUTE format('DROP FUNCTION IF EXISTS %s CASCADE', r.sig);
    END LOOP;
END $$;
"""


def modified_base_tables():
    psql("SELECT pg_stat_force_next_flush();")
    return psql("""
        SELECT s.relname FROM pg_stat_user_tables s
        JOIN lab_meta.table_stats t USING (relname)
        WHERE s.schemaname = 'public' AND s.n_tup_upd + s.n_tup_del + s.n_tup_ins > t.changes
    """).split()


def reset_db(quiet=False):
    require_seed()
    psql(RESET_SQL)
    changed = modified_base_tables()
    if changed and not quiet:
        print(yellow("Warning: rows in " + ", ".join(changed) + " changed after seeding. "
                     "Plans and budgets may differ. Re-seed: lab seed --scale " + current_scale()))


# ---------------------------------------------------------------------------
# The shop over HTTP
# ---------------------------------------------------------------------------

def http_get(path, timeout=120):
    req = urllib.request.Request(APP_URL + path, headers={"Accept": "application/json"})
    try:
        with urllib.request.urlopen(req, timeout=timeout) as r:
            return r.status, r.read().decode("utf-8")
    except urllib.error.HTTPError as e:
        return e.code, e.read().decode("utf-8", "replace")
    except (urllib.error.URLError, TimeoutError, ConnectionError) as e:
        raise LabError(f"The shop does not answer at {APP_URL}{path}: {e}")


def wait_for_app(timeout_s=240):
    deadline = time.time() + timeout_s
    last = None
    while time.time() < deadline:
        try:
            status, body = http_get("/health", timeout=5)
            if status == 200:
                return json.loads(body)
            last = f"HTTP {status}"
        except LabError as e:
            last = str(e)
        time.sleep(2)
    raise LabError(f"The shop did not start in {timeout_s} s ({last}). "
                   "See its log: docker compose logs app")


# ---------------------------------------------------------------------------
# Releases
# ---------------------------------------------------------------------------

def all_releases():
    out = []
    for d in sorted(RELEASES.glob("r[0-9][0-9]-*")):
        if (d / "workload.yaml").exists():
            out.append(d)
    return out


def find_release(rid):
    rid = rid.lower()
    for d in all_releases():
        if d.name == rid or d.name.split("-")[0] == rid or d.name.split("-")[0] == "r" + rid.zfill(2):
            return d
    raise LabError(f"No release {rid}. Releases: " + ", ".join(d.name.split('-')[0] for d in all_releases()))


def release_id(rdir):
    return rdir.name.split("-")[0]


def release_number(rdir):
    return int(release_id(rdir)[1:])


def load_yaml(path):
    with open(path, encoding="utf-8") as f:
        return yaml.safe_load(f) or {}


def release_title(rdir):
    first = (rdir / "RELEASE.md").read_text(encoding="utf-8").splitlines()[0]
    return first.lstrip("# ").strip()


def owned_files(rdir):
    """Files you may change for this release. Used to tell 'not started' from 'failed'."""
    rid = release_id(rdir)
    files = []
    for base in (APP_SRC / "java" / "dev" / "indexpractice" / rid, APP_SRC / "resources" / "templates" / rid):
        if base.exists():
            files += [p for p in base.rglob("*") if p.is_file()]
    return sorted(files)


def solution_migrations(rdir):
    n = release_number(rdir)
    sol = APP_SRC / "resources" / "db" / "solution"
    return sorted(p for p in sol.glob(f"V{n:02d}_*.sql")) if sol.exists() else []


def content_hash(files):
    h = hashlib.sha256()
    for p in files:
        h.update(str(p.relative_to(ROOT)).replace("\\", "/").encode())
        h.update(p.read_bytes().replace(b"\r\n", b"\n"))
    return h.hexdigest()


def is_untouched(rdir):
    pristine = rdir / "pristine.sha256"
    if not pristine.exists() or solution_migrations(rdir):
        return False
    return pristine.read_text().strip() == content_hash(owned_files(rdir))


def param_rows(endpoint):
    out = rows(endpoint["params"])
    if not out:
        raise LabError(f"{endpoint['name']}: the params query returned no rows")
    return out


def endpoint_urls(endpoint):
    urls = []
    for row in param_rows(endpoint):
        path = endpoint["path"]
        for i, v in enumerate(row):
            path = path.replace("{" + str(i) + "}", urllib.parse.quote(v, safe=""))
        urls.append(path)
    return urls


def fetch_json(url):
    status, body = http_get(url)
    try:
        data = json.loads(body)
    except json.JSONDecodeError:
        data = body
    return {"status": status, "body": data}


def stats_reset():
    psql("SELECT pg_stat_statements_reset();")


def stats_read():
    """Pages and statements the shop's own role ran since the last reset."""
    out = rows(f"""
        SELECT coalesce(sum(s.calls), 0),
               coalesce(sum(s.shared_blks_hit + s.shared_blks_read), 0),
               coalesce(sum(s.shared_blks_dirtied + s.shared_blks_written), 0)
        FROM pg_stat_statements s
        JOIN pg_roles r ON r.oid = s.userid
        WHERE r.rolname = '{APP_DB_ROLE}'
          AND s.dbid = (SELECT oid FROM pg_database WHERE datname = current_database())
          AND s.query NOT ILIKE '%pg_stat_statements%'
          AND s.query NOT ILIKE '%flyway_schema_history%'
    """)[0]
    return int(out[0]), int(out[1]), int(out[2])


def measure_endpoint(endpoint, urls):
    """Average pages and statements per request. Every request runs once to warm up first."""
    repeat = int(endpoint.get("repeat", 1))
    for u in urls:
        http_get(u)
    stats_reset()
    t0 = time.time()
    for _ in range(repeat):
        for u in urls:
            status, _ = http_get(u)
            if status >= 500:
                raise LabError(f"{u} failed with HTTP {status} during measurement")
    elapsed = time.time() - t0
    n = len(urls) * repeat
    calls, pages, writes = stats_read()
    return {
        "requests": n,
        "pages": pages / n,
        "statements": calls / n,
        "ms": 1000 * elapsed / n,
    }


def budget_for(budgets, name, scale):
    b = (budgets.get("endpoints") or {}).get(name) or {}
    pages = b.get("pages")
    if isinstance(pages, dict):
        pages = pages.get(scale)
    return pages, b.get("statements")


# ---------------------------------------------------------------------------
# check
# ---------------------------------------------------------------------------

class EndpointResult:
    def __init__(self, name):
        self.name = name
        self.ok = True
        self.messages = []
        self.metrics = {}
        self.wrong_answers = 0
        self.answers = 0

    def fail(self, msg):
        self.ok = False
        self.messages.append(msg)


class ReleaseResult:
    def __init__(self, rdir):
        self.rdir = rdir
        self.rid = release_id(rdir)
        self.title = release_title(rdir)
        self.status = "PASS"
        self.endpoints = []
        self.error = None
        self.score = None
        self.elapsed = 0.0


def check_release(rdir, scale, verbose=False):
    res = ReleaseResult(rdir)
    t0 = time.time()
    try:
        if is_untouched(rdir):
            res.status = "NOT STARTED"
            return res
        workload = load_yaml(rdir / "workload.yaml")
        budgets = load_yaml(rdir / "budgets.yaml")
        expected_file = rdir / "expected" / f"{scale}.json"
        if not expected_file.exists():
            raise LabError(f"No expected answers for scale {scale} ({expected_file.relative_to(ROOT)})")
        expected = json.loads(expected_file.read_text(encoding="utf-8"))
        score = 0.0
        for ep in workload["endpoints"]:
            er = EndpointResult(ep["name"])
            res.endpoints.append(er)
            urls = endpoint_urls(ep)
            exp = expected.get(ep["name"], {})
            for u in urls:
                got = fetch_json(u)
                er.answers += 1
                if u not in exp:
                    raise LabError(f"No expected answer for {u}; the snapshot is out of date")
                if got != exp[u]:
                    er.wrong_answers += 1
                    if er.wrong_answers <= 3:
                        er.fail(f"wrong answer for {u}" + (f": HTTP {got['status']}" if got["status"] != 200 else ""))
            if er.wrong_answers > 3:
                er.messages.append(f"... {er.wrong_answers} of {er.answers} answers differ")
            m = measure_endpoint(ep, urls)
            er.metrics = m
            pages_budget, stmt_budget = budget_for(budgets, ep["name"], scale)
            if pages_budget is not None and m["pages"] > pages_budget:
                er.fail(f"reads {m['pages']:.0f} pages per request, budget {pages_budget}")
            if stmt_budget is not None and m["statements"] > stmt_budget:
                er.fail(f"runs {m['statements']:.1f} SQL statements per request, budget {stmt_budget}")
            score += m["pages"] * float(ep.get("weight", 1))
        res.score = round(score)
        if any(not e.ok for e in res.endpoints):
            res.status = "FAIL"
    except LabError as e:
        res.status = "ERROR"
        res.error = str(e)
    except Exception:
        res.status = "ERROR"
        res.error = traceback.format_exc()
    finally:
        res.elapsed = time.time() - t0
    return res


def print_release(res):
    badge = {"PASS": green("[PASS]"), "FAIL": red("[FAIL]"), "ERROR": red("[ERROR]"),
             "NOT STARTED": dim("[not started]")}[res.status]
    print(f"{badge} {bold(res.rid)} {res.title}")
    if res.error:
        print("  " + red(res.error.strip().splitlines()[-1] if "\n" in res.error else res.error))
    for e in res.endpoints:
        m = e.metrics
        line = f"  {'ok  ' if e.ok else red('FAIL')} {e.name:<28}"
        if m:
            line += f" {m['pages']:>9.0f} pages/req  {m['statements']:>5.1f} SQL/req  {m['ms']:>7.1f} ms/req"
        print(line)
        for msg in e.messages:
            print("       " + (red(msg) if not e.ok else dim(msg)))
    if res.score is not None and res.status in ("PASS", "FAIL"):
        print(f"  score: {res.score:,} pages per workload (lower is better)".replace(",", " "))


def write_junit(path, results, scale):
    root = ET.Element("testsuites", name="index-practice")
    for r in results:
        suite = ET.SubElement(root, "testsuite", name=f"{r.rid} {r.title}",
                              tests=str(max(1, len(r.endpoints))), time=f"{r.elapsed:.2f}")
        props = ET.SubElement(suite, "properties")
        ET.SubElement(props, "property", name="scale", value=scale)
        ET.SubElement(props, "property", name="status", value=r.status)
        if r.score is not None:
            ET.SubElement(props, "property", name="score", value=str(r.score))
        if r.status == "NOT STARTED":
            case = ET.SubElement(suite, "testcase", classname=r.rid, name=f"{r.rid} {r.title}")
            ET.SubElement(case, "skipped", message="not started")
            continue
        if r.status == "ERROR" and not r.endpoints:
            case = ET.SubElement(suite, "testcase", classname=r.rid, name=f"{r.rid} {r.title}")
            ET.SubElement(case, "error", message=(r.error or "error").strip().splitlines()[-1]).text = r.error
            continue
        for e in r.endpoints:
            case = ET.SubElement(suite, "testcase", classname=r.rid, name=e.name)
            cprops = ET.SubElement(case, "properties")
            for k, v in e.metrics.items():
                ET.SubElement(cprops, "property", name=k, value=f"{v:.1f}" if isinstance(v, float) else str(v))
            if not e.ok:
                ET.SubElement(case, "failure", message=e.messages[0]).text = "\n".join(e.messages)
        if r.status == "ERROR":
            case = ET.SubElement(suite, "testcase", classname=r.rid, name="release")
            ET.SubElement(case, "error", message=(r.error or "error").strip().splitlines()[-1]).text = r.error
    Path(path).parent.mkdir(parents=True, exist_ok=True)
    ET.ElementTree(root).write(path, encoding="UTF-8", xml_declaration=True)


def cmd_check(args):
    scale = require_seed()
    wait_for_app()
    if args.all or not args.release:
        targets = all_releases()
    else:
        targets = [find_release(r) for r in args.release]
    results = []
    for rdir in targets:
        res = check_release(rdir, scale)
        print_release(res)
        results.append(res)
    if args.junit:
        write_junit(args.junit, results, scale)
        print(dim(f"JUnit report: {args.junit}"))
    if args.expect:
        want = {"pass": "PASS", "not-started": "NOT STARTED"}[args.expect]
        bad = [r.rid for r in results if r.status != want]
        if bad:
            print(red(f"Expected every release to be {want}: " + ", ".join(bad)))
            return 1
        return 0
    return 1 if any(r.status in ("FAIL", "ERROR") for r in results) else 0


# ---------------------------------------------------------------------------
# Author tools
# ---------------------------------------------------------------------------

def cmd_snapshot(args):
    """Records the shop's current answers as the expected answers. Run it on main, before any fix."""
    scale = require_seed()
    wait_for_app()
    for rid in args.release:
        rdir = find_release(rid)
        workload = load_yaml(rdir / "workload.yaml")
        out = {}
        for ep in workload["endpoints"]:
            answers = {}
            for u in endpoint_urls(ep):
                got = fetch_json(u)
                if got["status"] != 200:
                    raise LabError(f"{u} answered HTTP {got['status']}; refusing to snapshot an error")
                answers[u] = got
            out[ep["name"]] = answers
        dest = rdir / "expected" / f"{scale}.json"
        dest.parent.mkdir(exist_ok=True)
        dest.write_text(json.dumps(out, indent=1, sort_keys=True, ensure_ascii=False) + "\n", encoding="utf-8")
        (rdir / "pristine.sha256").write_text(content_hash(owned_files(rdir)) + "\n")
        print(green(f"{release_id(rdir)}: {sum(len(v) for v in out.values())} answers -> {dest.relative_to(ROOT)}"))


def cmd_measure(args):
    """Prints pages and statements per request for every endpoint, without judging."""
    require_seed()
    wait_for_app()
    for rid in args.release:
        rdir = find_release(rid)
        for ep in load_yaml(rdir / "workload.yaml")["endpoints"]:
            m = measure_endpoint(ep, endpoint_urls(ep))
            print(f"{release_id(rdir)} {ep['name']:<28} {m['pages']:>10.1f} pages/req "
                  f"{m['statements']:>6.1f} SQL/req {m['ms']:>8.1f} ms/req  ({m['requests']} requests)")


def cmd_wait(args):
    info = wait_for_app()
    print(green(f"The shop is up at {APP_URL} (scale: {info.get('scale') or 'not seeded'})"))


# ---------------------------------------------------------------------------
# seed, reset, hint, status, psql
# ---------------------------------------------------------------------------

def cmd_seed(args):
    sizes = SCALES[args.scale]
    print(f"Generating data, scale {args.scale}: "
          + ", ".join(f"{k[2:]}={v:,}".replace(",", " ") for k, v in sizes.items()))
    t0 = time.time()
    psql(None, file=ROOT / "db" / "seed.sql", variables=sizes, timeout=3 * 3600)
    psql(f"""
        CREATE TABLE lab_meta.settings (key text PRIMARY KEY, value text);
        INSERT INTO lab_meta.settings VALUES ('scale', '{args.scale}'), ('seeded_at', now()::text);
    """)
    write_manifest()
    print(psql("""
        SELECT relname || ': ' || to_char(n_live_tup, 'FM999G999G999') || ' rows, '
               || pg_size_pretty(pg_total_relation_size(relid))
        FROM pg_stat_user_tables WHERE schemaname = 'public' ORDER BY relname
    """).rstrip())
    print(green(f"Done in {time.time() - t0:.0f} s."))


def cmd_reset(args):
    reset_db()
    print(green("Database is back to the seeded state. The shop re-applies migrations on its next start."))


def load_state():
    try:
        return json.loads(STATE_FILE.read_text())
    except Exception:
        return {}


def save_state(state):
    STATE_FILE.parent.mkdir(exist_ok=True)
    STATE_FILE.write_text(json.dumps(state, indent=1))


def cmd_hint(args):
    rdir = find_release(args.release)
    text = (rdir / "hints.md").read_text(encoding="utf-8")
    parts = re.split(r"^## ", text, flags=re.M)[1:]
    if not parts:
        print("No hints for this release.")
        return 0
    state = load_state()
    key = f"hint:{release_id(rdir)}"
    shown = state.get(key, 0)
    if args.again:
        shown = max(shown - 1, 0)
    if shown >= len(parts):
        print(dim(f"All {len(parts)} hints are already shown. lab hint {release_id(rdir)} --again repeats the last one."))
        shown = len(parts) - 1
    part = parts[shown]
    title, _, body = part.partition("\n")
    print(bold(f"Hint {shown + 1} of {len(parts)}: {title.strip()}"))
    print(body.strip())
    state[key] = shown + 1
    save_state(state)
    return 0


def cmd_status(args):
    scale = current_scale()
    print(f"Scale: {scale or 'not seeded (lab seed --scale s)'}")
    try:
        info = json.loads(http_get("/health", timeout=3)[1])
        print(f"Shop: up at {APP_URL}")
    except Exception:
        info = None
        print("Shop: not running (lab up)")
    for rdir in all_releases():
        mark = "untouched" if is_untouched(rdir) else "changed"
        hints = load_state().get(f"hint:{release_id(rdir)}", 0)
        print(f"  {release_id(rdir)}  {release_title(rdir):<40} {mark}" + (f", hints used: {hints}" if hints else ""))
    return 0


def cmd_psql(args):
    os.execvp("psql", ["psql"])


def main(argv=None):
    p = argparse.ArgumentParser(prog="lab", description="Index Practice lab tools")
    sub = p.add_subparsers(dest="cmd", required=True)

    s = sub.add_parser("seed", help="generate the data")
    s.add_argument("--scale", choices=SCALES, default="s")
    s.set_defaults(fn=cmd_seed)

    s = sub.add_parser("reset", help="drop everything migrations created")
    s.set_defaults(fn=cmd_reset)

    s = sub.add_parser("check", help="check releases")
    s.add_argument("release", nargs="*")
    s.add_argument("--all", action="store_true")
    s.add_argument("--junit")
    s.add_argument("--expect", choices=["pass", "not-started"])
    s.set_defaults(fn=cmd_check)

    s = sub.add_parser("hint", help="next hint for a release")
    s.add_argument("release")
    s.add_argument("--again", action="store_true")
    s.set_defaults(fn=cmd_hint)

    s = sub.add_parser("status")
    s.set_defaults(fn=cmd_status)

    s = sub.add_parser("psql")
    s.set_defaults(fn=cmd_psql)

    s = sub.add_parser("snapshot", help="(authors) record expected answers")
    s.add_argument("release", nargs="+")
    s.set_defaults(fn=cmd_snapshot)

    s = sub.add_parser("measure", help="(authors) pages per request, no verdict")
    s.add_argument("release", nargs="+")
    s.set_defaults(fn=cmd_measure)

    s = sub.add_parser("wait", help="wait until the shop answers")
    s.set_defaults(fn=cmd_wait)

    args = p.parse_args(argv)
    try:
        return args.fn(args) or 0
    except LabError as e:
        print(red(str(e)))
        return 2


if __name__ == "__main__":
    sys.exit(main())
