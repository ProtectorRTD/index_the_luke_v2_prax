package dev.indexpractice.r01;

import java.time.OffsetDateTime;
import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Release 1. A customer's support tickets in one status, newest first. */
@Repository
public class CustomerTicketsRepository {
    private final JdbcClient jdbc;

    public CustomerTicketsRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public List<TicketRow> tickets(long customerId, String status) {
        return jdbc.sql("""
                SELECT id, subject, status, priority, channel, created_at
                FROM tickets
                WHERE customer_id = :customerId AND status = :status
                ORDER BY created_at DESC, id DESC
                LIMIT 20
                """)
                .param("customerId", customerId)
                .param("status", status)
                .query((rs, n) -> new TicketRow(
                        rs.getLong("id"),
                        rs.getString("subject"),
                        rs.getString("status"),
                        rs.getString("priority"),
                        rs.getString("channel"),
                        rs.getObject("created_at", OffsetDateTime.class)))
                .list();
    }

    public record TicketRow(long id, String subject, String status, String priority, String channel,
                            OffsetDateTime createdAt) {
    }
}
