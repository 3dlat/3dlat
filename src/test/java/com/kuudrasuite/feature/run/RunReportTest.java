package com.kuudrasuite.feature.run;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RunReportTest {
    /** Lines in the format of a real run, with made-up names. */
    private static RunReport run() {
        final RunReport report = new RunReport();
        report.chat("[IQ] Ann recovered a supply in 14.93s (1/6)", 99);
        report.chat("[MVP+] Ann recovered one of Elle's supplies! (1/6)", 99);
        report.chat("[MVP+] Bob recovered one of Elle's supplies! (2/6)", 17.5);
        report.chat("[IQ] Bob recovered a supply in 21.44s (3/6)", 99);
        report.chat("Party > [MVP] Eve: [IQ] Eve recovered a supply in 1.00s (4/6)", 99);
        report.lastBreath("Cat");
        report.lastBreath("Cat");
        report.lastBreath("Bob");
        report.chat("[IQ] Ann pulled for 74.56M damage at 1.77s.", 99);
        report.chat("[IQ] Bob, Cat and Someone pulled for 90.00M damage at 2.10s.", 99);
        report.chat("[IQ] Dan pulled for 44.05M damage at 2.53s.", 99);
        report.chat("[IQ] Ann and Cat pulled for 20.00M damage at 4.07s.", 99);
        return report;
    }

    @Test
    void highlightsAndMvp() {
        assertEquals("Fastest supply Ann 14.9s | Best pull Ann 74.6M | Last Breath Cat x2", run().highlights());
        assertEquals("Ann", run().mvp());
        assertEquals(4, run().players().size());
    }

    @Test
    void cardDetails() {
        assertEquals(java.util.List.of("supply", "pull"), run().reasons("Ann"));
        assertEquals(java.util.List.of("LB"), run().reasons("Cat"));
        assertEquals(new RunReport.Highlight("Most supplies", "Bob", "x2"), run().mostSupplies());
        assertEquals(new RunReport.Highlight("Last Breath", "Bob, Cat", "x3"), run().shooters());
        assertEquals(new RunReport.Highlight("You", "Supply 17.5s", "90.0M by 3"), run().own("Bob"));
        assertEquals(new RunReport.Highlight("You", "No supply", "44.1M"), run().own("Dan"));
        assertNull(run().own("Eve"));
        assertNull(new RunReport().shooters());
        assertNull(new RunReport().mostSupplies());
    }

    @Test
    void aSharedPullBelongsToAllOfThem() {
        final RunReport report = new RunReport();
        report.chat("[IQ] Ann and Bob pulled for 130.20M damage at 1.77s.", 99);
        report.chat("[IQ] Cat pulled for 60.00M damage at 2.10s.", 99);
        assertEquals("Best pull Ann, Bob 130.2M by 2", report.highlights());
        assertEquals(java.util.List.of("pull"), report.reasons("Bob"));
        assertEquals(java.util.List.of(), report.reasons("Cat"));
        report.lastBreath("Bob");
        assertEquals("Bob", report.mvp());
    }

    @Test
    void onlyClearlyLaterFirstPullsAreLate() {
        assertEquals(java.util.Set.of("Dan"), run().late().keySet());
        assertEquals(0.76, run().late().get("Dan"), 0.001);
    }

    @Test
    void nothingHappened() {
        assertNull(new RunReport().mvp());
        assertEquals("", new RunReport().highlights());
        assertTrue(new RunReport().late().isEmpty());
    }

    @Test
    void historyIsKeptBetweenStarts(@TempDir final Path folder) {
        final Path file = folder.resolve("sub/players.json");
        final PlayerHistory history = new PlayerHistory(file);
        history.add(run());
        history.add(run());
        assertEquals("2 runs | supply 19.5s | late 0% | Last Breath x2",
                new PlayerHistory(file).get("bob").toString());
        assertEquals("2 runs | pull 44.1M | late 100% | Last Breath x0", history.get("Dan").toString());
        assertEquals(3, history.top(3).size());
    }

    @Test
    void ratesPlayersAgainstTheAverage(@TempDir final Path folder) {
        final PlayerHistory history = new PlayerHistory(folder.resolve("players.json"));
        history.add(run());
        assertEquals(PlayerHistory.Rating.NEW, history.rating(history.get("Ann")));
        for (int i = 1; i < PlayerHistory.RATED_RUNS; i++) {
            history.add(run());
        }
        // Supplies take 18.0 s on average, and 25% of the first pulls are late.
        assertEquals(PlayerHistory.Rating.GOOD, history.rating(history.get("Ann")));
        assertEquals(PlayerHistory.Rating.OK, history.rating(history.get("Bob")), "slow supplies, never late");
        assertEquals(PlayerHistory.Rating.SLOW, history.rating(history.get("Dan")), "always late");
    }

    @Test
    void aDamagedFileIsNotOverwritten(@TempDir final Path folder) throws IOException {
        final Path file = folder.resolve("players.json");
        Files.writeString(file, "{broken");
        new PlayerHistory(file).add(run());
        assertEquals("{broken", Files.readString(file));
    }
}
