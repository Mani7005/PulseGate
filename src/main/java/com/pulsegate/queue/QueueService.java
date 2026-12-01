package com.pulsegate.queue;

import com.pulsegate.rail.BerthPreference;
import com.pulsegate.rail.Quota;
import com.pulsegate.rail.QuotaRepository;
import com.pulsegate.rail.RailClock;
import com.pulsegate.ticket.Gender;
import com.pulsegate.ticket.TatkalBookingService;
import com.pulsegate.ticket.TatkalException;
import com.pulsegate.ticket.TatkalInventory;
import com.pulsegate.ticket.dto.PassengerInput;
import com.pulsegate.ticket.dto.TicketView;
import com.pulsegate.queue.dto.QueueStatus;
import com.pulsegate.queue.dto.QueueUpdate;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

/**
 * Distributed virtual queue backed by Redis, one queue per Tatkal quota (train + class + date).
 *
 *   queue:{id}:waiting         sorted set  member = username, score = queue number (FIFO)
 *   queue:{id}:seq             counter     next queue number
 *   queue:{id}:admitted-up-to  number      highest queue number let in so far
 *   queue:{id}:admitted-count  number      how many people have been let in
 *   queue:{id}:admit:{user}    string      admission token, expires after token-ttl-seconds
 *   queue:active               set         quota ids with people waiting
 *
 * All state lives in Redis, so several app instances can share one queue.
 */
@Service
public class QueueService {

    public static final String BOT_PREFIX = "bot-";
    private static final String ACTIVE = "queue:active";

    private static final DefaultRedisScript<Long> JOIN_SCRIPT = new DefaultRedisScript<>("""
            if redis.call('EXISTS', KEYS[3]) == 1 then return 0 end
            local existing = redis.call('ZSCORE', KEYS[1], ARGV[1])
            if existing then return tonumber(existing) end
            local ticket = redis.call('INCR', KEYS[2])
            redis.call('ZADD', KEYS[1], ticket, ARGV[1])
            return ticket
            """, Long.class);

    private static final DefaultRedisScript<List> ADMIT_SCRIPT = new DefaultRedisScript<>("""
            local entries = redis.call('ZPOPMIN', KEYS[1], #ARGV - 2)
            local users = {}
            for i = 1, #entries, 2 do
                local user = entries[i]
                local tokenIndex = (#users + 3)
                redis.call('SET', ARGV[2] .. user, ARGV[tokenIndex], 'PX', ARGV[1])
                users[#users + 1] = user
            end
            if #users > 0 then
                redis.call('SET', KEYS[2], entries[#entries])
                redis.call('INCRBY', KEYS[3], #users)
            end
            return users
            """, List.class);

    private static final String[] FIRST = {"Aarav", "Vivaan", "Aditya", "Ishaan", "Kabir", "Arjun", "Rohan", "Karan",
            "Priya", "Ananya", "Diya", "Ishita", "Meera", "Kavya", "Simran", "Neha", "Harpreet", "Gurpreet",
            "Manpreet", "Rahul", "Sneha", "Pooja", "Amit", "Sunita", "Rajesh", "Deepak", "Anjali", "Ravi"};
    private static final String[] LAST = {"Sharma", "Verma", "Singh", "Kaur", "Gupta", "Mehta", "Iyer", "Reddy",
            "Nair", "Joshi", "Bansal", "Malhotra", "Chopra", "Arora", "Gill", "Sandhu", "Das", "Patel"};

    private final StringRedisTemplate redis;
    private final QuotaRepository quotas;
    private final TatkalInventory inventory;
    private final TatkalBookingService booking;
    private final Duration tokenTtl;
    private final AtomicInteger admitRatePerSecond;

    public QueueService(StringRedisTemplate redis, QuotaRepository quotas, TatkalInventory inventory,
                        TatkalBookingService booking,
                        @Value("${pulsegate.queue.token-ttl-seconds:180}") long tokenTtlSeconds,
                        @Value("${pulsegate.queue.admit-per-second:20}") int admitRatePerSecond) {
        this.redis = redis;
        this.quotas = quotas;
        this.inventory = inventory;
        this.booking = booking;
        this.tokenTtl = Duration.ofSeconds(tokenTtlSeconds);
        this.admitRatePerSecond = new AtomicInteger(admitRatePerSecond);
    }

    // ------------------------------------------------------------------ joining and status

    public QueueStatus join(Long quotaId, String username) {
        prepare(quotaId);
        Long ticket = enqueue(quotaId, username);
        if (ticket != null && ticket > 0) {
            redis.opsForSet().add(ACTIVE, String.valueOf(quotaId));
        }
        return status(quotaId, username);
    }

    public QueueStatus status(Long quotaId, String username) {
        String key = admitKey(quotaId, username);
        String token = redis.opsForValue().get(key);
        if (token != null) {
            Long ttl = redis.getExpire(key, TimeUnit.SECONDS);
            return QueueStatus.admitted(quotaId, token, ttl == null ? 0 : Math.max(ttl, 0));
        }
        Long rank = redis.opsForZSet().rank(waitingKey(quotaId), username);
        if (rank != null) {
            Double score = redis.opsForZSet().score(waitingKey(quotaId), username);
            return QueueStatus.waiting(quotaId, score == null ? 0 : score.longValue(), rank + 1);
        }
        return QueueStatus.notInQueue(quotaId);
    }

    // ------------------------------------------------------------------ admission

    /** Let the next {@code count} people through. Returns how many were admitted. */
    public int admitNext(Long quotaId, int count) {
        if (count <= 0) {
            return 0;
        }
        List<String> arguments = new ArrayList<>(count + 2);
        arguments.add(String.valueOf(tokenTtl.toMillis()));
        arguments.add(admitKey(quotaId, ""));
        for (int i = 0; i < count; i++) {
            arguments.add(UUID.randomUUID().toString());
        }
        List<?> admitted = redis.execute(ADMIT_SCRIPT,
                List.of(waitingKey(quotaId), admittedUpToKey(quotaId), admittedCountKey(quotaId)),
                arguments.toArray());
        if (admitted == null) {
            return 0;
        }
        for (int i = 0; i < admitted.size(); i++) {
            String username = (String) admitted.get(i);
            if (username.startsWith(BOT_PREFIX) && !username.contains("@")) {
                autoBook(quotaId, username, arguments.get(i + 2));
            }
        }
        return admitted.size();
    }

    /** Book with the admission token handed out at the front of the queue. A token works once. */
    public TicketView bookWithToken(Long quotaId, String username, String token, List<PassengerInput> people) {
        String key = admitKey(quotaId, username);
        String expected = redis.opsForValue().get(key);
        if (expected == null || !expected.equals(token)) {
            throw TatkalException.turnExpired();
        }
        TicketView ticket = booking.book(quotaId, username, people);
        redis.delete(key);
        return ticket;
    }

    // ------------------------------------------------------------------ snapshots and admin

    public QueueUpdate snapshot(Long quotaId) {
        Long remaining = inventory.remaining(quotaId);
        boolean soldOut = remaining != null && remaining <= 0;
        return new QueueUpdate(quotaId, waitingCount(quotaId), readLong(admittedUpToKey(quotaId)),
                readLong(admittedCountKey(quotaId)), admitRatePerSecond.get(), remaining, soldOut,
                System.currentTimeMillis());
    }

    /**
     * Admin stress test: simulated passengers rush the queue. If Tatkal hasn't opened yet,
     * they wait and all rush in at the opening moment, just like the real 10:00 AM rush.
     */
    public String simulateRush(Long quotaId, int users) {
        Quota quota = quotas.findById(quotaId)
                .orElseThrow(() -> TatkalException.notFound("That train and class couldn't be found."));
        Instant opensAt = quota.getOpensAt();
        long waitMs = opensAt.toEpochMilli() - System.currentTimeMillis();
        if (waitMs <= 0) {
            addBots(quotaId, users);
            return users + " simulated passengers joined the queue.";
        }
        Thread.startVirtualThread(() -> {
            try {
                Thread.sleep(waitMs);
                addBots(quotaId, users);
            } catch (Exception ignored) {
                // admin can run it again
            }
        });
        return users + " simulated passengers will rush in when Tatkal opens at " + RailClock.time(opensAt) + ".";
    }

    /** Admin: clear a quota's queue (used when resetting a demo). */
    public void clear(Long quotaId) {
        Set<String> admitKeys = redis.keys("queue:{" + quotaId + "}:admit:*");
        if (admitKeys != null && !admitKeys.isEmpty()) {
            redis.delete(admitKeys);
        }
        redis.delete(List.of(waitingKey(quotaId), seqKey(quotaId), admittedUpToKey(quotaId), admittedCountKey(quotaId)));
        redis.opsForSet().remove(ACTIVE, String.valueOf(quotaId));
    }

    public Set<Long> activeQuotas() {
        Set<String> members = redis.opsForSet().members(ACTIVE);
        return members == null ? Set.of() : members.stream().map(Long::valueOf).collect(Collectors.toSet());
    }

    public void deactivate(Long quotaId) {
        redis.opsForSet().remove(ACTIVE, String.valueOf(quotaId));
        if (waitingCount(quotaId) > 0) {
            redis.opsForSet().add(ACTIVE, String.valueOf(quotaId)); // someone joined meanwhile
        }
    }

    public long waitingCount(Long quotaId) {
        Long size = redis.opsForZSet().zCard(waitingKey(quotaId));
        return size == null ? 0 : size;
    }

    public long admittedCount(Long quotaId) {
        return readLong(admittedCountKey(quotaId));
    }

    public int getAdmitRatePerSecond() {
        return admitRatePerSecond.get();
    }

    public void setAdmitRatePerSecond(int perSecond) {
        admitRatePerSecond.set(Math.max(1, Math.min(perSecond, 10_000)));
    }

    // ------------------------------------------------------------------ helpers

    private void prepare(Long quotaId) {
        Quota quota = quotas.findById(quotaId)
                .orElseThrow(() -> TatkalException.notFound("That train and class couldn't be found."));
        Instant now = Instant.now();
        if (quota.hasDeparted(now)) {
            throw TatkalException.departed();
        }
        if (!quota.isOpen(now)) {
            throw TatkalException.notOpen(RailClock.time(quota.getOpensAt()) + " on " + RailClock.shortDay(quota.getOpensAt()));
        }
        inventory.loadIfAbsent(quotaId, quota.getAvailableSeats());
    }

    private void addBots(Long quotaId, int users) {
        prepare(quotaId);
        String run = UUID.randomUUID().toString().substring(0, 6);
        for (int i = 0; i < users; i++) {
            enqueue(quotaId, BOT_PREFIX + run + "-" + i);
        }
        redis.opsForSet().add(ACTIVE, String.valueOf(quotaId));
    }

    private Long enqueue(Long quotaId, String username) {
        return redis.execute(JOIN_SCRIPT,
                List.of(waitingKey(quotaId), seqKey(quotaId), admitKey(quotaId, username)), username);
    }

    private void autoBook(Long quotaId, String username, String token) {
        Thread.startVirtualThread(() -> {
            try {
                Thread.sleep(ThreadLocalRandom.current().nextLong(300, 2500)); // time to "fill the form"
                bookWithToken(quotaId, username, token, randomPassengers());
            } catch (Exception ignored) {
                redis.delete(admitKey(quotaId, username)); // sold out etc.: free the slot
            }
        });
    }

    private static List<PassengerInput> randomPassengers() {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        int count = 1 + r.nextInt(4);
        String surname = LAST[r.nextInt(LAST.length)];
        List<PassengerInput> list = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            Gender g = r.nextBoolean() ? Gender.M : Gender.F;
            list.add(new PassengerInput(FIRST[r.nextInt(FIRST.length)] + " " + surname,
                    5 + r.nextInt(70), g, BerthPreference.NONE));
        }
        return list;
    }

    private long readLong(String key) {
        String v = redis.opsForValue().get(key);
        return v == null ? 0 : Long.parseLong(v);
    }

    private static String waitingKey(Long id)       { return "queue:{" + id + "}:waiting"; }
    private static String seqKey(Long id)           { return "queue:{" + id + "}:seq"; }
    private static String admittedUpToKey(Long id)  { return "queue:{" + id + "}:admitted-up-to"; }
    private static String admittedCountKey(Long id) { return "queue:{" + id + "}:admitted-count"; }
    private static String admitKey(Long id, String user) { return "queue:{" + id + "}:admit:" + user; }
}
