package com.kuudrasuite.feature.run;

import com.google.gson.reflect.TypeToken;
import com.kuudrasuite.tracker.KuudraPhase;
import com.kuudrasuite.util.JsonFile;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** The latest finished runs, newest first. */
public final class RunLog {
    static final int KEPT = 100;
    /** Fewer wins say nothing about a player. */
    static final int ENOUGH = 3;
    /** The summary looks at this many won runs. */
    public static final int RECENT = 20;

    /** One run; a lost one has no time for the phase it ended in, and no MVP. */
    public record Entry(long at, int tier, boolean won, Map<KuudraPhase, Double> times, List<String> team, String mvp) {
        public double total() {
            return BestTimes.total(times);
        }
    }

    private final JsonFile<List<Entry>> file;
    private final List<Entry> entries;

    public RunLog(final Path path) {
        file = new JsonFile<>(path, new TypeToken<>() { });
        entries = file.load(new ArrayList<>());
    }

    public void add(final Entry entry) {
        entries.addFirst(entry);
        while (entries.size() > KEPT) {
            entries.removeLast();
        }
        file.save(entries);
    }

    public List<Entry> all() {
        return entries;
    }

    /** The phase that lost the most against the fastest one in the log, or null. */
    public BestTimes.Loss loss(final Entry entry) {
        return biggest(losses(entry));
    }

    private Map<KuudraPhase, Double> losses(final Entry entry) {
        final Map<KuudraPhase, Double> losses = new EnumMap<>(KuudraPhase.class);
        entry.times.forEach((phase, seconds) -> losses.put(phase, seconds - entries.stream()
                .filter(other -> other.won && other.tier == entry.tier && other.times.containsKey(phase))
                .mapToDouble(other -> other.times.get(phase)).min().orElse(seconds)));
        return losses;
    }

    private static BestTimes.Loss biggest(final Map<KuudraPhase, Double> losses) {
        return losses.entrySet().stream().filter(entry -> entry.getValue() >= BestTimes.MIN_LOSS_SECONDS)
                .max(Map.Entry.comparingByValue())
                .map(entry -> new BestTimes.Loss(entry.getKey(), entry.getValue())).orElse(null);
    }

    private List<Entry> recentWins() {
        return entries.stream().filter(Entry::won).limit(RECENT).toList();
    }

    /** Average time of the latest wins, or not a number without any. */
    public double average() {
        return average(recentWins());
    }

    /** Average time of the wins with a player, and how much faster they were than those without. */
    public record Together(double average, double faster) {
    }

    /** Null before there are enough wins with this player; the difference is not a number without others. */
    public Together with(final String name) {
        if (entries.isEmpty()) {
            return null;
        }
        // Other tiers take a different time.
        final int tier = entries.getFirst().tier;
        final Map<Boolean, List<Entry>> wins = entries.stream()
                // Without any names the team is unknown.
                .filter(entry -> entry.won && entry.tier == tier && !entry.team.isEmpty())
                .collect(Collectors.partitioningBy(entry -> entry.team.contains(name)));
        final List<Entry> with = wins.get(true);
        if (with.size() < ENOUGH) {
            return null;
        }
        final double average = average(with);
        return new Together(average, wins.get(false).size() < ENOUGH ? Double.NaN
                : average(wins.get(false)) - average);
    }

    /** How long a running run will take if the rest of it goes as usual, or not a number before enough wins. */
    public double expected(final int tier, final Map<KuudraPhase, Double> done, final KuudraPhase phase,
                           final double seconds) {
        final List<Entry> wins = entries.stream().filter(entry -> entry.won && entry.tier == tier).limit(RECENT).toList();
        if (wins.size() < ENOUGH) {
            return Double.NaN;
        }
        double expected = BestTimes.total(done);
        for (final KuudraPhase next : KuudraPhase.values()) {
            if (next.inRun() && next.compareTo(phase) >= 0) {
                final double usual = wins.stream().filter(entry -> entry.times.containsKey(next))
                        .mapToDouble(entry -> entry.times.get(next)).average().orElse(Double.NaN);
                expected += next == phase ? Math.max(seconds, usual) : usual;
            }
        }
        return expected;
    }

    private static double average(final List<Entry> runs) {
        return runs.stream().mapToDouble(Entry::total).average().orElse(Double.NaN);
    }

    /** The phase that costs the most time per run in the latest wins, or null. */
    public BestTimes.Loss usualLoss() {
        return usualLoss(RECENT);
    }

    /** The same for another number of wins. */
    public BestTimes.Loss usualLoss(final int count) {
        final List<Entry> wins = recentWins().stream().limit(count).toList();
        final Map<KuudraPhase, Double> losses = new EnumMap<>(KuudraPhase.class);
        wins.forEach(entry -> losses(entry).forEach((phase, seconds) ->
                losses.merge(phase, seconds / wins.size(), Double::sum)));
        return biggest(losses);
    }
}
