package com.kuudrasuite.feature.look;

import com.kuudrasuite.config.KuudraConfig;
import com.kuudrasuite.tracker.KuudraBossTracker;
import com.kuudrasuite.tracker.KuudraPhase;
import com.kuudrasuite.tracker.TentacleWatcher;
import com.kuudrasuite.util.Team;
import com.mojang.authlib.GameProfile;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.DoubleSupplier;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.core.ClientAsset;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Giant;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.level.Level;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Draws Kuudra and the mobs in a run as something else. Only the picture on this screen changes: the entities,
 * their hitboxes and everything the server sees stay the same.
 */
public final class MobLooks {
    private static final Logger LOGGER = LoggerFactory.getLogger("3dlat/Looks");
    private static final List<PlayerSkin> SKINS = Stream.of("alex", "ari", "makena", "noor", "sunny", "zuri")
            .map(name -> PlayerSkin.insecure(
                    new ClientAsset.ResourceTexture(Identifier.withDefaultNamespace("entity/player/slim/" + name)),
                    null, null, PlayerModelType.SLIM))
            .toList();

    private static final Map<MobLook, List<PlayerSkin>> HEADS = Arrays.stream(MobLook.values())
            .filter(look -> look.faces() > 0)
            .collect(Collectors.toMap(Function.identity(), MobLooks::faces, (first, second) -> first,
                    () -> new EnumMap<>(MobLook.class)));
    private static final List<MobLook> BIRDS = Arrays.stream(MobLook.values()).filter(MobLook::isBird).toList();
    private static final int FACE_MILLIS = 2500;

    /** How much of an armour stand is covered from the ground up. */
    private static final float SHOES_HEIGHT = 0.45F;
    private static final float LEGS_HEIGHT = 0.8F;
    private static final float ARM_HEIGHT = 2.6F;
    /** A player's head with its second layer. */
    private static final float HEAD_HEIGHT = 0.5F;
    private static final int DISCO_MILLIS = 1500;
    private static final int RED = 0xFFFF4040;
    private static final int GREEN = 0xFF40FF40;
    private static final int SHOE_COLOR = 0x5A2E17;
    private static final int TROUSER_COLOR = 0x2F4FA0;

    /** An entity that exists only to be drawn; it is never added to the world. */
    private record StandIn(MobLook look, LivingEntity entity, AbstractClientPlayer teammate) {
    }

    private final Supplier<KuudraPhase> phase;
    private final DoubleSupplier health;
    private final CustomSkins customSkins;
    private final TentacleWatcher tentacles;
    private final Map<Entity, StandIn> standIns = new WeakHashMap<>();
    private Level level;
    private boolean drawing;
    private boolean failed;

    /** Kuudra's health is a share of his full one. */
    public MobLooks(final Supplier<KuudraPhase> phase, final DoubleSupplier health, final CustomSkins customSkins,
                    final TentacleWatcher tentacles) {
        this.tentacles = tentacles;
        this.customSkins = customSkins;
        this.phase = phase;
        this.health = health;
    }

    /** Returns what to draw for an entity: the state the game made, or that of its stand-in. */
    public EntityRenderState change(final EntityRenderState normal, final Entity entity, final float partialTick) {
        // Giants carry the supplies, and invisible mobs only hold something up.
        if (drawing || failed || !(entity instanceof Mob mob) || mob instanceof Giant || normal.isInvisible
                || !(normal instanceof LivingEntityRenderState from) || phase.get() == KuudraPhase.NONE) {
            return normal;
        }
        final KuudraConfig config = KuudraConfig.get();
        final MobLook look = KuudraBossTracker.isKuudra(mob)
                ? config.phaseLooks.getOrDefault(phase.get(), config.kuudraLook)
                : TentacleWatcher.isTentacle(mob) ? config.tentacleLook : config.mobLook;
        // Drawing the stand-in comes back here, and it must stay what it is.
        drawing = true;
        try {
            final LivingEntityRenderState drawn = look == null || look == MobLook.NORMAL ? from
                    : draw(from, mob, look, partialTick);
            addEffects(drawn, mob, config);
            return drawn;
        } catch (final RuntimeException e) {
            // A look is not worth a crash in the middle of a run.
            failed = true;
            LOGGER.error("Could not draw the look {}, looks are off until the next start", look, e);
            return normal;
        } finally {
            drawing = false;
        }
    }

    private LivingEntityRenderState draw(final LivingEntityRenderState from, final Mob mob, final MobLook look,
                                         final float partialTick) {
        final StandIn made = standIn(mob, look);
        final LivingEntity standIn = made.entity;
        final PlayerSkin skin = look.isPlayer() ? skin(mob, made) : null;
        if (standIn == null || look.isPlayer() && skin == null || !(Minecraft.getInstance().getEntityRenderDispatcher()
                .extractEntity(standIn, partialTick) instanceof LivingEntityRenderState to)) {
            return from;
        }
        // As tall as the real one, so that it still shows where to aim.
        final float size = mob.getBbHeight() / switch (look) {
            case SHOES -> SHOES_HEIGHT;
            case LEGS -> LEGS_HEIGHT;
            case OCTOPUS_ARM -> ARM_HEIGHT;
            default -> look.isHead() ? HEAD_HEIGHT : standIn.getBbHeight();
        };
        copy(from, to, size);
        if (to instanceof AvatarRenderState player) {
            dress(player, skin);
        }
        if (look == MobLook.SHIVERS) {
            to.x += Math.sin(from.ageInTicks * 2.5) * 0.015 * mob.getBbWidth();
        }
        to.setData(ModelEffects.ARM, look == MobLook.OCTOPUS_ARM);
        to.setData(ModelEffects.HEAD_ONLY, look.isHead());
        return to;
    }

    private StandIn standIn(final Mob mob, final MobLook look) {
        if (level != mob.level()) {
            // Stand-ins keep their world in memory.
            level = mob.level();
            standIns.clear();
        }
        final StandIn known = standIns.get(mob);
        if (known != null && known.look == look) {
            return known;
        }
        final Entity made = look.isPlayer()
                ? new RemotePlayer(Minecraft.getInstance().level, new GameProfile(UUID.randomUUID(), "3dlat"))
                : look.type().create(mob.level(), EntitySpawnReason.LOAD);
        final LivingEntity standIn = made instanceof LivingEntity living ? living : null;
        if (standIn != null) {
            // The renderers ask for an id, which only entities in the world get.
            standIn.setId(mob.getId());
        }
        if (standIn instanceof ArmorStand) {
            standIn.setInvisible(true);
            standIn.setItemSlot(EquipmentSlot.FEET, dyed(Items.LEATHER_BOOTS, SHOE_COLOR));
            if (look == MobLook.LEGS) {
                standIn.setItemSlot(EquipmentSlot.LEGS, dyed(Items.LEATHER_LEGGINGS, TROUSER_COLOR));
            }
        }
        final StandIn result = new StandIn(look, standIn, look == MobLook.TEAM ? pick(Team.players(), mob) : null);
        standIns.put(mob, result);
        return result;
    }

    /** Null when there is none to show. */
    private PlayerSkin skin(final Mob mob, final StandIn standIn) {
        return switch (standIn.look) {
            case TEAM -> standIn.teammate == null ? null : standIn.teammate.getSkin();
            case CUSTOM, CUSTOM_HEAD -> pick(customSkins.looks(), mob);
            case BIRDS -> face(pick(BIRDS, mob));
            default -> standIn.look.isHead() ? face(standIn.look) : pick(SKINS, mob);
        };
    }

    private static List<PlayerSkin> faces(final MobLook look) {
        return IntStream.range(0, look.faces()).mapToObj(face -> PlayerSkin.insecure(new ClientAsset.ResourceTexture(
                Identifier.fromNamespaceAndPath("kuudrasuite", "entity/heads/" + look.name().toLowerCase(Locale.ROOT)
                        + (face == 0 ? "" : "_" + face))), null, null, PlayerModelType.WIDE)).toList();
    }

    /** Birds get angry, and the television changes its programme. */
    private PlayerSkin face(final MobLook look) {
        final Rage rage = KuudraConfig.get().rage;
        final int face = look.isBird() ? rage == null ? 0 : rage.level(health.getAsDouble())
                : (int) (Util.getMillis() / FACE_MILLIS % look.faces());
        return HEADS.get(look).get(face);
    }

    /** The same one every time for the same mob. */
    private static <T> T pick(final List<T> choices, final Mob mob) {
        return choices.isEmpty() ? null : choices.get(Math.floorMod(mob.getUUID().hashCode(), choices.size()));
    }

    private void addEffects(final LivingEntityRenderState state, final Mob mob, final KuudraConfig config) {
        if (config.upsideDown) {
            state.isUpsideDown = true;
        }
        if (config.bigHeads) {
            state.setData(ModelEffects.BIG_HEAD, true);
        }
        final Boolean danger = config.tentacleWarning ? tentacles.reaches(mob) : null;
        if (danger != null) {
            state.setData(ModelEffects.TINT, danger ? RED : GREEN);
            // Dark places must not hide the colour.
            state.lightCoords = LightCoordsUtil.FULL_BRIGHT;
        } else if (config.disco) {
            // Every mob is at another point of the rainbow.
            final long at = Util.getMillis() + Math.floorMod(mob.getUUID().hashCode(), DISCO_MILLIS);
            state.setData(ModelEffects.TINT,
                    0xFF000000 | Mth.hsvToRgb((float) (at % DISCO_MILLIS) / DISCO_MILLIS, 0.75F, 1F));
        }
    }

    private static ItemStack dyed(final Item item, final int color) {
        final ItemStack stack = new ItemStack(item);
        stack.set(DataComponents.DYED_COLOR, new DyedItemColor(color));
        return stack;
    }

    /** The stand-in is where the real one is and moves like it; other mods' outlines stay too. */
    private static void copy(final LivingEntityRenderState from, final LivingEntityRenderState to, final float size) {
        to.x = from.x;
        to.y = from.y;
        to.z = from.z;
        to.ageInTicks = from.ageInTicks;
        to.distanceToCameraSq = from.distanceToCameraSq;
        to.lightCoords = from.lightCoords;
        to.outlineColor = from.outlineColor;
        to.displayFireAnimation = from.displayFireAnimation;
        to.boundingBoxWidth = from.boundingBoxWidth;
        to.boundingBoxHeight = from.boundingBoxHeight;
        to.passengerOffset = from.passengerOffset;
        to.nameTag = from.nameTag;
        to.scoreText = from.scoreText;
        to.nameTagAttachment = from.nameTagAttachment;
        to.shadowRadius = from.shadowRadius;
        to.shadowPieces.clear();
        to.shadowPieces.addAll(from.shadowPieces);

        to.bodyRot = from.bodyRot;
        to.yRot = from.yRot;
        to.xRot = from.xRot;
        to.deathTime = from.deathTime;
        to.hasRedOverlay = from.hasRedOverlay;
        to.walkAnimationPos = from.walkAnimationPos;
        to.walkAnimationSpeed = from.walkAnimationSpeed;
        to.scale = size;
    }

    private static void dress(final AvatarRenderState player, final PlayerSkin skin) {
        player.skin = skin;
        player.showHat = true;
        player.showJacket = true;
        player.showLeftSleeve = true;
        player.showRightSleeve = true;
        player.showLeftPants = true;
        player.showRightPants = true;
        player.showCape = false;
    }
}
