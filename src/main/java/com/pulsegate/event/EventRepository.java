package com.pulsegate.event;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EventRepository extends JpaRepository<Event, Long> {

    /** PESSIMISTIC: SELECT ... FOR UPDATE. Other transactions wait until we commit. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Event e where e.id = :id")
    Optional<Event> findByIdForUpdate(@Param("id") Long id);

    /** NAIVE: blindly writes a value we computed earlier. This is what causes lost updates. */
    @Modifying
    @Query("update Event e set e.availableSeats = :seats where e.id = :id")
    int overwriteAvailableSeats(@Param("id") Long id, @Param("seats") int seats);

    /**
     * Atomic conditional decrement: the check and the write happen in ONE statement,
     * so the database itself guarantees we never go below zero. Returns rows updated (0 or 1).
     */
    @Modifying
    @Query("update Event e set e.availableSeats = e.availableSeats - 1 where e.id = :id and e.availableSeats > 0")
    int decrementIfAvailable(@Param("id") Long id);
}
