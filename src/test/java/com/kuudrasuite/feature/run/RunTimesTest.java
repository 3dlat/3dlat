package com.kuudrasuite.feature.run;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.kuudrasuite.tracker.KuudraPhase;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RunTimesTest {
    private static final int TIER = 5;

    private static Map<KuudraPhase, Double> times(final double supplies, final double build, final double stun,
                                                  final double last) {
        return new EnumMap<>(Map.of(KuudraPhase.SUPPLIES, supplies, KuudraPhase.BUILD, build,
                KuudraPhase.STUN_DPS, stun, KuudraPhase.FINAL, last));
    }

    @Test
    void comparesWithEarlierRunsAlsoAfterARestart(@TempDir final Path folder) {
        final Path file = folder.resolve("bests.json");
        final BestTimes first = new BestTimes(file);
        assertNull(first.biggestLoss(TIER, times(28, 17, 8, 9)));
        assertTrue(Double.isNaN(first.behind(TIER, times(28, 17, 8, 9))));
        assertFalse(first.add(TIER, times(28, 17, 8, 9)), "the first run is no record");
        assertTrue(first.add(TIER, times(24, 18, 8, 9)));

        final BestTimes later = new BestTimes(file);
        assertFalse(later.add(TIER, times(30, 15, 8, 9)));
        final BestTimes.Loss loss = later.biggestLoss(TIER, times(32.5, 15.5, 8, 9));
        assertEquals(KuudraPhase.SUPPLIES, loss.phase());
        assertEquals(8.5, loss.seconds(), 0.001);
        assertNull(later.biggestLoss(TIER, times(24.9, 15.9, 8, 9)), "small losses are not mentioned");
        assertEquals(-2, later.behind(TIER, Map.of(KuudraPhase.SUPPLIES, 22.0)), 0.001);
        assertEquals(-2, later.behind(TIER, Map.of(KuudraPhase.SUPPLIES, 22.0), KuudraPhase.BUILD, 10), 0.001, "not over yet");
        assertEquals(1, later.behind(TIER, Map.of(KuudraPhase.SUPPLIES, 22.0), KuudraPhase.BUILD, 21), 0.001);
        assertTrue(Double.isNaN(later.behind(4, times(1, 1, 1, 1))), "tiers are separate");
    }

    @Test
    void sessionNumbers() {
        final Session session = new Session();
        assertTrue(session.isEmpty());
        session.start(0);
        session.won(60, 60_000);
        assertEquals("-", session.perHour());
        session.start(70_000);
        session.won(80, 150_000);
        session.failed(200_000);
        session.won(70, 360_000);
        assertEquals("3 (1 failed)", session.runs());
        assertEquals("70.0s", session.average());
        assertEquals("60.0s", session.best());
        assertEquals("30", session.perHour());
        session.start(360_000 + Session.BREAK_MILLIS + 1);
        assertTrue(session.isEmpty());
    }

    @Test
    void mvpStreak() {
        final Session session = new Session();
        assertEquals(1, session.mvp("a"));
        assertEquals(2, session.mvp("a"));
        assertEquals(1, session.mvp("b"));
        assertEquals(1, session.mvp("a"));
    }
}
