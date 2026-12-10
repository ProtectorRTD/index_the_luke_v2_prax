-- Release 2. Added for the finance team's daily report: all orders of a day, grouped by status.
CREATE INDEX orders_created_at_status_idx ON orders (created_at, status);
