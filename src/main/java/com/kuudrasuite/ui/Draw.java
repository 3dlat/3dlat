package com.kuudrasuite.ui;

import com.kuudrasuite.feature.run.PlayerHistory;
import com.kuudrasuite.config.KuudraConfig;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.player.PlayerSkin;
import org.joml.Matrix3x2f;

/** Shared look of the menu and the on-screen cards. Shapes use real screen pixels, so round corners are smooth. */
public final class Draw {
    public static final int CARD = 0xE6121217;
    public static final int TEXT = 0xFFF3F1EF;
    public static final int MUTED = 0xFF9A97A0;
    public static final int BAD = 0xFFFF6B62;
    public static final int GOOD = 0xFF7DDC84;
    private static final int NEUTRAL = 0xFFFFC861;

    private Draw() {
    }

    public static Theme theme() {
        final Theme theme = KuudraConfig.get().theme;
        return theme == null ? Theme.LAVA : theme;
    }

    /** The colour with its opacity multiplied. */
    public static int fade(final int color, final float opacity) {
        final int alpha = Math.round((color >>> 24) * Math.clamp(opacity, 0F, 1F));
        return alpha << 24 | color & 0xFFFFFF;
    }

    public static int mix(final int from, final int to, final float amount) {
        int mixed = 0;
        for (int shift = 0; shift < 32; shift += 8) {
            final int a = from >>> shift & 0xFF;
            final int b = to >>> shift & 0xFF;
            mixed |= Math.round(a + (b - a) * amount) << shift;
        }
        return mixed;
    }

    public static void rounded(final GuiGraphicsExtractor graphics, final float x, final float y, final float width,
                               final float height, final float radius, final int color) {
        rounded(graphics, x, y, width, height, radius, color, color);
    }

    /** A box with smooth round corners, running from the top colour into the bottom one. */
    public static void rounded(final GuiGraphicsExtractor graphics, final float x, final float y, final float width,
                               final float height, final float radius, final int top, final int bottom) {
        final int scale = Math.max(1, Minecraft.getInstance().getWindow().getGuiScale());
        // Works on whole screen pixels even inside a moved or resized card.
        final Matrix3x2f pose = graphics.pose();
        final int left = Math.round((pose.m20 + x * pose.m00) * scale);
        final int up = Math.round((pose.m21 + y * pose.m11) * scale);
        final int right = Math.round((pose.m20 + (x + width) * pose.m00) * scale);
        final int down = Math.round((pose.m21 + (y + height) * pose.m11) * scale);
        final int corner = Math.min(Math.round(radius * pose.m00 * scale), Math.min(right - left, down - up) / 2);
        graphics.pose().pushMatrix();
        graphics.pose().identity();
        graphics.pose().scale(1F / scale, 1F / scale);
        for (int row = 0; row < corner; row++) {
            final double rise = corner - row - 0.5;
            final double inset = corner - Math.sqrt(corner * corner - rise * rise);
            final int whole = (int) inset;
            final float edge = (float) (1 - (inset - whole));
            final float at = (float) row / (down - up);
            line(graphics, left + whole, right - whole, up + row, mix(top, bottom, at), edge);
            line(graphics, left + whole, right - whole, down - row - 1, mix(top, bottom, 1 - at), edge);
        }
        final float at = (float) corner / Math.max(1, down - up);
        graphics.fillGradient(left, up + corner, right, down - corner, mix(top, bottom, at), mix(top, bottom, 1 - at));
        graphics.pose().popMatrix();
    }

    /** One row of pixels whose first and last pixel are only partly covered. */
    private static void line(final GuiGraphicsExtractor graphics, final int from, final int to, final int y,
                             final int color, final float edge) {
        graphics.fill(from + 1, y, to - 1, y + 1, color);
        graphics.fill(from, y, from + 1, y + 1, fade(color, edge));
        graphics.fill(to - 1, y, to, y + 1, fade(color, edge));
    }

    /** The dark card behind on-screen information, with a coloured strip on its left. */
    public static void card(final GuiGraphicsExtractor graphics, final float x, final float y, final float width,
                            final float height, final float opacity) {
        rounded(graphics, x, y, width, height, 5, fade(CARD, opacity));
        rounded(graphics, x + 3, y + 5, 2, height - 10, 1, fade(theme().main(), opacity), fade(theme().deep(), opacity));
    }

    /** Text in capital letters that runs from the theme's main colour into its deep one. */
    public static void gradientText(final GuiGraphicsExtractor graphics, final Font font, final String text,
                                    final int x, final int y, final float opacity) {
        int at = x;
        for (int i = 0; i < text.length(); i++) {
            final String letter = text.substring(i, i + 1);
            graphics.text(font, letter, at, y, fade(mix(theme().main(), theme().deep(),
                    (float) i / Math.max(1, text.length() - 1) * 0.8F), opacity), false);
            at += font.width(letter);
        }
    }

    public static void textRight(final GuiGraphicsExtractor graphics, final Font font, final String text,
                                 final int right, final int y, final int color) {
        graphics.text(font, text, right - font.width(text), y, color, false);
    }

    /** The skin of a player who is currently nearby, or null. */
    public static PlayerSkin skin(final String name) {
        final Minecraft client = Minecraft.getInstance();
        final List<AbstractClientPlayer> players = client.level == null ? List.of() : client.level.players();
        return players.stream().filter(player -> player.getScoreboardName().equals(name)).findFirst()
                .map(AbstractClientPlayer::getSkin).orElse(null);
    }

    /** The player's face, or a coloured tile with the first letter when the skin is not known. */
    public static void face(final GuiGraphicsExtractor graphics, final Font font, final PlayerSkin skin,
                            final String name, final int x, final int y, final int size, final float opacity) {
        if (skin != null) {
            PlayerFaceExtractor.extractRenderState(graphics, skin, x, y, size, fade(0xFFFFFFFF, opacity));
            return;
        }
        rounded(graphics, x, y, size, size, 2, fade(theme().main(), opacity), fade(theme().deep(), opacity));
        final String letter = name.substring(0, 1).toUpperCase(java.util.Locale.ROOT);
        graphics.text(font, letter, x + (size - font.width(letter) + 1) / 2, y + (size - 7) / 2,
                fade(TEXT, opacity), false);
    }

    /** The colour of a value that is better (1) or worse (-1) than the average. */
    public static int side(final int side) {
        return side > 0 ? GOOD : side < 0 ? BAD : MUTED;
    }

    public static int rating(final PlayerHistory.Rating rating) {
        return switch (rating) {
            case GOOD -> GOOD;
            case OK -> NEUTRAL;
            case SLOW -> BAD;
            case NEW -> MUTED;
        };
    }
}
