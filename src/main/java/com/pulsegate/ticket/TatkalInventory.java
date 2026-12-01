package com.pulsegate.ticket;

import java.util.List;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

/**
 * Fast gate in front of the database: berth counts per quota held in Redis.
 * The Lua scripts run atomically, so "enough berths? already booked? take n" can't interleave.
 */
@Component
public class TatkalInventory {

    public enum Result { RESERVED, SOLD_OUT, NOT_ENOUGH, DUPLICATE, NOT_LOADED }

    private static final DefaultRedisScript<Long> RESERVE = new DefaultRedisScript<>("""
            local seats = redis.call('GET', KEYS[1])
            if not seats then return -1 end
            if redis.call('SISMEMBER', KEYS[2], ARGV[1]) == 1 then return -2 end
            local left = tonumber(seats)
            local n = tonumber(ARGV[2])
            if left <= 0 then return 0 end
            if left < n then return -3 end
            redis.call('DECRBY', KEYS[1], n)
            redis.call('SADD', KEYS[2], ARGV[1])
            return 1
            """, Long.class);

    /** Give berths back, but only if this user really held them and the counter exists. */
    private static final DefaultRedisScript<Long> RELEASE = new DefaultRedisScript<>("""
            if redis.call('SREM', KEYS[2], ARGV[1]) == 1 and redis.call('EXISTS', KEYS[1]) == 1 then
                redis.call('INCRBY', KEYS[1], tonumber(ARGV[2]))
            end
            return 1
            """, Long.class);

    private final StringRedisTemplate redis;

    public TatkalInventory(StringRedisTemplate redis) {
        this.redis = redis;
    }

    public Result reserve(Long quotaId, String username, int berths) {
        Long r = redis.execute(RESERVE, keys(quotaId), username, String.valueOf(berths));
        return switch (r == null ? -1 : r.intValue()) {
            case 1 -> Result.RESERVED;
            case 0 -> Result.SOLD_OUT;
            case -2 -> Result.DUPLICATE;
            case -3 -> Result.NOT_ENOUGH;
            default -> Result.NOT_LOADED;
        };
    }

    public void release(Long quotaId, String username, int berths) {
        redis.execute(RELEASE, keys(quotaId), username, String.valueOf(berths));
    }

    public void loadIfAbsent(Long quotaId, int available) {
        redis.opsForValue().setIfAbsent(seatsKey(quotaId), String.valueOf(available));
    }

    public Long remaining(Long quotaId) {
        String v = redis.opsForValue().get(seatsKey(quotaId));
        return v == null ? null : Long.valueOf(v);
    }

    public void clear(Long quotaId) {
        redis.delete(keys(quotaId));
    }

    private static List<String> keys(Long quotaId) {
        return List.of(seatsKey(quotaId), "tatkal:{" + quotaId + "}:users");
    }

    private static String seatsKey(Long quotaId) {
        return "tatkal:{" + quotaId + "}:seats";
    }
}
