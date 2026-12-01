package com.pulsegate.booking;

import java.util.List;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

/**
 * Seat inventory held in Redis. Each Lua script runs atomically inside Redis
 * (Redis is single-threaded), so "check seats, check user, decrement, record user"
 * can never interleave with another request.
 *
 * Keys use a {hash tag} so both keys of an event land on the same Redis Cluster slot.
 */
@Component
public class RedisInventory {

    public enum ReserveResult { RESERVED, SOLD_OUT, DUPLICATE, NOT_LOADED }

    private static final DefaultRedisScript<Long> RESERVE_SCRIPT = new DefaultRedisScript<>("""
            local seats = redis.call('GET', KEYS[1])
            if not seats then return -1 end
            if redis.call('SISMEMBER', KEYS[2], ARGV[1]) == 1 then return -2 end
            if tonumber(seats) <= 0 then return 0 end
            redis.call('DECR', KEYS[1])
            redis.call('SADD', KEYS[2], ARGV[1])
            return 1
            """, Long.class);

    private static final DefaultRedisScript<Long> RELEASE_SCRIPT = new DefaultRedisScript<>("""
            if redis.call('SREM', KEYS[2], ARGV[1]) == 1 then
                redis.call('INCR', KEYS[1])
            end
            return 1
            """, Long.class);

    private final StringRedisTemplate redis;

    public RedisInventory(StringRedisTemplate redis) {
        this.redis = redis;
    }

    /** Atomically reserve one seat for this user. */
    public ReserveResult reserve(Long eventId, String userId) {
        Long result = redis.execute(RESERVE_SCRIPT, keys(eventId), userId);
        int code = result == null ? -1 : result.intValue();
        return switch (code) {
            case 1 -> ReserveResult.RESERVED;
            case 0 -> ReserveResult.SOLD_OUT;
            case -2 -> ReserveResult.DUPLICATE;
            default -> ReserveResult.NOT_LOADED;
        };
    }

    /** Give the seat back (compensation when the database step fails). */
    public void release(Long eventId, String userId) {
        redis.execute(RELEASE_SCRIPT, keys(eventId), userId);
    }

    /** Load inventory from the database the first time; SETNX means only the first loader wins. */
    public void loadIfAbsent(Long eventId, int availableSeats) {
        redis.opsForValue().setIfAbsent(seatsKey(eventId), String.valueOf(availableSeats));
    }

    public Long remainingSeats(Long eventId) {
        String value = redis.opsForValue().get(seatsKey(eventId));
        return value == null ? null : Long.valueOf(value);
    }

    private static List<String> keys(Long eventId) {
        return List.of(seatsKey(eventId), usersKey(eventId));
    }

    private static String seatsKey(Long eventId) {
        return "event:{" + eventId + "}:seats";
    }

    private static String usersKey(Long eventId) {
        return "event:{" + eventId + "}:users";
    }
}
