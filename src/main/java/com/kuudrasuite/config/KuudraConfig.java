package com.kuudrasuite.config;

import com.kuudrasuite.feature.look.MobLook;
import com.kuudrasuite.feature.look.Rage;
import com.kuudrasuite.tracker.KuudraPhase;
import com.kuudrasuite.ui.Theme;
import dev.isxander.yacl3.config.v2.api.ConfigClassHandler;
import dev.isxander.yacl3.config.v2.api.SerialEntry;
import dev.isxander.yacl3.config.v2.api.serializer.GsonConfigSerializerBuilder;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * All persisted settings. Fields are public and non-final because YACL's
 * serializer binds to them directly. Anything that sends chat defaults to OFF.
 */
public class KuudraConfig {
    private static final Logger LOGGER = LoggerFactory.getLogger("3dlat/Config");

    public static final ConfigClassHandler<KuudraConfig> HANDLER = ConfigClassHandler.createBuilder(KuudraConfig.class)
            .id(Identifier.fromNamespaceAndPath("kuudrasuite", "config"))
            .serializer(handler -> GsonConfigSerializerBuilder.create(handler)
                    .setPath(FabricLoader.getInstance().getConfigDir().resolve("kuudrasuite.json"))
                    .build())
            .build();

    @SerialEntry public boolean lastBreathTracker = true;
    @SerialEntry public boolean lastBreathPartyMessage = false;

    @SerialEntry public boolean runSummary = true;
    @SerialEntry public boolean runSummaryPartyMessage = false;
    @SerialEntry public boolean sessionCard = true;
    @SerialEntry public boolean phaseAnnouncements = true;
    @SerialEntry public boolean tentacleWarning = true;

    @SerialEntry public boolean livePace = true;
    /** 0 for no target. */
    @SerialEntry public float targetSeconds = 0F;
    @SerialEntry public boolean timeTip = true;
    @SerialEntry public boolean celebration = true;

    @SerialEntry public boolean teamCard = true;
    @SerialEntry public boolean playerHistory = true;
    /** Sends chat by itself, so it is off until the user wants it. */
    @SerialEntry public boolean autoReply = false;

    @SerialEntry public boolean pearlReminder = true;
    @SerialEntry public float pearlAfterPodSeconds = 2F;
    @SerialEntry public boolean rendCard = true;
    @SerialEntry public boolean rendTracker = true;
    @SerialEntry public boolean rendTuxedoOnly = false;

    @SerialEntry public Theme theme = Theme.LAVA;
    @SerialEntry public MobLook kuudraLook = MobLook.NORMAL;
    /** Phases in which Kuudra has another look than the usual one. */
    @SerialEntry public Map<KuudraPhase, MobLook> phaseLooks = new EnumMap<>(KuudraPhase.class);
    @SerialEntry public Rage rage = Rage.HEALTH;
    @SerialEntry public MobLook tentacleLook = MobLook.NORMAL;
    @SerialEntry public MobLook mobLook = MobLook.NORMAL;
    @SerialEntry public boolean upsideDown = false;
    @SerialEntry public boolean bigHeads = false;
    @SerialEntry public boolean disco = false;
    /** File names of the user's skins that are switched off. */
    @SerialEntry public List<String> skinsOff = new ArrayList<>();
    @SerialEntry public boolean safeMode = false;
    @SerialEntry public boolean kuudraDataLogging = false;
    @SerialEntry public boolean disclaimerAccepted = false;

    public static KuudraConfig get() {
        return HANDLER.instance();
    }

    public static void load() {
        try {
            HANDLER.load();
            get().repair();
        } catch (final RuntimeException e) {
            LOGGER.error("Could not load config, using defaults", e);
        }
    }

    /** Names in the file that this version does not know are read as null. */
    void repair() {
        theme = theme == null ? Theme.LAVA : theme;
        rage = rage == null ? Rage.HEALTH : rage;
        kuudraLook = kuudraLook == null ? MobLook.NORMAL : kuudraLook;
        tentacleLook = tentacleLook == null ? MobLook.NORMAL : tentacleLook;
        mobLook = mobLook == null ? MobLook.NORMAL : mobLook;
        skinsOff = skinsOff == null ? new ArrayList<>() : skinsOff;
        final Map<KuudraPhase, MobLook> known = new EnumMap<>(KuudraPhase.class);
        if (phaseLooks != null) {
            phaseLooks.forEach((phase, look) -> {
                if (phase != null && look != null) {
                    known.put(phase, look);
                }
            });
        }
        phaseLooks = known;
    }

    public static void save() {
        try {
            HANDLER.save();
        } catch (final RuntimeException e) {
            LOGGER.error("Could not save config", e);
        }
    }

    /** True if a feature that sends chat may run right now. */
    public boolean chatFeaturesAllowed() {
        return !safeMode;
    }
}
