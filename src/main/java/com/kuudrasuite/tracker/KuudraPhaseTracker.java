package com.kuudrasuite.tracker;

import com.kuudrasuite.config.KuudraConfig;
import com.kuudrasuite.integration.LocationState;
import com.kuudrasuite.integration.ScoreboardReader;
import com.kuudrasuite.util.DebugLog;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiConsumer;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Util;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Works out the current Kuudra phase from Elle's NPC lines and the run's end
 * message, with the sidebar as a fallback for detecting the instance.
 *
 * FALLBACK — verify on live server: the trigger lines below come from known
 * Kuudra dialogue and have not yet been checked against this player's game.
 * While in Kuudra, every non-player chat line and every sidebar change is
 * written to the debug log so the triggers can be confirmed or corrected.
 */
public final class KuudraPhaseTracker {
    private static final Logger LOGGER = LoggerFactory.getLogger("KuudraSuite/Phase");
    private static final int SIDEBAR_INTERVAL_TICKS = 20;

    private static final String START = "[NPC] Elle: Okay adventurers, I will go and fish up Kuudra!";
    private static final String BUILD = "[NPC] Elle: OMG! Great work collecting my supplies!";
    private static final String STUN_DPS = "[NPC] Elle: Phew! The Ballista is finally ready!";
    private static final String FINAL = "[NPC] Elle: POW! SURELY THAT'S IT!";
    private static final String VICTORY = "KUUDRA DOWN!";
    private static final String DEFEAT = "DEFEAT";
    private static final String HOLLOW_SIDEBAR = "kuudra's hollow";

    /** Player-written chat is never logged: party, guild, DMs and public SkyBlock chat. */
    private static final Pattern PLAYER_CHAT = Pattern.compile(
            "^(Party|Guild|Officer|Co-op) > .*|^(From|To) .*|^\\[\\d+\\] .*|^[A-Za-z0-9_]{1,16}: .*");

    private final DebugLog debugLog;
    private final List<BiConsumer<KuudraPhase, KuudraPhase>> listeners = new CopyOnWriteArrayList<>();

    private KuudraPhase phase = KuudraPhase.NONE;
    private long phaseStartMillis = Util.getMillis();
    private List<String> lastSidebar = List.of();
    private int tickCounter;
    private String server = "";

    public KuudraPhaseTracker(final DebugLog debugLog) {
        this.debugLog = debugLog;
    }

    /** Called with (previous, current) on every phase change. */
    public void addListener(final BiConsumer<KuudraPhase, KuudraPhase> listener) {
        listeners.add(listener);
    }

    public KuudraPhase phase() {
        return phase;
    }

    /** The most recently read sidebar lines (title first). */
    public List<String> sidebar() {
        return lastSidebar;
    }

    /** Milliseconds since the current phase began. */
    public long phaseElapsedMillis() {
        return Util.getMillis() - phaseStartMillis;
    }

    public void onLocation(final LocationState location) {
        if (location.isKuudra()) {
            // Another server is another run, also when the last one was left without an end message.
            final boolean moved = !server.isEmpty() && !server.equals(location.serverName());
            server = location.serverName();
            if (phase == KuudraPhase.NONE || moved && phase != KuudraPhase.WAITING) {
                setPhase(KuudraPhase.WAITING, "location mode=" + location.mode());
            }
        } else {
            server = "";
            if (phase != KuudraPhase.NONE) {
                setPhase(KuudraPhase.NONE, "left Kuudra (server=" + location.serverName() + ")");
            }
        }
    }

    public void onChat(final String line) {
        final KuudraPhase next = matchTrigger(line);
        if (next != null && next != phase) {
            setPhase(next, "chat: " + line);
        } else if (phase != KuudraPhase.NONE && dataLoggingOn() && !isPlayerChat(line)) {
            debugLog.write("chat", line);
        }
    }

    public void onTick(final Minecraft client) {
        if (++tickCounter < SIDEBAR_INTERVAL_TICKS) {
            return;
        }
        tickCounter = 0;
        final List<String> sidebar = ScoreboardReader.readSidebar(client);
        final boolean inHollow = sidebar.stream().anyMatch(s -> s.toLowerCase(Locale.ROOT).contains(HOLLOW_SIDEBAR));
        if (inHollow && phase == KuudraPhase.NONE) {
            setPhase(KuudraPhase.WAITING, "sidebar shows Kuudra's Hollow");
        }
        if (phase != KuudraPhase.NONE && dataLoggingOn() && !sidebar.equals(lastSidebar)) {
            debugLog.write("sidebar", String.join(" | ", sidebar));
        }
        lastSidebar = sidebar;
    }

    private static KuudraPhase matchTrigger(final String line) {
        if (line.startsWith(START)) {
            return KuudraPhase.SUPPLIES;
        }
        if (line.startsWith(BUILD)) {
            return KuudraPhase.BUILD;
        }
        if (line.startsWith(STUN_DPS)) {
            return KuudraPhase.STUN_DPS;
        }
        if (line.startsWith(FINAL)) {
            return KuudraPhase.FINAL;
        }
        if (line.equals(VICTORY) || line.equals(DEFEAT)) {
            return KuudraPhase.ENDED;
        }
        return null;
    }

    private static boolean isPlayerChat(final String line) {
        return !line.startsWith("[NPC]") && PLAYER_CHAT.matcher(line).matches();
    }

    private static boolean dataLoggingOn() {
        return KuudraConfig.get().kuudraDataLogging;
    }

    private void setPhase(final KuudraPhase next, final String reason) {
        final KuudraPhase previous = phase;
        phase = next;
        phaseStartMillis = Util.getMillis();
        debugLog.write("phase", previous + " -> " + next + " (" + reason + ")");
        for (final BiConsumer<KuudraPhase, KuudraPhase> listener : listeners) {
            try {
                listener.accept(previous, next);
            } catch (final RuntimeException e) {
                LOGGER.error("Phase listener failed", e);
            }
        }
    }
}
