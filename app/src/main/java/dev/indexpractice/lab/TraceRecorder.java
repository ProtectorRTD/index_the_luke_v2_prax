package dev.indexpractice.lab;

import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.atomic.AtomicLong;

import org.springframework.stereotype.Component;

/** Keeps the last requests and the SQL each of them ran. Lives only in memory. */
@Component
public class TraceRecorder {
    private static final int KEEP = 200;
    private static final ThreadLocal<RequestTrace> CURRENT = new ThreadLocal<>();

    private final Deque<RequestTrace> traces = new ConcurrentLinkedDeque<>();
    private final AtomicLong ids = new AtomicLong();

    RequestTrace start(String method, String uri) {
        RequestTrace trace = new RequestTrace(ids.incrementAndGet(), method, uri);
        CURRENT.set(trace);
        return trace;
    }

    void finish(RequestTrace trace, long durationMs, int status) {
        CURRENT.remove();
        trace.finish(durationMs, status);
        traces.addFirst(trace);
        while (traces.size() > KEEP) {
            traces.pollLast();
        }
    }

    /** Called by the DataSource proxy for every statement; ignored outside a traced request. */
    void record(String sql, List<Object> params, long elapsedMs, boolean success) {
        RequestTrace trace = CURRENT.get();
        if (trace != null) {
            trace.add(sql, params, elapsedMs, success);
        }
    }

    public List<RequestTrace> recent() {
        return new ArrayList<>(traces);
    }

    public Optional<RequestTrace> find(long id) {
        return traces.stream().filter(t -> t.getId() == id).findFirst();
    }

    public void clear() {
        traces.clear();
    }
}
