package com.kuudrasuite.feature.run;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PullStatsTest {
    @Test
    void countsOnlyOwnPulls(@TempDir final Path folder) {
        final Path file = folder.resolve("pulls.json");
        final PullStats stats = new PullStats(file, () -> "3dlat");
        final long start = Session.BREAK_MILLIS * 10;
        stats.onChat("[IQ] Ann pulled for 77.18M damage at 1.79s.", start);
        stats.onChat("Party > 3dlat: [IQ] 3dlat pulled for 900.00M damage at 1.00s.", start);
        assertTrue(stats.isEmpty());
        assertEquals("-", stats.allTime());

        stats.onChat("[IQ] 3dlat pulled for 54.54M damage at 2.56s.", start);
        assertEquals("54.5M", stats.last());
        stats.onChat("[IQ] 3dlat and Ann pulled for 130.20M damage at 2.29s.", start + 1);
        assertEquals("130.2M by 2", stats.last());
        assertEquals("54.5M", stats.average(), "without the shared one");
        assertEquals("54.5M", stats.best());
        assertEquals("2", stats.pulls());

        final PullStats later = new PullStats(file, () -> "3dlat");
        assertTrue(later.isEmpty());
        assertEquals("54.5M", later.allTime());
        later.onChat("[IQ] 3dlat pulled for 40.00M damage at 2.00s.", start * 2);
        assertEquals("40.0M", later.average());
        assertEquals("47.3M", later.allTime());
    }
}
