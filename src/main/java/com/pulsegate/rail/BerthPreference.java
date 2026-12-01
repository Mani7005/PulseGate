package com.pulsegate.rail;

import java.util.List;

public enum BerthPreference {
    NONE("No preference", List.of()),
    LOWER("Lower", List.of(BerthType.LB, BerthType.SL)),
    MIDDLE("Middle", List.of(BerthType.MB)),
    UPPER("Upper", List.of(BerthType.UB, BerthType.SU)),
    SIDE("Side", List.of(BerthType.SL, BerthType.SU)),
    WINDOW("Window", List.of(BerthType.WS)),
    AISLE("Aisle", List.of(BerthType.AS));

    private final String label;
    private final List<BerthType> types;

    BerthPreference(String label, List<BerthType> types) {
        this.label = label;
        this.types = types;
    }

    public String label() { return label; }
    public List<BerthType> types() { return types; }
}
