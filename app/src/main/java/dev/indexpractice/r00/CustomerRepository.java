package dev.indexpractice.r00;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Release 0. Data for the customer page. */
@Repository
public class CustomerRepository {
    private final JdbcClient jdbc;

    public CustomerRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<Customer> findById(long id) {
        return jdbc.sql("""
                SELECT id, email, first_name, last_name, country, phone, created_at
                FROM customers
                WHERE id = :id
                """)
                .param("id", id)
                .query((rs, n) -> new Customer(
                        rs.getLong("id"),
                        rs.getString("email"),
                        rs.getString("first_name"),
                        rs.getString("last_name"),
                        rs.getString("country"),
                        rs.getString("phone"),
                        rs.getObject("created_at", OffsetDateTime.class)))
                .optional();
    }

    /** The 20 newest orders of a customer, newest first. */
    public List<OrderRow> recentOrders(long customerId) {
        return jdbc.sql("""
                SELECT id, status, created_at, total
                FROM orders
                WHERE customer_id = :customerId
                ORDER BY created_at DESC, id DESC
                LIMIT 20
                """)
                .param("customerId", customerId)
                .query((rs, n) -> new OrderRow(
                        rs.getLong("id"),
                        rs.getString("status"),
                        rs.getObject("created_at", OffsetDateTime.class),
                        rs.getBigDecimal("total")))
                .list();
    }

    /** How many orders the customer has received, and for how much. */
    public Spending deliveredSpending(long customerId) {
        return jdbc.sql("""
                SELECT count(*) AS orders, coalesce(sum(total), 0) AS spent
                FROM orders
                WHERE customer_id = :customerId AND status = 'delivered'
                """)
                .param("customerId", customerId)
                .query((rs, n) -> new Spending(rs.getLong("orders"), rs.getBigDecimal("spent")))
                .single();
    }

    public record Customer(long id, String email, String firstName, String lastName, String country,
                           String phone, OffsetDateTime createdAt) {
    }

    public record OrderRow(long id, String status, OffsetDateTime createdAt, BigDecimal total) {
    }

    public record Spending(long deliveredOrders, BigDecimal spent) {
    }
}
