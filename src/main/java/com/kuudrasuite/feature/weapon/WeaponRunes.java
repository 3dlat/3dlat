package com.kuudrasuite.feature.weapon;

import com.google.gson.reflect.TypeToken;
import com.kuudrasuite.util.JsonFile;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/** A sound and an effect for each of the user's weapons, heard and seen only by the user. */
public final class WeaponRunes {
    /** Weapons with many arrows would otherwise make one long noise. */
    private static final long GAP_MILLIS = 90;
    private static final int PARTICLES = 8;
    private static final Identifier FIRST = Identifier.fromNamespaceAndPath("kuudrasuite", "first");
    private static final double RANGE = 60;
    /** Where an arrow's effect shows when nothing is under the crosshair. */
    private static final double FALLBACK_RANGE = 6;

    /** What one weapon does. */
    public record Rune(HitSound sound, HitEffect effect) {
        private static final Rune NOTHING = new Rune(HitSound.NONE, HitEffect.NONE);

        public Rune {
            // A name in the file that is not known is read as null.
            sound = sound == null ? HitSound.NONE : sound;
            effect = effect == null ? HitEffect.NONE : effect;
        }
    }

    private final JsonFile<Map<String, Rune>> file;
    private final Map<String, Rune> runes;
    private long lastHit;
    private int hits;

    public WeaponRunes(final Path path) {
        file = new JsonFile<>(path, new TypeToken<>() { });
        runes = file.load(new TreeMap<>());
    }

    public void register() {
        // Before other mods, which may keep a click from the ones after them.
        AttackEntityCallback.EVENT.addPhaseOrdering(FIRST, Event.DEFAULT_PHASE);
        UseItemCallback.EVENT.addPhaseOrdering(FIRST, Event.DEFAULT_PHASE);
        AttackEntityCallback.EVENT.register(FIRST, (player, level, hand, entity, hitResult) -> {
            if (level.isClientSide() && player == Minecraft.getInstance().player && entity instanceof LivingEntity) {
                hit(entity.getBoundingBox().getCenter());
            }
            return InteractionResult.PASS;
        });
        // Weapons like the Hyperion hit with a right click. A bow's click is not a hit, its arrow is.
        UseItemCallback.EVENT.register(FIRST, (player, level, hand) -> {
            if (level.isClientSide() && player == Minecraft.getInstance().player && hand == InteractionHand.MAIN_HAND
                    && !(weapon().getItem() instanceof ProjectileWeaponItem)) {
                hit(target(Minecraft.getInstance().player));
            }
            return InteractionResult.PASS;
        });
    }

    /** The server tells an archer with a sound that an arrow has hit. */
    public void onArrowHit() {
        final LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) {
            hit(target(player));
        }
    }

    private static Vec3 target(final LocalPlayer player) {
        final Vec3 eye = player.getEyePosition();
        final Vec3 far = eye.add(player.getLookAngle().scale(RANGE));
        final EntityHitResult result = ProjectileUtil.getEntityHitResult(player, eye, far,
                player.getBoundingBox().expandTowards(far.subtract(eye)).inflate(1),
                entity -> entity instanceof LivingEntity && entity.isAlive() && !entity.isInvisible(), RANGE * RANGE);
        return result == null ? eye.add(player.getLookAngle().scale(FALLBACK_RANGE))
                : result.getEntity().getBoundingBox().getCenter();
    }

    private void hit(final Vec3 at) {
        final Rune rune = held();
        final long now = Util.getMillis();
        if (rune.equals(Rune.NOTHING) || now - lastHit < GAP_MILLIS) {
            return;
        }
        lastHit = now;
        hits++;
        play(rune.sound);
        final ClientLevel level = Minecraft.getInstance().level;
        if (rune.effect.particle() != null) {
            final RandomSource random = level.getRandom();
            for (int i = 0; i < PARTICLES; i++) {
                level.addParticle(rune.effect.particle(), at.x + random.nextGaussian() * 0.4,
                        at.y + random.nextGaussian() * 0.4, at.z + random.nextGaussian() * 0.4,
                        // Notes take their colour from the first speed.
                        rune.effect == HitEffect.NOTES ? random.nextDouble() : random.nextGaussian() * 0.05,
                        random.nextGaussian() * 0.05, random.nextGaussian() * 0.05);
            }
        }
    }

    private void play(final HitSound sound) {
        final SoundEvent event = sound.sound();
        if (event != null) {
            Minecraft.getInstance().getSoundManager()
                    .play(SimpleSoundInstance.forUI(event, sound.pitch(hits), sound.volume()));
        }
    }

    /** The weapon in the user's hand, or an empty stack. */
    public static ItemStack weapon() {
        final LocalPlayer player = Minecraft.getInstance().player;
        return player == null ? ItemStack.EMPTY : player.getMainHandItem();
    }

    /** SkyBlock's own id, which stays the same after a reforge; the name for other items. */
    private static String key(final ItemStack stack) {
        final CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        final String id = data == null ? "" : data.copyTag().getStringOr("id", "");
        return id.isEmpty() ? stack.getHoverName().getString() : id;
    }

    /** What the weapon in the hand does. */
    public Rune held() {
        final ItemStack weapon = weapon();
        return weapon.isEmpty() ? Rune.NOTHING : runes.getOrDefault(key(weapon), Rune.NOTHING);
    }

    /** For the weapon in the hand; plays the sound as a sample. */
    public void changeSound(final int steps) {
        set(new Rune(held().sound.step(steps), held().effect));
        hits++;
        play(held().sound);
    }

    public void changeEffect(final int steps) {
        set(new Rune(held().sound, held().effect.step(steps)));
    }

    private void set(final Rune rune) {
        final ItemStack weapon = weapon();
        if (weapon.isEmpty()) {
            return;
        }
        if (rune.equals(Rune.NOTHING)) {
            runes.remove(key(weapon));
        } else {
            runes.put(key(weapon), rune);
        }
        file.save(runes);
    }

    /** Hits that made a sound or an effect. */
    public int hits() {
        return hits;
    }
}
