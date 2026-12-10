package dev.indexpractice.r04;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Release 4. The activity log: what users do on the site. One row per page view, search, add to cart
 * or purchase; it only ever grows.
 */
@Repository
public class ActivityRepository {
    private final JdbcClient jdbc;

    public ActivityRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** The user's last 20 purchases. */
    public List<Event> lastPurchases(long userId) {
        return jdbc.sql("""
                SELECT id, type, created_at, payload ->> 'page' AS page
                FROM events
                WHERE user_id = :userId
                  AND type = 'purchase'
                ORDER BY created_at DESC, id DESC
                LIMIT 20
                """)
                .param("userId", userId)
                .query(ActivityRepository::event)
                .list();
    }

    /** Everything the user did in [from, to), oldest first, at most 100 events. */
    public List<Event> timeline(long userId, OffsetDateTime from, OffsetDateTime to) {
        return jdbc.sql("""
                SELECT id, type, created_at, payload ->> 'page' AS page
                FROM events
                WHERE user_id = :userId
                  AND created_at >= :from AND created_at < :to
                ORDER BY created_at, id
                LIMIT 100
                """)
                .param("userId", userId)
                .param("from", from)
                .param("to", to)
                .query(ActivityRepository::event)
                .list();
    }

    /** How many events and how many different users in [from, to). */
    public Daily daily(OffsetDateTime from, OffsetDateTime to) {
        return jdbc.sql("""
                SELECT count(*) AS events, count(DISTINCT user_id) AS users
                FROM events
                WHERE created_at >= :from AND created_at < :to
                """)
                .param("from", from)
                .param("to", to)
                .query((rs, n) -> new Daily(rs.getLong("events"), rs.getLong("users")))
                .single();
    }

    private static Event event(ResultSet rs, int n) throws SQLException {
        return new Event(rs.getLong("id"), rs.getString("type"), rs.getObject("created_at", OffsetDateTime.class),
                rs.getString("page"));
    }

    public record Event(long id, String type, OffsetDateTime createdAt, String page) {
    }

    public record Daily(long events, long users) {
    }
}
