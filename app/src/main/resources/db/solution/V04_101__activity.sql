-- Last purchases: user and type are equalities, created_at is the order. All three are access predicates.
CREATE INDEX events_user_type_created_at_idx ON events (user_id, type, created_at);

-- Daily numbers: the range is on created_at, so the index starts with it; user_id makes it covering.
CREATE INDEX events_created_at_user_idx ON events (created_at, user_id);
