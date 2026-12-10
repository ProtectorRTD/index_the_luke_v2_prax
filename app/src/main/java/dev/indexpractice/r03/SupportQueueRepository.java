package dev.indexpractice.r03;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Release 3. The support queue: tickets that still need someone — open or pending.
 * Solved and closed tickets are history and never show up here.
 */
@Repository
public class SupportQueueRepository {
    private final JdbcClient jdbc;

    public SupportQueueRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** How many tickets in the queue nobody has taken yet. */
    public long unassignedCount() {
        return jdbc.sql("""
                SELECT count(*)
                FROM tickets
                WHERE assignee_id IS NULL
                  AND status IN ('open', 'pending')
                """)
                .query(Long.class)
                .single();
    }

    /** The 50 tickets that have waited longest without an assignee. */
    public List<QueueTicket> unassigned() {
        return jdbc.sql("""
                SELECT id, customer_id, assignee_id, status, priority, subject, created_at
                FROM tickets
                WHERE assignee_id IS NULL
                  AND status IN ('open', 'pending')
                ORDER BY created_at, id
                LIMIT 50
                """)
                .query(SupportQueueRepository::ticket)
                .list();
    }

    /** One agent's queue, oldest first. */
    public List<QueueTicket> agentQueue(int agentId) {
        return jdbc.sql("""
                SELECT id, customer_id, assignee_id, status, priority, subject, created_at
                FROM tickets
                WHERE assignee_id = :agentId
                  AND status IN ('open', 'pending')
                ORDER BY created_at, id
                LIMIT 50
                """)
                .param("agentId", agentId)
                .query(SupportQueueRepository::ticket)
                .list();
    }

    /** How many tickets each agent has in the queue. Agents with an empty queue are not listed. */
    public List<AgentLoad> load() {
        return jdbc.sql("""
                SELECT assignee_id, count(*) AS tickets
                FROM tickets
                WHERE assignee_id IS NOT NULL
                  AND status IN ('open', 'pending')
                GROUP BY assignee_id
                ORDER BY assignee_id
                """)
                .query((rs, n) -> new AgentLoad(rs.getInt("assignee_id"), rs.getLong("tickets")))
                .list();
    }

    private static QueueTicket ticket(ResultSet rs, int n) throws SQLException {
        return new QueueTicket(
                rs.getLong("id"),
                rs.getLong("customer_id"),
                rs.getObject("assignee_id", Integer.class),
                rs.getString("status"),
                rs.getString("priority"),
                rs.getString("subject"),
                rs.getObject("created_at", OffsetDateTime.class));
    }

    public record QueueTicket(long id, long customerId, Integer assigneeId, String status, String priority,
                              String subject, OffsetDateTime createdAt) {
    }

    public record AgentLoad(int agentId, long tickets) {
    }
}
