# PulseGate: Tatkal train booking that survives the 10 AM rush

When Tatkal booking opens (10:00 for AC classes, 11:00 for Sleeper, one day before the journey),
huge numbers of people try to book the same few berths in the same second. Typical problems:
servers overload, pages time out, and naive systems can sell one berth to two people.

PulseGate is a Java 21 / Spring Boot system that handles that rush:

- **Fair virtual queue (Redis):** at opening time every user gets a numbered place in line;
  a scheduler lets people through at a controlled rate, so the booking system is never flooded.
- **Live updates (WebSocket/STOMP):** your position, wait estimate and berths left update every second.
  One broadcast per queue serves every user; each browser computes its own position.
- **Short-lived admission tokens:** you can only book when it's your turn, within 3 minutes.
- **Concurrency-safe booking in three layers:**
  1. Redis Lua script: atomic "enough berths? already booked? reserve n" before touching the database.
  2. PostgreSQL atomic conditional update: takes n berths only if n are free.
  3. Berth allocation with `SELECT ... FOR UPDATE SKIP LOCKED`: each passenger gets a distinct berth,
     and parallel bookings skip each other's locked rows instead of waiting.
  Database constraints (CHECK on counts, partial UNIQUE index on active bookings) are the final safety net.
- **Real product features:** accounts (Spring Security), train search, Tatkal opening times with countdown,
  up to 4 passengers with berth preferences (seniors get lower berths first), PNR, printable e-ticket,
  booking history, cancellation that returns berths, admin control room.

## Tech
Java 21 (records, virtual threads), Spring Boot 3.3, Spring Security, Spring Data JPA / Hibernate,
PostgreSQL 16, Flyway, Redis 7 (Lua scripts, sorted sets), WebSocket/STOMP, Thymeleaf, Docker Compose.

## Run locally
Prerequisites: Java 21, Maven, Docker Desktop.

```bash
docker compose up -d            # Postgres on 5433, Redis on 6380
mvn clean spring-boot:run       # app on http://localhost:8080
```
On first start the app loads the timetable and creates train runs for tomorrow and the day after,
only on the days each train runs. The timetable is a published snapshot for trains 12029, 12013,
12045, 12425, 12951 and 12903. The November 2026 snapshot uses Bandra Terminus for train 12903.
Review this temporary terminal arrangement before using the snapshot for journeys after February 17, 2027.
The app generates demo tickets and uses simulated stock and coach assignments. Fares are demo values
that the admin can change in **Admin → Tatkal fares**.

Create a passenger account on **Create account**. Five digits are enough for a demo password.
Run the app locally when using the bundled demo accounts.

Demo accounts:
| Role | Email | Password |
|---|---|---|
| Passenger | demo@pulsegate.in | Demo@123 |
| Admin | admin@pulsegate.in | Admin@123 |

## Demo: the 10 AM rush
1. Log in as admin in one browser, open **Admin**.
2. Pick a train and class, click **Open in 1 min**, then **Booking page**.
3. In a private window, log in as the demo passenger and open that booking page.
   Add passengers while the countdown runs.
4. In the admin page click **Rush 300**: 300 simulated passengers flood in at the opening second.
5. Watch your place move up, confirm when it's your turn, and get a PNR and e-ticket.
6. **Reset** clears a train/class so you can run the demo again.

## Pages
| URL | Page |
|---|---|
| / | Search trains, Tatkal timings |
| /trains?from=&to=&date= | Results with fares, berths left, opening times |
| /book/{quotaId} | Countdown, queue, passengers, confirm |
| /bookings | My bookings |
| /tickets/{pnr} | E-ticket, print, cancel |
| /admin | Admin control room (admin only) |

## Engine lab (benchmarks)
The original concurrency experiments are kept as a separate API (`/api/events`), used by
`loadtest/LoadTest.java` to compare four booking strategies under 1,000 concurrent requests:

```bash
java loadtest/LoadTest.java <eventId> 1000 NAIVE|PESSIMISTIC|OPTIMISTIC|REDIS
```

| Mode | Booked (100 seats) | Oversold | Time (ms) |
|---|---|---|---|
| NAIVE | 1000 | 900 | 8515 |
| PESSIMISTIC | | | |
| OPTIMISTIC | | | |
| REDIS | | | |
