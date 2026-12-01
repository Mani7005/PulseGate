package com.pulsegate.rail;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface QuotaRepository extends JpaRepository<Quota, Long> {

    List<Quota> findByRunIdIn(Collection<Long> runIds);

    List<Quota> findByRunJourneyDate(java.time.LocalDate journeyDate);

    /** Atomic: takes n seats only if n are still free. Returns 1 on success, 0 if not enough. */
    @Modifying
    @Query("update Quota q set q.availableSeats = q.availableSeats - :n where q.id = :id and q.availableSeats >= :n")
    int takeSeats(@Param("id") Long id, @Param("n") int n);

    /** New fare for every not-yet-departed run of this train and class (tickets keep the fare they paid). */
    @Modifying
    @Query("""
            update Quota q set q.fare = :fare
            where q.travelClass = :travelClass
              and q.run.id in (select r.id from TrainRun r where r.train.id = :trainId and r.journeyDate >= :fromDate)
            """)
    int updateFare(@Param("trainId") Long trainId, @Param("travelClass") TravelClass travelClass,
                   @Param("fare") int fare, @Param("fromDate") java.time.LocalDate fromDate);

    @Modifying
    @Query("update Quota q set q.availableSeats = q.availableSeats + :n where q.id = :id")
    int returnSeats(@Param("id") Long id, @Param("n") int n);
}
