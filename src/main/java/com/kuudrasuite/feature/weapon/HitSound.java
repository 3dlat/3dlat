package com.kuudrasuite.feature.weapon;

import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/** Sounds of the game that a weapon can make when it hits. */
public enum HitSound {
    NONE("None", null),
    MEOW("Meow", "entity.cat.ambient"),
    /** One note after the other, like the Music Rune. */
    MUSIC("Music", "block.note_block.harp"),
    BELL("Bell", "block.note_block.bell"),
    WOOF("Woof", "entity.wolf.ambient"),
    CHICKEN("Chicken", "entity.chicken.ambient"),
    VILLAGER("Villager", "entity.villager.yes"),
    GOAT("Screaming Goat", "entity.goat.screaming.ambient"),
    CRYSTAL("Crystal", "block.amethyst_block.chime"),
    THUNDER("Thunder", "entity.lightning_bolt.thunder");

    /** Half tones around the middle of the note block. */
    private static final int[] TUNE = {-5, -1, 2, 7, 2, -1, 4, 7, 11, 7, 4, 2};
    private static final int OCTAVE = 12;

    private final String label;
    private final String id;

    HitSound(final String label, final String id) {
        this.label = label;
        this.id = id;
    }

    public String label() {
        return label;
    }

    public HitSound step(final int steps) {
        return values()[Math.floorMod(ordinal() + steps, values().length)];
    }

    /** Null for no sound. */
    public SoundEvent sound() {
        return id == null ? null : SoundEvent.createVariableRangeEvent(Identifier.withDefaultNamespace(id));
    }

    /** The speed to play the sound at for the hit with this number. */
    float pitch(final int hit) {
        return this == MUSIC || this == BELL
                ? (float) Math.pow(2, (double) TUNE[Math.floorMod(hit, TUNE.length)] / OCTAVE) : 1F;
    }

    float volume() {
        return this == THUNDER ? 0.4F : 1F;
    }
}
