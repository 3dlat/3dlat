package com.kuudrasuite.feature.lastbreath;

import java.util.LinkedHashMap;
import java.util.Map;

/** Counts shots per player. A player's count starts over after a pause without shots. */
public final class ShotLog {
    static final int PAUSE_TICKS = 15 * 20;

    private final Map<String, Entry> entries = new LinkedHashMap<>();

    /** Shots of the whole run, which a pause does not end. */
    private final Map<String, Integer> totals = new LinkedHashMap<>();

    private static final class Entry {
        private int shots;
        private long last;
    }

    /** Adds a shot and returns whether it is the player's first since the last pause. */
    public boolean add(final String player, final long tick) {
        expire(tick);
        final Entry entry = entries.computeIfAbsent(player, name -> new Entry());
        // Arrows that appear in the same tick belong to one shot.
        if (entry.shots == 0 || entry.last != tick) {
            entry.shots++;
            totals.merge(player, 1, Integer::sum);
        }
        entry.last = tick;
        return entry.shots == 1;
    }

    public Map<String, Integer> current(final long tick) {
        expire(tick);
        final Map<String, Integer> shots = new LinkedHashMap<>();
        entries.forEach((player, entry) -> shots.put(player, entry.shots));
        return shots;
    }

    public Map<String, Integer> totals() {
        return new LinkedHashMap<>(totals);
    }

    /** Everybody starts at zero again. */
    public void newRun() {
        totals.clear();
    }

    public void clear() {
        entries.clear();
    }

    private void expire(final long tick) {
        entries.values().removeIf(entry -> tick - entry.last > PAUSE_TICKS);
    }
}
