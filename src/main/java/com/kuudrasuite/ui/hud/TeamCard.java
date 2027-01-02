package com.kuudrasuite.ui.hud;

import com.kuudrasuite.feature.run.PlayerHistory;
import com.kuudrasuite.feature.run.PlayerNotes;
import com.kuudrasuite.ui.Draw;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Util;

/** What earlier runs say about the teammates of this one. */
public final class TeamCard extends HudCard<List<TeamCard.Mate>> {
    private static final int WIDTH = 204;
    private static final int ROW = 13;
    private static final int NOTE = 10;
    private static final long SHOW_MILLIS = 10_000;

    /** One teammate; without earlier runs there are no numbers, and the note may be null. */
    public record Mate(String name, PlayerHistory.Rating rating, String supply, int supplySide, String late,
                       int lateSide, String note) {
        private int height() {
            return note == null ? ROW : ROW + NOTE;
        }

    }

    private final PlayerHistory history;
    private final PlayerNotes notes;
    private List<Mate> team = List.of();
    private long until;

    public TeamCard(final PlayerHistory history, final PlayerNotes notes) {
        super("team", WIDTH, 0.01F, 0.05F);
        this.history = history;
        this.notes = notes;
    }

    public void show(final List<String> names) {
        team = names.stream().map(this::mate).toList();
        until = Util.getMillis() + SHOW_MILLIS;
    }

    private Mate mate(final String name) {
        final PlayerHistory.Totals totals = history.get(name);
        if (totals == null) {
            return new Mate(name, null, "", 0, "", 0, notes.get(name));
        }
        final double supply = totals.supplyAverage();
        final double late = totals.latePercent();
        return new Mate(name, history.rating(totals),
                Double.isNaN(supply) ? "-" : String.format(Locale.ROOT, "%.1fs", supply), history.supplySide(totals),
                Double.isNaN(late) ? "-" : String.format(Locale.ROOT, "%.0f%%", late), history.lateSide(totals), notes.get(name));
    }

    @Override
    protected List<Mate> current() {
        return Util.getMillis() < until ? team : null;
    }

    @Override
    protected List<Mate> sample() {
        return List.of(new Mate("Alex", PlayerHistory.Rating.GOOD, "17.8s", 1, "6%", 1, "great stunner"),
                new Mate("Steve", PlayerHistory.Rating.SLOW, "24.9s", -1, "50%", -1, null), new Mate("Herobrine", null, "", 0, "", 0, null));
    }

    @Override
    protected int height(final List<Mate> state) {
        return 22 + state.stream().mapToInt(Mate::height).sum();
    }

    @Override
    protected void content(final GuiGraphicsExtractor graphics, final Font font, final List<Mate> state,
                           final float opacity) {
        final int muted = Draw.fade(Draw.MUTED, opacity);
        Draw.gradientText(graphics, font, "TEAM", 9, 6, opacity);
        Draw.textRight(graphics, font, "Supply", 164, 6, muted);
        Draw.textRight(graphics, font, "Late", WIDTH - 7, 6, muted);
        int y = 19;
        for (final Mate mate : state) {
            Draw.face(graphics, font, Draw.skin(mate.name()), mate.name(), 9, y, 9, opacity);
            graphics.text(font, font.plainSubstrByWidth(mate.name(), 76), 22, y + 1,
                    Draw.fade(Draw.TEXT, opacity), false);
            if (mate.rating() == null) {
                Draw.textRight(graphics, font, "first run together", WIDTH - 7, y + 1, muted);
            } else {
                Draw.textRight(graphics, font, mate.rating().name(), 124, y + 1,
                        Draw.fade(Draw.rating(mate.rating()), opacity));
                Draw.textRight(graphics, font, mate.supply(), 164, y + 1,
                        Draw.fade(Draw.side(mate.supplySide()), opacity));
                Draw.textRight(graphics, font, mate.late(), WIDTH - 7, y + 1,
                        Draw.fade(Draw.side(mate.lateSide()), opacity));
            }
            if (mate.note() != null) {
                graphics.text(font, font.plainSubstrByWidth(mate.note(), WIDTH - 30), 22, y + 11,
                        Draw.fade(Draw.theme().main(), opacity), false);
            }
            y += mate.height();
        }
    }
}
