-- One index on the expression the queries use: lower(email).
-- text_pattern_ops lets LIKE 'prefix%' use it too; the default operator class cannot under the C.UTF-8
-- collation. It still serves lower(email) = ... for the email lookup.
CREATE INDEX customers_lower_email_idx ON customers (lower(email) text_pattern_ops);

-- An expression index brings statistics of its own, but only after ANALYZE.
-- Without them the planner guesses how many customers match lower(email) = ..., and guesses badly.
ANALYZE customers;

-- Equality first, range second: one status, then its orders by date.
-- The finance report keeps its (created_at, status) index.
CREATE INDEX orders_status_created_at_idx ON orders (status, created_at);
