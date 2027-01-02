package com.kuudrasuite.ui.hud;

import com.kuudrasuite.ui.Draw;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Supplier;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Who shot Last Breath, and how often. */
public final class LastBreathCard extends HudCard<Map<String, Integer>> {
    private static final int WIDTH = 112;
    private static final int ROW = 13;

    private final Supplier<Map<String, Integer>> shots;

    /** The supplier gives null to hide the card. */
    public LastBreathCard(final Supplier<Map<String, Integer>> shots) {
        super("last_breath", WIDTH, 0.01F, 0.38F);
        this.shots = shots;
    }

    @Override
    protected Map<String, Integer> current() {
        return shots.get();
    }

    @Override
    protected Map<String, Integer> sample() {
        return new TreeMap<>(Map.of("Alex", 3, "Steve", 0));
    }

    @Override
    protected int height(final Map<String, Integer> state) {
        return 21 + state.size() * ROW;
    }

    @Override
    protected void content(final GuiGraphicsExtractor graphics, final Font font, final Map<String, Integer> state,
                           final float opacity) {
        Draw.gradientText(graphics, font, "LAST BREATH", 9, 6, opacity);
        int y = 18;
        for (final Map.Entry<String, Integer> entry : state.entrySet()) {
            Draw.face(graphics, font, Draw.skin(entry.getKey()), entry.getKey(), 9, y, 9, opacity);
            final String count = "x" + entry.getValue();
            graphics.text(font, font.plainSubstrByWidth(entry.getKey(), WIDTH - 33 - font.width(count)), 22, y + 1,
                    Draw.fade(Draw.TEXT, opacity), false);
            Draw.textRight(graphics, font, count, WIDTH - 7, y + 1,
                    Draw.fade(entry.getValue() > 0 ? Draw.theme().main() : Draw.MUTED, opacity));
            y += ROW;
        }
    }
}
