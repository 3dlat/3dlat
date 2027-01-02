package com.kuudrasuite.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;

/** A plain button in the mod's style; the main one of a screen is filled with the theme colour. */
public final class FlatButton extends GlowWidget {
    private static final int FILL = 0xFF23232C;
    private static final int FILL_HOVER = 0xFF34343F;

    private final boolean main;
    private final Runnable action;

    public FlatButton(final int x, final int y, final int width, final int height, final Component label,
                      final boolean main, final Runnable action) {
        super(x, y, width, height, label);
        this.main = main;
        this.action = action;
    }

    @Override
    public void onPress(final InputWithModifiers input) {
        action.run();
    }

    @Override
    protected void extractContents(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY,
                                   final float partialTick) {
        final float glow = glow(isHoveredOrFocused());
        final int plain = Draw.mix(FILL, FILL_HOVER, glow);
        final float shine = glow * 0.2F;
        Draw.rounded(graphics, getX(), getY(), width, height, 5,
                main ? Draw.mix(Draw.theme().main(), 0xFFFFFFFF, shine) : plain,
                main ? Draw.mix(Draw.theme().deep(), 0xFFFFFFFF, shine) : plain);
        final Font font = Minecraft.getInstance().font;
        graphics.text(font, getMessage(), getX() + (width - font.width(getMessage())) / 2,
                getY() + (height - 7) / 2, Draw.TEXT, false);
    }
}
