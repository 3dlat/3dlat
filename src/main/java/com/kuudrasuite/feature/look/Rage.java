package com.kuudrasuite.feature.look;

/** When the birds look angry. */
public enum Rage {
    OFF("Never"),
    HEALTH("By health"),
    ALWAYS("Always");

    /** The faces of a bird, from calm to furious. */
    static final int LEVELS = 3;
    private final String label;

    Rage(final String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public Rage step(final int steps) {
        return values()[Math.floorMod(ordinal() + steps, values().length)];
    }

    /** From 0 for calm; the health is a share of the full one. */
    int level(final double health) {
        return switch (this) {
            case OFF -> 0;
            case HEALTH -> Math.clamp((int) ((1 - health) * LEVELS), 0, LEVELS - 1);
            case ALWAYS -> LEVELS - 1;
        };
    }
}
