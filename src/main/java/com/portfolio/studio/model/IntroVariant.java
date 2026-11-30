package com.portfolio.studio.model;

public enum IntroVariant {
    ORIGINAL("original"),
    CHIPS("chips");

    private final String value;

    IntroVariant(String value) {
        this.value = value;
    }

    public String getValue() {
        return value;
    }

    public static IntroVariant fromValue(String value) {
        for (IntroVariant variant : values()) {
            if (variant.value.equals(value)) {
                return variant;
            }
        }
        throw new IllegalStateException("Invalid homepage intro variant: " + value);
    }
}
