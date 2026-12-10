package dev.indexpractice.lab;

import javax.sql.DataSource;

/** The DataSource before tracing was added. Only the lab panel uses it. */
public final class RawDataSource {
    private static volatile DataSource raw;

    private RawDataSource() {
    }

    static void set(DataSource ds) {
        raw = ds;
    }

    public static DataSource get() {
        if (raw == null) {
            throw new IllegalStateException("DataSource is not initialised yet");
        }
        return raw;
    }
}
