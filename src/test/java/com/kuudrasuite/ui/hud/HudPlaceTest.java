package com.kuudrasuite.ui.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.reflect.TypeToken;
import com.kuudrasuite.util.JsonFile;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class HudPlaceTest {
    @Test
    void placesSurviveARestart(@TempDir final Path folder) {
        final Path file = folder.resolve("hud.json");
        final Map<String, HudLayout.Place> places = Map.of("run", new HudLayout.Place(0.25F, 0.5F, 1.5F));
        new JsonFile<Map<String, HudLayout.Place>>(file, new TypeToken<>() { }).save(places);
        assertEquals(places, new JsonFile<Map<String, HudLayout.Place>>(file, new TypeToken<>() { }).load(Map.of()));
    }

    @Test
    void cardsStayOnTheScreen() {
        final HudLayout.Place place = HudLayout.Place.at(5000, -50, 1, 854, 480, 200, 80);
        assertEquals(654, place.left(854, 200), 0.01);
        assertEquals(0, place.top(480, 80), 0.01);
        assertEquals(1720, place.left(1920, 200), 0.01);
    }
}
