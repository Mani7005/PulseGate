package com.pulsegate.rail;

import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TrainRunRepository extends JpaRepository<TrainRun, Long> {

    boolean existsByTrainIdAndJourneyDate(Long trainId, LocalDate journeyDate);

    List<TrainRun> findByJourneyDate(LocalDate journeyDate);

    @Query("select distinct r.journeyDate from TrainRun r where r.journeyDate >= :start order by r.journeyDate")
    List<LocalDate> findJourneyDatesFrom(@Param("start") LocalDate start);
}
