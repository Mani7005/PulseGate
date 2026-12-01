package com.pulsegate.rail.view;

/** One class of one train in the search results. state: OPEN, UPCOMING, SOLD_OUT, DEPARTED */
public record ClassAvailability(Long quotaId, String code, String label, int fare,
                                int available, int total, String state, String note) {

    public boolean bookable() {
        return "OPEN".equals(state) || "UPCOMING".equals(state);
    }
}
