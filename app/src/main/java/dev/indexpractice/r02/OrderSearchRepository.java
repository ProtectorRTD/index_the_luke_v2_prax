package dev.indexpractice.r02;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Release 2. Order lookups for the back office. */
@Repository
public class OrderSearchRepository {
    private static final RowMapper<OrderHit> ORDER = (rs, n) -> new OrderHit(
            rs.getLong("id"),
            rs.getLong("customer_id"),
            rs.getString("status"),
            rs.getObject("created_at", OffsetDateTime.class),
            rs.getBigDecimal("total"));

    private final JdbcClient jdbc;

    public OrderSearchRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Orders in one status created in [from, to), newest first. */
    public List<OrderHit> byStatusAndPeriod(String status, OffsetDateTime from, OffsetDateTime to) {
        return jdbc.sql("""
                SELECT id, customer_id, status, created_at, total
                FROM orders
                WHERE status = :status
                  AND created_at >= :from AND created_at < :to
                ORDER BY created_at DESC, id DESC
                LIMIT 50
                """)
                .param("status", status)
                .param("from", from)
                .param("to", to)
                .query(ORDER)
                .list();
    }

    /** How many orders in one status were created in [from, to). */
    public long count(String status, OffsetDateTime from, OffsetDateTime to) {
        return jdbc.sql("""
                SELECT count(*)
                FROM orders
                WHERE status = :status
                  AND created_at >= :from AND created_at < :to
                """)
                .param("status", status)
                .param("from", from)
                .param("to", to)
                .query(Long.class)
                .single();
    }

    /**
     * The order with this number. People type it as they see it on the invoice, e.g. "#830947".
     * Compare the column itself with a number, so the primary key can be used; text that is not an order
     * number in its canonical form (digits, no leading zero) matches nothing, as before.
     */
    public List<OrderHit> byNumber(String number) {
        if (!number.matches("[1-9][0-9]{0,17}")) {
            return List.of();
        }
        return jdbc.sql("""
                SELECT id, customer_id, status, created_at, total
                FROM orders
                WHERE id = :id
                """)
                .param("id", Long.parseLong(number))
                .query(ORDER)
                .list();
    }

    /** The newest orders of the customer with this email, whatever the letter case. */
    public List<OrderHit> byCustomerEmail(String email) {
        return jdbc.sql("""
                SELECT id, customer_id, status, created_at, total
                FROM orders
                WHERE customer_id IN (SELECT id FROM customers WHERE lower(email) = lower(:email))
                ORDER BY created_at DESC, id DESC
                LIMIT 50
                """)
                .param("email", email)
                .query(ORDER)
                .list();
    }

    /** Email autocomplete: the first 10 emails starting with what was typed, case-insensitive. */
    public List<String> suggestEmails(String prefix) {
        return jdbc.sql("""
                SELECT email
                FROM customers
                WHERE lower(email) LIKE lower(:prefix) || '%'
                ORDER BY email
                LIMIT 10
                """)
                .param("prefix", prefix)
                .query(String.class)
                .list();
    }

    public record OrderHit(long id, long customerId, String status, OffsetDateTime createdAt, BigDecimal total) {
    }
}
