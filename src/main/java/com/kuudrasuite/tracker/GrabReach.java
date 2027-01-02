package com.kuudrasuite.tracker;

import com.google.gson.reflect.TypeToken;
import com.kuudrasuite.util.JsonFile;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Learns from the tentacle hits the player really took: how far a tentacle reaches, and which spots are not as
 * safe as they look. Until there are enough hits the reach covers the farthest hit known from real runs.
 */
public final class GrabReach {
    /** The farthest hit logged on Hypixel came from 27.2 blocks; IQ's default of 8 was far too short. */
    static final double START = 28;
    static final int HITS_NEEDED = 10;
    /** One odd hit in ten must not turn everything red. */
    private static final double SHARE = 0.9;
    /** Room for the hit that would have been a little farther away. */
    static final double MARGIN = 1;
    /** Farther away the hit came from a tentacle that was not seen. */
    static final double FARTHEST = 45;
    /** The spot of a hit counts this far around it. */
    static final double SPOT_RADIUS = 2;
    static final double SPOT_HEIGHT = 3;
    private static final double UNSEEN = -1;

    /** Where the player stood, and how far away the tentacle was or {@link #UNSEEN}. */
    private record Hit(double distance, double x, double y, double z) {
    }

    private final JsonFile<List<Hit>> file;
    private final List<Hit> hits;

    public GrabReach(final Path path) {
        file = new JsonFile<>(path, new TypeToken<>() { });
        hits = file.load(new ArrayList<>());
    }

    /** The distance is not a number when no tentacle was in sight; the spot is kept all the same. */
    public void add(final double distance, final double x, final double y, final double z) {
        hits.add(new Hit(distance <= FARTHEST ? distance : UNSEEN, x, y, z));
        file.save(hits);
    }

    public void forget() {
        hits.clear();
        file.save(hits);
    }

    /** Only hits with a known distance count for the measurement. */
    public int measuredHits() {
        return (int) hits.stream().filter(hit -> hit.distance >= 0).count();
    }

    /** The distance of the latest hit. */
    public double last() {
        return hits.getLast().distance;
    }

    public double blocks() {
        final double[] sorted = hits.stream().mapToDouble(Hit::distance).filter(at -> at >= 0).sorted().toArray();
        return sorted.length < HITS_NEEDED ? START : sorted[(int) Math.ceil(SHARE * sorted.length) - 1] + MARGIN;
    }

    /** Whether a tentacle has already hit the player here. The map is the same in every run. */
    public boolean wasHitAt(final double x, final double y, final double z) {
        return hits.stream().anyMatch(hit -> Math.hypot(hit.x - x, hit.z - z) <= SPOT_RADIUS
                && Math.abs(hit.y - y) <= SPOT_HEIGHT);
    }
}
