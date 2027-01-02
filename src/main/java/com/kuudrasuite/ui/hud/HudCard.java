package com.kuudrasuite.ui.hud;

import com.kuudrasuite.ui.Draw;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Util;

/**
 * A card on the game screen that fades in and out and can be moved in the {@link HudEditor}.
 *
 * @param <S> what the card shows
 */
public abstract class HudCard<S> {
    private static final float ANIMATION_MILLIS = 250F;

    private final String id;
    private final int width;
    private final HudLayout.Place standard;
    private S last;
    private float progress;
    private long lastFrame;

    protected HudCard(final String id, final int width, final float x, final float y) {
        this.id = id;
        this.width = width;
        standard = new HudLayout.Place(x, y, 1F);
    }

    public final String id() {
        return id;
    }

    public final HudLayout.Place standardPlace() {
        return standard;
    }

    public final int width() {
        return width;
    }

    /** What to show now, or null to hide the card. */
    protected abstract S current();

    /** Made-up content for the editor. */
    protected abstract S sample();

    protected abstract int height(S state);

    /** Draws the content of a card whose top left corner is at 0, 0. */
    protected abstract void content(GuiGraphicsExtractor graphics, Font font, S state, float opacity);

    public final void draw(final GuiGraphicsExtractor graphics) {
        if (Minecraft.getInstance().gui.screen() instanceof HudEditor) {
            return;
        }
        final S state = current();
        final long now = Util.getMillis();
        final float step = Math.min(1F, (now - lastFrame) / ANIMATION_MILLIS);
        lastFrame = now;
        progress = Math.clamp(progress + (state == null ? -step : step), 0F, 1F);
        if (state != null) {
            last = state;
        }
        if (progress > 0F && last != null) {
            draw(graphics, last, 1 - (1 - progress) * (1 - progress) * (1 - progress));
        }
    }

    final void drawSample(final GuiGraphicsExtractor graphics) {
        draw(graphics, sample(), 1F);
    }

    final int sampleHeight() {
        return height(sample());
    }

    private void draw(final GuiGraphicsExtractor graphics, final S state, final float opacity) {
        final HudLayout.Place place = HudLayout.get(this);
        final int height = height(state);
        graphics.pose().pushMatrix();
        graphics.pose().translate(place.left(graphics.guiWidth(), width),
                place.top(graphics.guiHeight(), height) - 8 * (1 - opacity));
        graphics.pose().scale(place.scale(), place.scale());
        Draw.card(graphics, 0, 0, width, height, opacity);
        content(graphics, Minecraft.getInstance().font, state, opacity);
        graphics.pose().popMatrix();
    }
}
