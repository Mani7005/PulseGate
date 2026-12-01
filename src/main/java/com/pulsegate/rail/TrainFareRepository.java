package com.pulsegate.rail;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TrainFareRepository extends JpaRepository<TrainFare, Long> {
    Optional<TrainFare> findByTrainIdAndTravelClass(Long trainId, TravelClass travelClass);
    List<TrainFare> findAllByOrderByTrainIdAscTravelClassAsc();
}
