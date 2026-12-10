-- 6% of tickets are in the queue: too many for an index on status to beat reading the table,
-- and the index is 30% of the table's size. It goes.
DROP INDEX tickets_status_idx;

-- Agent queue and load per agent: only queue tickets, by agent, in ORDER BY order.
-- The load page reads it alone: an Index Only Scan over ~150 pages.
CREATE INDEX tickets_queue_by_agent_idx ON tickets (assignee_id, created_at, id)
    WHERE status IN ('open', 'pending');

-- Unassigned queue: the index above has the unassigned tickets too, but the planner does not use
-- "assignee_id IS NULL" to skip the sort. This one is ordered by created_at, id and is a few pages.
CREATE INDEX tickets_queue_unassigned_idx ON tickets (created_at, id)
    WHERE assignee_id IS NULL AND status IN ('open', 'pending');
