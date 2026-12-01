-- Tatkal train booking domain. (events/bookings from V1-V2 stay as the benchmark "engine lab".)

CREATE TABLE app_users (
    id            BIGSERIAL PRIMARY KEY,
    email         VARCHAR(120) NOT NULL UNIQUE,
    full_name     VARCHAR(80)  NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    role          VARCHAR(20)  NOT NULL,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE stations (
    code VARCHAR(8)  PRIMARY KEY,
    name VARCHAR(80) NOT NULL
);

CREATE TABLE trains (
    id           BIGSERIAL PRIMARY KEY,
    number       VARCHAR(5)  NOT NULL UNIQUE,
    name         VARCHAR(80) NOT NULL,
    from_station VARCHAR(8)  NOT NULL REFERENCES stations (code),
    to_station   VARCHAR(8)  NOT NULL REFERENCES stations (code),
    departs      TIME        NOT NULL,
    arrives      TIME        NOT NULL,
    day_offset   INT         NOT NULL DEFAULT 0   -- 1 = arrives the next day
);

-- one row per train per journey date
CREATE TABLE train_runs (
    id           BIGSERIAL PRIMARY KEY,
    train_id     BIGINT NOT NULL REFERENCES trains (id),
    journey_date DATE   NOT NULL,
    UNIQUE (train_id, journey_date)
);

-- the Tatkal quota of one class on one run: this is what people queue for
CREATE TABLE quotas (
    id              BIGSERIAL PRIMARY KEY,
    run_id          BIGINT      NOT NULL REFERENCES train_runs (id),
    travel_class    VARCHAR(10) NOT NULL,
    coach           VARCHAR(5)  NOT NULL,
    fare            INT         NOT NULL,
    total_seats     INT         NOT NULL,
    available_seats INT         NOT NULL,
    opens_at        TIMESTAMPTZ NOT NULL,
    version         BIGINT      NOT NULL DEFAULT 0,
    UNIQUE (run_id, travel_class),
    CHECK (available_seats >= 0 AND available_seats <= total_seats)
);

CREATE TABLE tickets (
    id           BIGSERIAL PRIMARY KEY,
    pnr          VARCHAR(10)  NOT NULL UNIQUE,
    quota_id     BIGINT       NOT NULL REFERENCES quotas (id),
    username     VARCHAR(120) NOT NULL,
    status       VARCHAR(12)  NOT NULL,
    total_fare   INT          NOT NULL,
    booked_at    TIMESTAMPTZ  NOT NULL,
    cancelled_at TIMESTAMPTZ
);

-- one confirmed Tatkal ticket per user per train/class/date (cancelled ones don't count)
CREATE UNIQUE INDEX uq_tickets_active_user ON tickets (quota_id, username) WHERE status = 'CONFIRMED';
CREATE INDEX idx_tickets_username ON tickets (username);

-- every physical berth/seat in the quota; ticket_id is NULL while free
CREATE TABLE seats (
    id         BIGSERIAL PRIMARY KEY,
    quota_id   BIGINT     NOT NULL REFERENCES quotas (id),
    coach      VARCHAR(5) NOT NULL,
    berth_no   INT        NOT NULL,
    berth_type VARCHAR(4) NOT NULL,
    ticket_id  BIGINT     REFERENCES tickets (id),
    UNIQUE (quota_id, coach, berth_no)
);
CREATE INDEX idx_seats_free ON seats (quota_id) WHERE ticket_id IS NULL;

-- passengers keep a copy of their berth so history survives cancellation
CREATE TABLE passengers (
    id         BIGSERIAL PRIMARY KEY,
    ticket_id  BIGINT      NOT NULL REFERENCES tickets (id),
    name       VARCHAR(60) NOT NULL,
    age        INT         NOT NULL CHECK (age BETWEEN 1 AND 125),
    gender     VARCHAR(1)  NOT NULL,
    coach      VARCHAR(5),
    berth_no   INT,
    berth_type VARCHAR(4)
);
CREATE INDEX idx_passengers_ticket ON passengers (ticket_id);
