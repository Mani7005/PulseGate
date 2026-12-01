package com.pulsegate.ticket;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TicketRepository extends JpaRepository<Ticket, Long> {
    Optional<Ticket> findByPnr(String pnr);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from Ticket t where t.pnr = :pnr")
    Optional<Ticket> lockByPnr(@Param("pnr") String pnr);

    List<Ticket> findByUsernameOrderByBookedAtDesc(String username);
    List<Ticket> findByQuotaId(Long quotaId);
    long countByQuotaIdAndStatus(Long quotaId, TicketStatus status);
}
