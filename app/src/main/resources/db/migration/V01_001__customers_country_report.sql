-- Release 1. Added by the analytics team for the "customers by country" report,
-- which filters by country and lists customers by name.
CREATE INDEX customers_country_name_idx ON customers (country, last_name, first_name);
