package com.kuudrasuite.ui.hud;

import com.kuudrasuite.ui.Draw;
import java.util.function.BooleanSupplier;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** A warning while a tentacle can grab the player. */
public final class TentacleCard extends HudCard<String> {
    private static final int WIDTH = 86;
    private static final int HEIGHT = 20;
    private static final int RED = 0xFFD93A3A;
    private static final String TEXT = "TENTACLE!";

    private final BooleanSupplier danger;

    public TentacleCard(final BooleanSupplier danger) {
        super("tentacle", WIDTH, 0.5F, 0.72F);
        this.danger = danger;
    }

    @Override
    protected String current() {
        return danger.getAsBoolean() ? TEXT : null;
    }

    @Override
    protected String sample() {
        return TEXT;
    }

    @Override
    protected int height(final String text) {
        return HEIGHT;
    }

    @Override
    protected void content(final GuiGraphicsExtractor graphics, final Font font, final String text,
                           final float opacity) {
        Draw.rounded(graphics, 0, 0, WIDTH, HEIGHT, 5, Draw.fade(RED, opacity),
                Draw.fade(Draw.mix(RED, 0xFF000000, 0.3F), opacity));
        graphics.text(font, text, (WIDTH - font.width(text)) / 2, 6, Draw.fade(0xFFFFFFFF, opacity), true);
    }
}
