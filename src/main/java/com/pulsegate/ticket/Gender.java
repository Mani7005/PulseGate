package com.pulsegate.ticket;

public enum Gender {
    M("Male"),
    F("Female"),
    T("Transgender");

    private final String label;

    Gender(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
