package com.kuudrasuite.feature.run;

import java.util.Locale;

/** The runs since the player sat down; a long break starts a new session. */
public final class Session {
    static final long BREAK_MILLIS = 60 * 60 * 1000L;
    /** Runs per hour only means something after a few runs. */
    static final int HOURLY_RUNS = 3;

    private int won;
    private int failed;
    private double seconds;
    private double best = Double.POSITIVE_INFINITY;
    private long started;
    private long lastEnd;
    private String mvp = "";
    private int streak;

    /** Call when a run starts. */
    public void start(final long now) {
        if (won + failed == 0 || now - lastEnd > BREAK_MILLIS) {
            won = 0;
            failed = 0;
            seconds = 0;
            best = Double.POSITIVE_INFINITY;
            started = now;
            mvp = "";
            streak = 0;
        }
    }

    public void won(final double length, final long now) {
        won++;
        seconds += length;
        best = Math.min(best, length);
        lastEnd = now;
    }

    public void failed(final long now) {
        failed++;
        lastEnd = now;
    }

    /** Returns how many runs in a row this player has been the MVP, this one included. */
    public int mvp(final String name) {
        streak = name.equals(mvp) ? streak + 1 : 1;
        mvp = name;
        return streak;
    }

    public boolean isEmpty() {
        return won + failed == 0;
    }

    public int wins() {
        return won;
    }

    public String runs() {
        return failed == 0 ? String.valueOf(won) : won + " (" + failed + " failed)";
    }

    public String average() {
        return won == 0 ? "-" : String.format(Locale.ROOT, "%.1fs", seconds / won);
    }

    public String best() {
        return won == 0 ? "-" : String.format(Locale.ROOT, "%.1fs", best);
    }

    public String perHour() {
        return won < HOURLY_RUNS ? "-"
                : String.format(Locale.ROOT, "%.0f", won * 3_600_000.0 / Math.max(1, lastEnd - started));
    }
}
