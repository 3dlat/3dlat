package com.kuudrasuite.feature.run;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.kuudrasuite.tracker.KuudraPhase;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RunLogTest {
    private static RunLog.Entry run(final boolean won, final double supplies, final double build) {
        return new RunLog.Entry(1, 5, won, Map.of(KuudraPhase.SUPPLIES, supplies, KuudraPhase.BUILD, build),
                List.of("Ann"), won ? "Ann" : null);
    }

    @Test
    void findsWhereTimeIsLostAlsoAfterARestart(@TempDir final Path folder) {
        final Path file = folder.resolve("runs.json");
        final RunLog log = new RunLog(file);
        assertTrue(Double.isNaN(log.average()));
        assertNull(log.usualLoss());
        log.add(run(true, 24, 18));
        assertNull(log.loss(log.all().getFirst()), "nothing to compare with");
        log.add(run(true, 34, 15));
        log.add(run(false, 10, 5));

        final RunLog later = new RunLog(file);
        assertEquals(3, later.all().size());
        assertEquals("Ann", later.all().get(1).mvp());
        assertEquals(45.5, later.average(), 0.001, "without the lost run");
        assertEquals(new BestTimes.Loss(KuudraPhase.SUPPLIES, 10), later.loss(later.all().get(1)));
        assertEquals(new BestTimes.Loss(KuudraPhase.BUILD, 3), later.loss(later.all().get(2)));
        assertEquals(new BestTimes.Loss(KuudraPhase.SUPPLIES, 5), later.usualLoss());
    }

    @Test
    void expectsTheUsualRest(@TempDir final Path folder) {
        final RunLog log = new RunLog(folder.resolve("runs.json"));
        final Map<KuudraPhase, Double> times = Map.of(KuudraPhase.SUPPLIES, 20.0, KuudraPhase.BUILD, 15.0,
                KuudraPhase.STUN_DPS, 10.0, KuudraPhase.FINAL, 5.0);
        for (int i = 0; i < RunLog.ENOUGH; i++) {
            assertTrue(Double.isNaN(log.expected(5, Map.of(), KuudraPhase.SUPPLIES, 3)), "too few");
            log.add(new RunLog.Entry(1, 5, true, times, List.of(), null));
        }
        assertEquals(50, log.expected(5, Map.of(), KuudraPhase.SUPPLIES, 3), 0.001);
        assertEquals(52, log.expected(5, Map.of(KuudraPhase.SUPPLIES, 18.0), KuudraPhase.BUILD, 19), 0.001);
        assertTrue(Double.isNaN(log.expected(4, Map.of(), KuudraPhase.SUPPLIES, 3)), "another tier");
    }

    @Test
    void comparesRunsWithAndWithoutAPlayer(@TempDir final Path folder) {
        final RunLog log = new RunLog(folder.resolve("runs.json"));
        assertNull(log.with("Ann"));
        for (int i = 0; i < RunLog.ENOUGH; i++) {
            assertNull(log.with("Ann"), "too few");
            log.add(run(true, 30, 20));
        }
        log.add(run(false, 1, 1));
        assertEquals(50, log.with("Ann").average());
        assertTrue(Double.isNaN(log.with("Ann").faster()));
        for (int i = 0; i < RunLog.ENOUGH; i++) {
            log.add(new RunLog.Entry(1, 5, true, Map.of(KuudraPhase.SUPPLIES, 60.0), List.of("Bob"), null));
        }
        assertEquals(new RunLog.Together(50, 10), log.with("Ann"));
        assertEquals(new RunLog.Together(60, -10), log.with("Bob"));
    }

    @Test
    void forgetsTheOldest(@TempDir final Path folder) {
        final RunLog log = new RunLog(folder.resolve("runs.json"));
        for (int i = 0; i <= RunLog.KEPT; i++) {
            log.add(run(true, i, 1));
        }
        assertEquals(RunLog.KEPT, log.all().size());
        assertEquals(RunLog.KEPT + 1, log.all().getFirst().total());
    }
}
