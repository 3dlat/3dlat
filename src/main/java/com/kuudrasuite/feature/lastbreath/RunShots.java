package com.kuudrasuite.feature.lastbreath;

import com.kuudrasuite.tracker.KuudraPhase;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Follows the Last Breath shots of one run and reports exactly once. Logged runs show teams shooting around
 * the moment the last supply is placed, from about two seconds before to two seconds after.
 */
public final class RunShots {
    static final int MISSING_TICKS = 60;
    static final int REPORT_TICKS = 80;
    /** Also wait until the shooting has stopped for this long. */
    static final int QUIET_TICKS = 40;

    /** What to report on this tick. */
    public enum Event { NONE, MISSING, USED }

    private record Shot(String player, long tick) {
    }

    private static final long NOT_YET = -1;
    private final Set<Shot> shots = new LinkedHashSet<>();
    private boolean running;
    private long supplied = NOT_YET;
    private long lastShot = NOT_YET;

    public void phase(final KuudraPhase next, final long tick) {
        if (next == KuudraPhase.SUPPLIES) {
            clear();
            running = true;
        } else if (next == KuudraPhase.BUILD && running) {
            supplied = tick;
        } else if (next == KuudraPhase.NONE || next == KuudraPhase.ENDED) {
            clear();
        }
    }

    /** Returns whether this is a new shot in this run; arrows of the same tick belong to one shot. */
    public boolean shot(final String player, final long tick) {
        if (!running) {
            return false;
        }
        lastShot = tick;
        return shots.add(new Shot(player, tick));
    }

    /** Call once per tick. */
    public Event tick(final long tick) {
        if (!running || supplied == NOT_YET) {
            return Event.NONE;
        }
        if (shots.isEmpty()) {
            if (tick < supplied + MISSING_TICKS) {
                return Event.NONE;
            }
            running = false;
            return Event.MISSING;
        }
        if (tick < supplied + REPORT_TICKS || tick < lastShot + QUIET_TICKS) {
            return Event.NONE;
        }
        running = false;
        return Event.USED;
    }

    /** The counted shots, such as "Alex x3, Steve x1". */
    public String summary() {
        final Map<String, Integer> counts = new LinkedHashMap<>();
        shots.forEach(shot -> counts.merge(shot.player, 1, Integer::sum));
        return counts.entrySet().stream().map(entry -> entry.getKey() + " x" + entry.getValue())
                .collect(Collectors.joining(", "));
    }

    public void clear() {
        shots.clear();
        running = false;
        supplied = NOT_YET;
        lastShot = NOT_YET;
    }
}
