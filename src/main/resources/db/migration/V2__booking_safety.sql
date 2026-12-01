-- Optimistic locking: Hibernate bumps this on every entity update and
-- rejects the write if someone else changed the row first.
ALTER TABLE events ADD COLUMN version BIGINT NOT NULL DEFAULT 0;

-- Database-level guarantee: inventory can never go negative or above capacity.
ALTER TABLE events
    ADD CONSTRAINT chk_events_available_seats
    CHECK (available_seats >= 0 AND available_seats <= total_seats);

-- One booking per user per event, enforced by the database itself.
ALTER TABLE bookings
    ADD CONSTRAINT uq_bookings_event_user UNIQUE (event_id, user_id);
