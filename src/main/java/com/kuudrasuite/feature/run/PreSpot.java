package com.kuudrasuite.feature.run;

import net.minecraft.world.phys.Vec3;

/** The four places where players wait for their first supply. */
public enum PreSpot {
    TRIANGLE("Triangle", -67.5, 77, -122.5, 15),
    X("X", -142.5, 77, -151, 30),
    EQUALS("Equals", -65.5, 76, -87.5, 15),
    SLASH("Slash", -113.5, 77, -68.5, 15);

    private final String label;
    private final Vec3 middle;
    private final double radius;

    PreSpot(final String label, final double x, final double y, final double z, final double radius) {
        this.label = label;
        this.middle = new Vec3(x, y, z);
        this.radius = radius;
    }

    public String label() {
        return label;
    }

    /** The spot a player stands at, or null. */
    static PreSpot at(final Vec3 position) {
        for (final PreSpot spot : values()) {
            if (position.distanceTo(spot.middle) <= spot.radius) {
                return spot;
            }
        }
        return null;
    }
}
