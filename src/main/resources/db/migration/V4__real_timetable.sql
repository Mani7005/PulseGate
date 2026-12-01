-- Replace the sample timetable with real train data (timings, distance, running days),
-- and keep Tatkal fares per train and class so the admin can set the real prices.
-- Existing demo trains and bookings are cleared; the app reloads the timetable on startup.

DELETE FROM passengers;
DELETE FROM seats;
DELETE FROM tickets;
DELETE FROM quotas;
DELETE FROM train_runs;
DELETE FROM trains;
DELETE FROM stations;

ALTER TABLE trains ADD COLUMN distance_km  INT        NOT NULL DEFAULT 0;
ALTER TABLE trains ADD COLUMN running_days VARCHAR(7) NOT NULL DEFAULT '1111111'; -- Mon..Sun, 1 = runs

CREATE TABLE train_fares (
    id           BIGSERIAL PRIMARY KEY,
    train_id     BIGINT      NOT NULL REFERENCES trains (id),
    travel_class VARCHAR(10) NOT NULL,
    fare         INT         NOT NULL CHECK (fare > 0),
    UNIQUE (train_id, travel_class)
);
