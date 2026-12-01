CREATE TABLE events (
    id              BIGSERIAL PRIMARY KEY,
    name            VARCHAR(200) NOT NULL,
    total_seats     INT          NOT NULL CHECK (total_seats > 0),
    available_seats INT          NOT NULL,
    start_time      TIMESTAMPTZ  NOT NULL,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- NOTE: deliberately NO unique constraint on (event_id, user_id) yet.
-- Phase 2 adds it to block duplicate bookings.
CREATE TABLE bookings (
    id         BIGSERIAL PRIMARY KEY,
    event_id   BIGINT       NOT NULL REFERENCES events (id),
    user_id    VARCHAR(100) NOT NULL,
    status     VARCHAR(20)  NOT NULL,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_bookings_event ON bookings (event_id);
