-- Growth team: the user timeline reads a user's events by date.
CREATE INDEX events_user_created_at_idx ON events (user_id, created_at);
