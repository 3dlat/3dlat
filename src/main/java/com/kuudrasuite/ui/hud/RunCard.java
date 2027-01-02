package com.kuudrasuite.ui.hud;

import com.kuudrasuite.ui.Draw;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.PlayerSkin;

/** The result of a won run: MVP, time, highlights, and what cost time. */
public final class RunCard extends HudCard<RunCard.Result> {
    private static final int WIDTH = 210;
    private static final int ROW = 12;
    private static final long SHOW_MILLIS = 8000;

    /** One line; bad ones are about lost time. */
    public record Row(String label, String name, String value, boolean bad) {
    }

    /** Everything on the card. */
    public record Result(String mvp, int streak, String reasons, PlayerSkin skin, String time, boolean newBest,
                         List<Row> rows) {
    }

    private Result result;
    private long until;

    public RunCard() {
        super("run", WIDTH, 0.5F, 0.06F);
    }

    public void show(final String mvp, final int streak, final String reasons, final String time,
                     final boolean newBest, final List<Row> rows) {
        result = new Result(mvp, streak, reasons, Draw.skin(mvp), time, newBest, rows);
        until = Util.getMillis() + SHOW_MILLIS;
    }

    @Override
    protected Result current() {
        return Util.getMillis() < until ? result : null;
    }

    @Override
    protected Result sample() {
        return new Result("Alex", 3, "supply, LB", null, "54.2s", true, List.of(
                new Row("Fastest supply", "Alex", "14.4s", false), new Row("Best pull", "Steve", "74.6M", false),
                new Row("Last Breath", "Alex, Steve", "x3", false), new Row("You", "Supply 17.2s", "54.5M", false),
                new Row("Lost most in", "Supplies", "+4.1s", true)));
    }

    @Override
    protected int height(final Result state) {
        return 47 + state.rows().size() * ROW;
    }

    @Override
    protected void content(final GuiGraphicsExtractor graphics, final Font font, final Result state,
                           final float opacity) {
        final int right = WIDTH - 9;
        Draw.face(graphics, font, state.skin(), state.mvp(), 11, 8, 24, opacity);
        Draw.gradientText(graphics, font, "MVP", 42, 6, opacity);
        if (state.streak() > 1) {
            graphics.text(font, "x" + state.streak() + " in a row", 64, 6, Draw.fade(Draw.MUTED, opacity), false);
        }
        graphics.text(font, state.mvp(), 42, 16, Draw.fade(Draw.TEXT, opacity), false);
        graphics.text(font, "for " + state.reasons(), 42, 26, Draw.fade(Draw.MUTED, opacity), false);
        graphics.pose().pushMatrix();
        graphics.pose().translate(right, state.newBest() ? 7 : 11);
        graphics.pose().scale(2F, 2F);
        Draw.textRight(graphics, font, state.time(), 0, 0, Draw.fade(Draw.TEXT, opacity));
        graphics.pose().popMatrix();
        if (state.newBest()) {
            Draw.gradientText(graphics, font, "NEW BEST", right - font.width("NEW BEST"), 26, opacity);
        }
        graphics.fill(11, 38, right, 39, Draw.fade(0x26FFFFFF, opacity));
        int y = 44;
        for (final Row row : state.rows()) {
            graphics.text(font, row.label(), 11, y, Draw.fade(Draw.MUTED, opacity), false);
            graphics.text(font, font.plainSubstrByWidth(row.name(), right - 102 - font.width(row.value())), 98, y,
                    Draw.fade(Draw.TEXT, opacity), false);
            Draw.textRight(graphics, font, row.value(), right, y,
                    Draw.fade(row.bad() ? Draw.BAD : Draw.theme().main(), opacity));
            y += ROW;
        }
    }
}
