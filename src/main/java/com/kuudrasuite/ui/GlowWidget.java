package com.kuudrasuite.ui;

import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

/** A button that draws itself, with a value that runs smoothly between 0 and 1 while it is hovered. */
public abstract class GlowWidget extends AbstractButton {
    private static final float ANIMATION_MILLIS = 120F;

    private float glow;
    private long lastFrame = Util.getMillis();

    protected GlowWidget(final int x, final int y, final int width, final int height, final Component message) {
        super(x, y, width, height, message);
    }

    protected final float glow(final boolean on) {
        final long now = Util.getMillis();
        final float step = (now - lastFrame) / ANIMATION_MILLIS;
        lastFrame = now;
        glow = Math.clamp(glow + (on ? step : -step), 0F, 1F);
        return glow;
    }

    @Override
    protected void updateWidgetNarration(final NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
