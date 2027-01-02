package com.kuudrasuite.feature.run;

import com.google.gson.reflect.TypeToken;
import com.kuudrasuite.util.JsonFile;
import java.nio.file.Path;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/** Averages of everyone from finished runs, kept in a file on this computer only. */
public final class PlayerHistory {
    /** Totals of one player; averages are worked out when shown. */
    public static final class Totals {
        int runs;
        int supplies;
        double supplySeconds;
        int pullRuns;
        /** Runs with a pull that nobody else had a part in, and the best such pull of each in millions. */
        int aloneRuns;
        double aloneMillions;
        int lateRuns;
        int lastBreathShots;

        public int runs() {
            return runs;
        }

        public int lastBreathShots() {
            return lastBreathShots;
        }

        /** The averages are not a number when there is nothing to average. */
        public double supplyAverage() {
            return supplies == 0 ? Double.NaN : supplySeconds / supplies;
        }

        public double pullAverage() {
            return aloneRuns == 0 ? Double.NaN : aloneMillions / aloneRuns;
        }

        public double latePercent() {
            return pullRuns == 0 ? Double.NaN : 100.0 * lateRuns / pullRuns;
        }

        @Override
        public String toString() {
            final StringBuilder text = new StringBuilder().append(runs).append(runs == 1 ? " run" : " runs");
            if (supplies > 0) {
                text.append(String.format(Locale.ROOT, " | supply %.1fs", supplyAverage()));
            }
            if (aloneRuns > 0) {
                text.append(String.format(Locale.ROOT, " | pull %.1fM", pullAverage()));
            }
            if (pullRuns > 0) {
                text.append(" | late ").append(Math.round(latePercent())).append('%');
            }
            return text.append(" | Last Breath x").append(lastBreathShots).toString();
        }
    }

    /** Better or worse than everyone's average, best first; NEW with too few runs to tell. */
    public enum Rating {
        GOOD, OK, SLOW, NEW
    }

    static final int RATED_RUNS = 5;
    /** Closer to the average than this is neither good nor bad. */
    private static final double SUPPLY_SECONDS = 0.5;
    private static final double LATE_PERCENT = 5;

    private final JsonFile<Map<String, Totals>> file;
    private final Map<String, Totals> players = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);

    public PlayerHistory(final Path path) {
        file = new JsonFile<>(path, new TypeToken<>() { });
        players.putAll(file.load(Map.of()));
    }

    public void add(final RunReport report) {
        final Map<String, Double> late = report.late();
        report.players().forEach((name, player) -> {
            final Totals totals = players.computeIfAbsent(name, key -> new Totals());
            totals.runs++;
            totals.supplies += player.supplies.size();
            totals.supplySeconds += player.supplies.stream().mapToDouble(Double::doubleValue).sum();
            totals.lastBreathShots += player.lastBreath;
            if (!Double.isNaN(player.firstPull)) {
                totals.pullRuns++;
                totals.aloneRuns += player.alone > 0 ? 1 : 0;
                totals.aloneMillions += player.alone;
                totals.lateRuns += late.containsKey(name) ? 1 : 0;
            }
        });
        file.save(players);
    }

    public Totals get(final String name) {
        return players.get(name);
    }

    public Collection<Map.Entry<String, Totals>> all() {
        return Collections.unmodifiableSet(players.entrySet());
    }

    /** The players with the most runs, most first. */
    public List<Map.Entry<String, Totals>> top(final int limit) {
        return players.entrySet().stream()
                .sorted(Comparator.comparingInt((Map.Entry<String, Totals> entry) -> entry.getValue().runs).reversed())
                .limit(limit).toList();
    }

    /** How often everyone together is late, or not a number. */
    public double latePercent() {
        final int pulls = players.values().stream().mapToInt(totals -> totals.pullRuns).sum();
        return pulls == 0 ? Double.NaN
                : 100.0 * players.values().stream().mapToInt(totals -> totals.lateRuns).sum() / pulls;
    }

    /** 1 for faster supplies than the average, -1 for slower ones, 0 for about the same or unknown. */
    public int supplySide(final Totals totals) {
        return side(supplyAverage() - totals.supplyAverage(), SUPPLY_SECONDS);
    }

    /** 1 for less often late than the average, -1 for more often, 0 for about the same or unknown. */
    public int lateSide(final Totals totals) {
        return side(latePercent() - totals.latePercent(), LATE_PERCENT);
    }

    private static int side(final double better, final double least) {
        return better >= least ? 1 : better <= -least ? -1 : 0;
    }

    public Rating rating(final Totals totals) {
        if (totals.runs < RATED_RUNS) {
            return Rating.NEW;
        }
        final int sides = supplySide(totals) + lateSide(totals);
        return sides > 0 ? Rating.GOOD : sides < 0 ? Rating.SLOW : Rating.OK;
    }

    /** Average supply time of everyone together, or not a number. */
    public double supplyAverage() {
        final int supplies = players.values().stream().mapToInt(totals -> totals.supplies).sum();
        return supplies == 0 ? Double.NaN
                : players.values().stream().mapToDouble(totals -> totals.supplySeconds).sum() / supplies;
    }
}
