package dev.indexpractice.lab;

import java.util.List;

/** One SQL statement executed while serving a request. */
public record QueryRecord(int index, String sql, List<Object> params, long elapsedMs, boolean success) {
}
