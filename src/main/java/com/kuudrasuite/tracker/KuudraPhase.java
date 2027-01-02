package com.kuudrasuite.tracker;

import java.util.Locale;

/** Stages of a Kuudra run. {@link #number()} matches the phase numbers used in the config. */
public enum KuudraPhase {
    NONE(0),
    WAITING(0),
    SUPPLIES(1),
    BUILD(2),
    STUN_DPS(3),
    FINAL(4),
    ENDED(0);

    private final int number;

    KuudraPhase(final int number) {
        this.number = number;
    }

    public int number() {
        return number;
    }

    public boolean inRun() {
        return number > 0;
    }

    /** The name alone, without its number. */
    public String nameKey() {
        return translationKey() + ".name";
    }

    public String translationKey() {
        return "kuudrasuite.phase." + name().toLowerCase(Locale.ROOT);
    }
}
