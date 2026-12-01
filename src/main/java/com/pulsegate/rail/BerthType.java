package com.pulsegate.rail;

public enum BerthType {
    LB("Lower"),
    MB("Middle"),
    UB("Upper"),
    SL("Side lower"),
    SU("Side upper"),
    WS("Window"),
    MS("Middle"),
    AS("Aisle");

    private final String label;

    BerthType(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
