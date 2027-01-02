package com.kuudrasuite.feature.run;

import com.google.gson.reflect.TypeToken;
import com.kuudrasuite.tracker.KuudraPhase;
import com.kuudrasuite.util.JsonFile;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

/** The best run and the best time of each phase, separately for every tier. */
public final class BestTimes {
    /** A phase that is off its best by less than this is not worth mentioning. */
    static final double MIN_LOSS_SECONDS = 1;

    private static final class Tier {
        /** Phase lengths of the fastest whole run. */
        Map<KuudraPhase, Double> run = new EnumMap<>(KuudraPhase.class);
        /** Fastest length of each phase in any won run. */
        Map<KuudraPhase, Double> phases = new EnumMap<>(KuudraPhase.class);
    }

    /** The phase that cost the most compared to its best time. */
    public record Loss(KuudraPhase phase, double seconds) {
    }

    private final JsonFile<Map<Integer, Tier>> file;
    private final Map<Integer, Tier> tiers;

    public BestTimes(final Path path) {
        file = new JsonFile<>(path, new TypeToken<>() { });
        tiers = file.load(new HashMap<>());
    }

    public static double total(final Map<KuudraPhase, Double> times) {
        return times.values().stream().mapToDouble(Double::doubleValue).sum();
    }

    /** Null when no phase was clearly slower than its best so far. */
    public Loss biggestLoss(final int tier, final Map<KuudraPhase, Double> times) {
        final Tier best = tiers.getOrDefault(tier, new Tier());
        Loss biggest = null;
        for (final Map.Entry<KuudraPhase, Double> entry : times.entrySet()) {
            final double loss = entry.getValue() - best.phases.getOrDefault(entry.getKey(), entry.getValue());
            if (loss >= MIN_LOSS_SECONDS && (biggest == null || loss > biggest.seconds)) {
                biggest = new Loss(entry.getKey(), loss);
            }
        }
        return biggest;
    }

    /** Seconds behind the best run after the given phases, negative when ahead, or not a number without one. */
    public double behind(final int tier, final Map<KuudraPhase, Double> times) {
        final Tier best = tiers.getOrDefault(tier, new Tier());
        double behind = 0;
        for (final Map.Entry<KuudraPhase, Double> entry : times.entrySet()) {
            behind += entry.getValue() - best.run.getOrDefault(entry.getKey(), Double.NaN);
        }
        return behind;
    }

    /** The same while a phase is still running: its time counts once it is over that of the best run. */
    public double behind(final int tier, final Map<KuudraPhase, Double> done, final KuudraPhase phase,
                         final double seconds) {
        return behind(tier, done) + Math.max(0, seconds - tiers.getOrDefault(tier, new Tier()).run
                .getOrDefault(phase, Double.NaN));
    }

    /** Adds a won run and returns whether it beat an earlier best run. */
    public boolean add(final int tier, final Map<KuudraPhase, Double> times) {
        final Tier best = tiers.computeIfAbsent(tier, key -> new Tier());
        final boolean first = best.run.isEmpty();
        final boolean faster = first || total(times) < total(best.run);
        if (faster) {
            best.run = new EnumMap<>(times);
        }
        times.forEach((phase, seconds) -> best.phases.merge(phase, seconds, Math::min));
        file.save(tiers);
        return faster && !first;
    }
}
