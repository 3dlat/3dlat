package com.kuudrasuite.ui.hud;

import com.google.gson.reflect.TypeToken;
import com.kuudrasuite.util.JsonFile;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;

/** Where the player put the cards. */
public final class HudLayout {
    static final float MIN_SCALE = 0.5F;
    static final float MAX_SCALE = 2F;

    private static final JsonFile<Map<String, Place>> FILE = new JsonFile<>(FabricLoader.getInstance().getConfigDir()
            .resolve("kuudrasuite").resolve("hud.json"), new TypeToken<>() { });
    private static final Map<String, Place> PLACES = FILE.load(new HashMap<>());

    /**
     * A position from 0 (left, top) to 1 (right, bottom) of the space the card leaves free, so that a card
     * at an edge stays there in every window size.
     */
    public record Place(float x, float y, float scale) {
        public Place {
            x = Math.clamp(x, 0F, 1F);
            y = Math.clamp(y, 0F, 1F);
            scale = Math.clamp(scale, MIN_SCALE, MAX_SCALE);
        }

        static Place at(final float left, final float top, final float scale, final int screenWidth,
                        final int screenHeight, final int width, final int height) {
            return new Place(left / Math.max(1F, screenWidth - width * scale),
                    top / Math.max(1F, screenHeight - height * scale), scale);
        }

        float left(final int screenWidth, final int width) {
            return x * Math.max(0F, screenWidth - width * scale);
        }

        float top(final int screenHeight, final int height) {
            return y * Math.max(0F, screenHeight - height * scale);
        }
    }

    private HudLayout() {
    }

    public static Place get(final HudCard<?> card) {
        return PLACES.getOrDefault(card.id(), card.standardPlace());
    }

    static void set(final HudCard<?> card, final Place place) {
        PLACES.put(card.id(), place);
    }

    static void reset(final HudCard<?> card) {
        PLACES.remove(card.id());
    }

    static void save() {
        FILE.save(PLACES);
    }
}
