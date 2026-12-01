package com.pulsegate.ticket.dto;

import java.util.List;

public record TicketView(String pnr, String status, boolean cancellable,
                         String trainNumber, String trainName,
                         String fromCode, String fromName, String toCode, String toName,
                         String journeyDay, String departs, String arrives, String arrivalDay,
                         String classCode, String classLabel, String coach,
                         int totalFare, String bookedAt, String cancelledAt, String bookedBy,
                         List<PassengerView> passengers) {

    public boolean confirmed() {
        return "CONFIRMED".equals(status);
    }
}
