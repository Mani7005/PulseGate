package com.pulsegate.rail.view;

/** Everything the booking page needs to know about one train/class/date. */
public record QuotaView(Long quotaId, String trainNumber, String trainName,
                        String fromCode, String fromName, String toCode, String toName,
                        String journeyDay, String departs, String arrives, String arrivalDay, String duration,
                        String classCode, String classLabel, String coach, int fare,
                        int available, int total, long opensAtEpochMs, String opensAtText,
                        boolean open, boolean departed, boolean ac) {}
