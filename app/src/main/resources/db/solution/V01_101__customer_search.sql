-- Exact lookups by email and by phone.
CREATE INDEX customers_email_idx ON customers (email);
CREATE INDEX customers_phone_idx ON customers (phone);

-- Names first: the search with and without a country both start at the name.
-- It replaces the analytics index, whose leading column (country) the name search does not have.
DROP INDEX customers_country_name_idx;
CREATE INDEX customers_name_country_idx ON customers (last_name, first_name, country);

-- The tickets tab: both filters, then the sort column, so the newest 20 come straight from the index.
CREATE INDEX tickets_customer_status_created_idx ON tickets (customer_id, status, created_at);
