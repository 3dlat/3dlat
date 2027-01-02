package com.kuudrasuite.feature.look;

import java.util.function.Supplier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;

/** What Kuudra or the other mobs can be drawn as. */
public enum MobLook {
    NORMAL("Normal", () -> null),
    CAT("Cat", () -> EntityTypes.CAT),
    /** Jerry is a plain villager. */
    JERRY("Jerry", () -> EntityTypes.VILLAGER),
    /** Players with the game's own skins. */
    GIRLS("Girls", () -> null),
    /** Players nearby, the user among them. */
    TEAM("Teammates", () -> null),
    /** The user's own pictures. */
    CUSTOM("My Skins", () -> null),
    SLIME("Slime", () -> EntityTypes.SLIME),
    GHAST("Ghast", () -> EntityTypes.GHAST),
    CHICKEN("Chicken", () -> EntityTypes.CHICKEN),
    PIG("Pig", () -> EntityTypes.PIG),
    PANDA("Panda", () -> EntityTypes.PANDA),
    IRON_GOLEM("Iron Golem", () -> EntityTypes.IRON_GOLEM),
    /** Only the boots, or the legs with boots, of an armour stand that is itself not drawn. */
    SHOES("Shoes", () -> EntityTypes.ARMOR_STAND),
    LEGS("Legs", () -> EntityTypes.ARMOR_STAND),
    /** One arm made of a squid's tentacles. */
    OCTOPUS_ARM("Octopus Arm", () -> EntityTypes.SQUID),
    /** Round birds drawn for this mod: every mob another one, or all the same. */
    BIRDS("All Birds", () -> null),
    OWL("Owl", () -> null),
    TOUCAN("Toucan", () -> null),
    PENGUIN("Penguin", () -> null),
    FLAMINGO("Flamingo", () -> null),
    PARROT("Parrot", () -> null),
    PEACOCK("Peacock", () -> null),
    /** A block of blue cheese. */
    STINKY("Sir Stinky", () -> null),
    TOAST("Grumpy Toast", () -> null),
    SHIVERS("Shivers", () -> null),
    OLD_TV("Old TV", () -> null),
    /** Only the head of the user's own pictures. */
    CUSTOM_HEAD("My Skins Cube", () -> null);

    private final String label;
    private final Supplier<EntityType<?>> type;

    MobLook(final String label, final Supplier<EntityType<?>> type) {
        this.label = label;
        this.type = type;
    }

    public String label() {
        return label;
    }

    /** Null for the looks that are not a mob. */
    EntityType<?> type() {
        return type.get();
    }

    boolean isPlayer() {
        return this == GIRLS || this == TEAM || this == CUSTOM || isHead();
    }

    /** Only the head of a player, as birds and cheese need no more. */
    boolean isHead() {
        return ordinal() >= BIRDS.ordinal();
    }

    boolean isBird() {
        return ordinal() > BIRDS.ordinal() && ordinal() < STINKY.ordinal();
    }

    /** How many faces it has in the mod's own pictures. */
    int faces() {
        return isBird() ? Rage.LEVELS : this == OLD_TV ? 3 : isHead() && this != BIRDS && this != CUSTOM_HEAD ? 1 : 0;
    }

    /** Like step, with null for no choice before the first look. */
    public static MobLook stepOrNone(final MobLook look, final int steps) {
        final int at = Math.floorMod((look == null ? 0 : look.ordinal() + 1) + steps, values().length + 1);
        return at == 0 ? null : values()[at - 1];
    }

    public MobLook step(final int steps) {
        return values()[Math.floorMod(ordinal() + steps, values().length)];
    }
}
