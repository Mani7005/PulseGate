package com.pulsegate.rail;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SeatRepository extends JpaRepository<Seat, Long> {

    /**
     * Picks and locks one free berth, preferring the passenger's berth types.
     *
     * FOR UPDATE SKIP LOCKED is the key: if another booking is in the middle of taking a berth,
     * we skip it and take the next free one instead of waiting. Thousands of bookings can
     * allocate berths in parallel and two passengers can never get the same berth.
     */
    @Query(value = """
            SELECT * FROM seats
            WHERE quota_id = :quotaId AND ticket_id IS NULL
            ORDER BY CASE WHEN berth_type IN (:types) THEN 0 ELSE 1 END, berth_no
            LIMIT 1
            FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    Optional<Seat> lockFreeSeat(@Param("quotaId") Long quotaId, @Param("types") List<String> types);

    @Modifying
    @Query("update Seat s set s.ticketId = null where s.ticketId = :ticketId")
    int releaseByTicket(@Param("ticketId") Long ticketId);

    @Modifying
    @Query("update Seat s set s.ticketId = null where s.quotaId = :quotaId")
    int releaseAll(@Param("quotaId") Long quotaId);
}
