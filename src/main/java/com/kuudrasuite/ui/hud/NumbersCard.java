package com.kuudrasuite.ui.hud;

import com.kuudrasuite.ui.Draw;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** A title with a few labelled numbers under it. */
public final class NumbersCard extends HudCard<List<NumbersCard.Line>> {
    private static final int WIDTH = 122;
    private static final int ROW = 11;

    /** One number with its label. */
    public record Line(String label, String value, int color) {
        public Line(final String label, final String value) {
            this(label, value, Draw.TEXT);
        }
    }

    private final String title;
    private final Supplier<List<Line>> lines;
    private final List<Line> sample;

    /** The lines may be null to hide the card; the sample is shown in the editor. */
    public NumbersCard(final String id, final String title, final float x, final float y,
                       final Supplier<List<Line>> lines, final List<Line> sample) {
        super(id, WIDTH, x, y);
        this.title = title;
        this.lines = lines;
        this.sample = sample;
    }

    @Override
    protected List<Line> current() {
        return lines.get();
    }

    @Override
    protected List<Line> sample() {
        return sample;
    }

    @Override
    protected int height(final List<Line> state) {
        return 22 + state.size() * ROW;
    }

    @Override
    protected void content(final GuiGraphicsExtractor graphics, final Font font, final List<Line> state,
                           final float opacity) {
        Draw.gradientText(graphics, font, title, 9, 6, opacity);
        int y = 19;
        for (final Line line : state) {
            graphics.text(font, line.label(), 9, y, Draw.fade(Draw.MUTED, opacity), false);
            Draw.textRight(graphics, font, line.value(), WIDTH - 7, y, Draw.fade(line.color(), opacity));
            y += ROW;
        }
    }
}
