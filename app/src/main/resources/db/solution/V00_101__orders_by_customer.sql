-- The customer page looks up orders by customer: give it an index that starts with customer_id.
CREATE INDEX orders_customer_id_created_at_idx ON orders (customer_id, created_at);
