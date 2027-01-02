package com.kuudrasuite.feature.weapon;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;

/** Particles that a weapon can make where it hits. */
public enum HitEffect {
    NONE("None", null),
    NOTES("Notes", ParticleTypes.NOTE),
    HEARTS("Hearts", ParticleTypes.HEART),
    FLAMES("Flames", ParticleTypes.FLAME),
    SOUL_FIRE("Soul Fire", ParticleTypes.SOUL_FIRE_FLAME),
    SPARKS("Sparks", ParticleTypes.ELECTRIC_SPARK),
    STARS("Stars", ParticleTypes.END_ROD),
    SNOW("Snow", ParticleTypes.SNOWFLAKE),
    MAGIC("Magic", ParticleTypes.WITCH),
    TOTEM("Totem", ParticleTypes.TOTEM_OF_UNDYING);

    private final String label;
    private final ParticleOptions particle;

    HitEffect(final String label, final ParticleOptions particle) {
        this.label = label;
        this.particle = particle;
    }

    public String label() {
        return label;
    }

    public HitEffect step(final int steps) {
        return values()[Math.floorMod(ordinal() + steps, values().length)];
    }

    /** Null for no effect. */
    ParticleOptions particle() {
        return particle;
    }
}
