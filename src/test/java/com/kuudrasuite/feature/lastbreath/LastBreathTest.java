package com.kuudrasuite.feature.lastbreath;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.kuudrasuite.tracker.KuudraPhase;
import org.junit.jupiter.api.Test;

class LastBreathTest {
    private static final String REFUSED = "Woah slow down, you're doing that too fast!";

    /** Runs ticks up to and including the last, and lists every event as tick:event. */
    private static String events(final RunShots run, final int from, final int to) {
        final StringBuilder events = new StringBuilder();
        for (int tick = from; tick <= to; tick++) {
            final RunShots.Event event = run.tick(tick);
            if (event != RunShots.Event.NONE) {
                events.append(tick).append(':').append(event).append(' ');
            }
        }
        return events.toString().trim();
    }

    @Test
    void reportsOnceWhenNobodyShot() {
        final RunShots run = new RunShots();
        run.phase(KuudraPhase.WAITING, 0);
        run.shot("before the run", 50);
        run.phase(KuudraPhase.SUPPLIES, 100);
        assertEquals("", events(run, 101, 500));
        run.phase(KuudraPhase.BUILD, 500);
        assertEquals("560:MISSING", events(run, 501, 2000));
    }

    /** Joining when the supplies are already done says nothing about who shot before that. */
    @Test
    void staysQuietWhenTheStartWasNotSeen() {
        final RunShots run = new RunShots();
        run.phase(KuudraPhase.WAITING, 0);
        run.phase(KuudraPhase.BUILD, 100);
        assertEquals("", events(run, 101, 2000));
    }

    @Test
    void reportsAllShotsAroundTheLastSupply() {
        final RunShots run = new RunShots();
        run.phase(KuudraPhase.SUPPLIES, 0);
        run.shot("a", 490);
        run.shot("a", 490);
        run.phase(KuudraPhase.BUILD, 530);
        assertEquals("", events(run, 1, 560));
        run.shot("b", 560);
        run.shot("a", 585);
        assertEquals("625:USED", events(run, 561, 2000));
        assertEquals("a x2, b x1", run.summary());
        run.phase(KuudraPhase.ENDED, 2000);
        run.phase(KuudraPhase.SUPPLIES, 2100);
        run.phase(KuudraPhase.BUILD, 2500);
        assertEquals("2560:MISSING", events(run, 2101, 4000));
    }

    @Test
    void partyMessageIsRepeatedOnlyWhenRefused() {
        final PartyMessage party = new PartyMessage();
        party.set("No Last Breath!", 10);
        assertEquals("No Last Breath!", party.due(10));
        assertNull(party.due(11));
        party.message(REFUSED, 12);
        assertNull(party.due(51));
        assertEquals("No Last Breath!", party.due(52));
        party.message("Party > [MVP++] me: No Last Breath!", 53);
        party.message(REFUSED, 54);
        assertNull(party.due(500));
    }

    /** Without a party the message never arrives; a refusal of a later message must not bring it back. */
    @Test
    void lateRefusalDoesNotRepeatAnOldMessage() {
        final PartyMessage party = new PartyMessage();
        party.set("No Last Breath!", 10);
        assertEquals("No Last Breath!", party.due(10));
        party.message(REFUSED, 1000);
        assertNull(party.due(2000));
    }

    @Test
    void shotCountStartsOverAfterAPause() {
        final ShotLog log = new ShotLog();
        log.add("a", 10);
        log.add("a", 10);
        log.add("a", 30);
        assertEquals(2, log.current(30).get("a"));
        assertEquals(0, log.current(31 + ShotLog.PAUSE_TICKS).size());
        assertEquals(1, log.totals().size(), "the run's total survives a pause");
        log.newRun();
        assertEquals(0, log.totals().size());
    }
}
