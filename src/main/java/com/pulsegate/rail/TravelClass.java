package com.pulsegate.rail;

/**
 * Travel classes with their Tatkal rules.
 * Tatkal opens one day before the journey: 10:00 for AC classes, 11:00 for Sleeper.
 */
public enum TravelClass {
    SL("SL", "Sleeper", "S4", 72, 11, new BerthType[]{BerthType.LB, BerthType.MB, BerthType.UB, BerthType.LB, BerthType.MB, BerthType.UB, BerthType.SL, BerthType.SU}),
    THREE_A("3A", "AC 3 Tier", "B2", 64, 10, new BerthType[]{BerthType.LB, BerthType.MB, BerthType.UB, BerthType.LB, BerthType.MB, BerthType.UB, BerthType.SL, BerthType.SU}),
    TWO_A("2A", "AC 2 Tier", "A1", 48, 10, new BerthType[]{BerthType.LB, BerthType.UB, BerthType.LB, BerthType.UB, BerthType.SL, BerthType.SU}),
    CC("CC", "AC Chair Car", "C2", 78, 10, new BerthType[]{BerthType.WS, BerthType.MS, BerthType.AS, BerthType.AS, BerthType.WS}),
    EC("EC", "Executive Chair Car", "E1", 56, 10, new BerthType[]{BerthType.WS, BerthType.AS, BerthType.AS, BerthType.WS});

    private final String code;
    private final String label;
    private final String tatkalCoach;
    private final int tatkalSeats;
    private final int opensAtHour;
    private final BerthType[] layout; // repeating pattern of berths in one bay/row

    TravelClass(String code, String label, String tatkalCoach, int tatkalSeats, int opensAtHour, BerthType[] layout) {
        this.code = code;
        this.label = label;
        this.tatkalCoach = tatkalCoach;
        this.tatkalSeats = tatkalSeats;
        this.opensAtHour = opensAtHour;
        this.layout = layout;
    }

    public String code() { return code; }
    public String label() { return label; }
    public String tatkalCoach() { return tatkalCoach; }
    public int tatkalSeats() { return tatkalSeats; }
    public int opensAtHour() { return opensAtHour; }
    public boolean isAc() { return this != SL; }

    /** Berth type of berth number n (1-based), e.g. Sleeper berth 7 is a side lower. */
    public BerthType berthType(int berthNo) {
        return layout[(berthNo - 1) % layout.length];
    }
}
