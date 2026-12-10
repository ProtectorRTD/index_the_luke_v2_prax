package dev.indexpractice.lab;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Everything the database did for one HTTP request. */
public final class RequestTrace {
    private final long id;
    private final String method;
    private final String uri;
    private final Instant startedAt = Instant.now();
    private final List<QueryRecord> queries = Collections.synchronizedList(new ArrayList<>());
    private volatile long durationMs;
    private volatile int status;

    RequestTrace(long id, String method, String uri) {
        this.id = id;
        this.method = method;
        this.uri = uri;
    }

    void add(String sql, List<Object> params, long elapsedMs, boolean success) {
        synchronized (queries) {
            queries.add(new QueryRecord(queries.size(), sql, params, elapsedMs, success));
        }
    }

    void finish(long durationMs, int status) {
        this.durationMs = durationMs;
        this.status = status;
    }

    public long getId() { return id; }
    public String getMethod() { return method; }
    public String getUri() { return uri; }
    public Instant getStartedAt() { return startedAt; }
    public long getDurationMs() { return durationMs; }
    public int getStatus() { return status; }

    public List<QueryRecord> getQueries() {
        synchronized (queries) {
            return List.copyOf(queries);
        }
    }

    public int getQueryCount() { return queries.size(); }

    public long getDbTimeMs() {
        return getQueries().stream().mapToLong(QueryRecord::elapsedMs).sum();
    }
}
