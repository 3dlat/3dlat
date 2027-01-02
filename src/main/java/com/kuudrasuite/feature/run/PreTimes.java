package com.kuudrasuite.feature.run;

import com.google.gson.reflect.TypeToken;
import com.kuudrasuite.util.JsonFile;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** How long the user needed for the first supply from each pre spot, oldest first. */
public final class PreTimes {
    public static final int RECENT = 10;

    private final JsonFile<Map<PreSpot, List<Double>>> file;
    private final Map<PreSpot, List<Double>> times = new EnumMap<>(PreSpot.class);

    public PreTimes(final Path path) {
        file = new JsonFile<>(path, new TypeToken<>() { });
        file.load(Map.of()).forEach((spot, seconds) -> {
            // The name of a spot that is not known is read as null.
            if (spot != null) {
                times.put(spot, new ArrayList<>(seconds));
            }
        });
    }

    public void add(final PreSpot spot, final double seconds) {
        times.computeIfAbsent(spot, key -> new ArrayList<>()).add(seconds);
        file.save(times);
    }

    public List<Double> all(final PreSpot spot) {
        return times.getOrDefault(spot, List.of());
    }

    /** The last times, at most as many as asked for. */
    public List<Double> latest(final PreSpot spot, final int count) {
        final List<Double> all = all(spot);
        return all.subList(Math.max(0, all.size() - count), all.size());
    }

    /** Not a number without any times, like the others below. */
    public double average(final PreSpot spot) {
        return average(all(spot));
    }

    public double recent(final PreSpot spot) {
        return average(latest(spot, RECENT));
    }

    public double best(final PreSpot spot) {
        return all(spot).stream().mapToDouble(Double::doubleValue).min().orElse(Double.NaN);
    }

    private static double average(final List<Double> seconds) {
        return seconds.stream().mapToDouble(Double::doubleValue).average().orElse(Double.NaN);
    }
}
