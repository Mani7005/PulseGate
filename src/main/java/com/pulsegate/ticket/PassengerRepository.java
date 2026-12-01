package com.pulsegate.ticket;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PassengerRepository extends JpaRepository<Passenger, Long> {
    List<Passenger> findByTicketIdOrderByIdAsc(Long ticketId);
    List<Passenger> findByTicketIdIn(Collection<Long> ticketIds);

    @Modifying
    @Query("delete from Passenger p where p.ticketId in :ticketIds")
    int deleteByTicketIds(@Param("ticketIds") Collection<Long> ticketIds);
}
