package com.kuudrasuite.tracker;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GrabReachTest {
    @Test
    void learnsFromHitsAndKeepsThem(@TempDir final Path folder) {
        final Path file = folder.resolve("tentacle.json");
        final GrabReach reach = new GrabReach(file);
        assertEquals(28, reach.blocks());
        reach.add(Double.NaN, 100, 70, 100);
        reach.add(60, 100, 70, 100);
        assertEquals(0, reach.measuredHits());
        for (int i = 0; i < 8; i++) {
            reach.add(4, 0, 70, 0);
        }
        reach.add(9.5, 0, 70, 0);
        assertEquals(28, reach.blocks(), "still the start value");
        reach.add(40, 0, 70, 0);
        assertEquals(10.5, new GrabReach(file).blocks(), "without the one odd hit");
    }

    @Test
    void remembersTheSpotOfAHit(@TempDir final Path folder) {
        final GrabReach reach = new GrabReach(folder.resolve("tentacle.json"));
        reach.add(Double.NaN, -100.5, 78, -80.5);
        assertTrue(reach.wasHitAt(-101.5, 79, -81));
        assertFalse(reach.wasHitAt(-104, 78, -80.5));
        assertFalse(reach.wasHitAt(-100.5, 90, -80.5));
        reach.forget();
        assertFalse(reach.wasHitAt(-100.5, 78, -80.5));
    }
}
