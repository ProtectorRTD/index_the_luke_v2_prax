package dev.indexpractice.lab;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * Read-only views of the database for the lab panel: query plans, pg_stat_statements, indexes.
 * Runs on the untraced DataSource so the panel never shows up in its own traces.
 */
@Service
public class LabService {

    private JdbcTemplate jdbc() {
        return new JdbcTemplate(RawDataSource.get());
    }

    /**
     * Runs EXPLAIN (ANALYZE, BUFFERS) for a recorded statement with the same parameters.
     * The statement really executes, so it runs inside a transaction that is always rolled back.
     */
    public String explain(QueryRecord query) {
        try (Connection c = RawDataSource.get().getConnection()) {
            boolean auto = c.getAutoCommit();
            c.setAutoCommit(false);
            try (PreparedStatement ps = c.prepareStatement("EXPLAIN (ANALYZE, BUFFERS) " + query.sql())) {
                List<Object> params = query.params();
                for (int i = 0; i < params.size(); i++) {
                    ps.setObject(i + 1, params.get(i));
                }
                StringBuilder plan = new StringBuilder();
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        plan.append(rs.getString(1)).append('\n');
                    }
                }
                return plan.toString();
            } finally {
                c.rollback();
                c.setAutoCommit(auto);
            }
        } catch (SQLException e) {
            return "EXPLAIN failed: " + e.getMessage();
        }
    }

    /** The most expensive statements since the last reset, by pages touched. */
    public List<Map<String, Object>> topStatements() {
        return jdbc().queryForList("""
                SELECT s.calls,
                       s.shared_blks_hit + s.shared_blks_read                         AS pages,
                       round((s.shared_blks_hit + s.shared_blks_read)::numeric / s.calls, 1) AS pages_per_call,
                       round(s.total_exec_time::numeric, 1)                           AS total_ms,
                       round(s.mean_exec_time::numeric, 2)                            AS mean_ms,
                       s.rows,
                       s.query
                FROM pg_stat_statements s
                JOIN pg_roles r ON r.oid = s.userid
                WHERE r.rolname = current_user
                  AND s.dbid = (SELECT oid FROM pg_database WHERE datname = current_database())
                  AND s.query NOT ILIKE '%pg_stat_statements%'
                  AND s.query NOT ILIKE '%flyway_schema_history%'
                  AND s.query !~* '^\\s*(begin|commit|rollback|set |show |select 1$)'
                ORDER BY pages DESC
                LIMIT 30
                """);
    }

    public void resetStatements() {
        jdbc().execute("SELECT pg_stat_statements_reset()");
    }

    /** Every index in the shop with its size and how often it was used. */
    public List<Map<String, Object>> indexes() {
        return jdbc().queryForList("""
                SELECT i.relname                                   AS index_name,
                       t.relname                                   AS table_name,
                       pg_size_pretty(pg_relation_size(i.oid))     AS size,
                       pg_relation_size(i.oid) / 8192              AS pages,
                       coalesce(s.idx_scan, 0)                     AS scans,
                       pg_get_indexdef(i.oid)                      AS definition,
                       EXISTS (SELECT 1 FROM lab_meta.manifest m
                               WHERE m.kind = 'i' AND m.name = i.relname) AS original
                FROM pg_index x
                JOIN pg_class i ON i.oid = x.indexrelid
                JOIN pg_class t ON t.oid = x.indrelid
                JOIN pg_namespace n ON n.oid = t.relnamespace
                LEFT JOIN pg_stat_user_indexes s ON s.indexrelid = i.oid
                WHERE n.nspname = 'public'
                ORDER BY t.relname, i.relname
                """);
    }

    /** Pages and rows of the shop tables. */
    public List<Map<String, Object>> tables() {
        return jdbc().queryForList("""
                SELECT c.relname AS table_name,
                       c.reltuples::bigint AS rows,
                       pg_relation_size(c.oid) / 8192 AS pages,
                       pg_size_pretty(pg_total_relation_size(c.oid)) AS total_size
                FROM pg_class c
                JOIN pg_namespace n ON n.oid = c.relnamespace
                WHERE n.nspname = 'public' AND c.relkind = 'r' AND c.relname <> 'flyway_schema_history'
                ORDER BY pg_relation_size(c.oid) DESC
                """);
    }

    public String scale() {
        try {
            List<String> v = jdbc().queryForList(
                    "SELECT value FROM lab_meta.settings WHERE key = 'scale'", String.class);
            return v.isEmpty() ? null : v.get(0);
        } catch (Exception e) {
            return null;
        }
    }

    /** Helper for templates: list of a statement's parameters, quoted the way psql would print them. */
    public static List<String> printable(List<Object> params) {
        List<String> out = new ArrayList<>();
        for (Object p : params) {
            out.add(p == null ? "NULL" : p instanceof Number || p instanceof Boolean ? p.toString() : "'" + p + "'");
        }
        return out;
    }
}
