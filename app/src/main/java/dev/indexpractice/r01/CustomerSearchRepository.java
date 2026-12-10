package dev.indexpractice.r01;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Release 1. Customer search for the support team. */
@Repository
public class CustomerSearchRepository {
    private static final int LIMIT = 50;

    private final JdbcClient jdbc;

    public CustomerSearchRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Finds customers by any combination of the filled-in fields. Every field is an exact match.
     * Names are stored in lower case; the controller lower-cases what the user typed.
     */
    public List<CustomerHit> search(SearchForm form) {
        List<String> where = new ArrayList<>();
        Map<String, Object> params = new LinkedHashMap<>();
        if (form.email() != null) {
            where.add("email = :email");
            params.put("email", form.email());
        }
        if (form.phone() != null) {
            where.add("phone = :phone");
            params.put("phone", form.phone());
        }
        if (form.lastName() != null) {
            where.add("last_name = :lastName");
            params.put("lastName", form.lastName());
        }
        if (form.firstName() != null) {
            where.add("first_name = :firstName");
            params.put("firstName", form.firstName());
        }
        if (form.country() != null) {
            where.add("country = :country");
            params.put("country", form.country());
        }
        String sql = """
                SELECT id, email, first_name, last_name, country, phone, created_at
                FROM customers
                WHERE %s
                ORDER BY last_name, first_name, id
                LIMIT %d
                """.formatted(String.join(" AND ", where), LIMIT);
        return jdbc.sql(sql)
                .params(params)
                .query((rs, n) -> new CustomerHit(
                        rs.getLong("id"),
                        rs.getString("email"),
                        rs.getString("first_name"),
                        rs.getString("last_name"),
                        rs.getString("country"),
                        rs.getString("phone"),
                        rs.getObject("created_at", OffsetDateTime.class)))
                .list();
    }

    public record CustomerHit(long id, String email, String firstName, String lastName, String country,
                              String phone, OffsetDateTime createdAt) {
    }
}
