-- Support team lead, ticket SUP-212: "the queue filters by status, add an index on status".
CREATE INDEX tickets_status_idx ON tickets (status);
