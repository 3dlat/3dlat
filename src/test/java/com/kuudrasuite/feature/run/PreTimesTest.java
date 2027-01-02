package com.kuudrasuite.feature.run;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PreTimesTest {
    @Test
    void keepsEverySpotApart(@TempDir final Path folder) {
        final Path file = folder.resolve("pres.json");
        final PreTimes times = new PreTimes(file);
        assertTrue(Double.isNaN(times.average(PreSpot.X)));
        assertTrue(Double.isNaN(times.best(PreSpot.X)));
        times.add(PreSpot.X, 40);
        for (int i = 0; i < PreTimes.RECENT; i++) {
            times.add(PreSpot.X, 18);
        }
        times.add(PreSpot.EQUALS, 14.5);
        final PreTimes later = new PreTimes(file);
        assertEquals(20, later.average(PreSpot.X), 0.001);
        assertEquals(18, later.recent(PreSpot.X));
        assertEquals(18, later.best(PreSpot.X));
        assertEquals(List.of(14.5), later.latest(PreSpot.EQUALS, 20));
    }

    @Test
    void ignoresAnUnknownSpot(@TempDir final Path folder) throws IOException {
        final Path file = Files.writeString(folder.resolve("pres.json"), "{\"SHOP\": [1.0], \"SLASH\": [15.0]}");
        assertEquals(15, new PreTimes(file).best(PreSpot.SLASH));
    }

    @Test
    void findsTheSpot() {
        assertEquals(PreSpot.EQUALS, PreSpot.at(new Vec3(-68, 78, -90)));
        assertEquals(PreSpot.X, PreSpot.at(new Vec3(-130, 78, -135)));
        assertNull(PreSpot.at(new Vec3(-100, 78, -105)), "the middle of the platform");
    }
}
