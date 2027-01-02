package com.kuudrasuite.ui;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** One-time notice shown before the mod is used for the first time. */
public final class DisclaimerScreen extends Screen {
    private static final int TEXT_WIDTH = 300;
    private static final int LINE_HEIGHT = 11;
    private static final int TEXT_COLOR = 0xFFE0E0E0;
    private static final int TITLE_COLOR = 0xFF4FC3F7;

    private final Screen parent;
    private final Runnable onAccept;
    private List<FormattedCharSequence> lines = List.of();

    public DisclaimerScreen(final Screen parent, final Runnable onAccept) {
        super(Component.translatable("kuudrasuite.disclaimer.title"));
        this.parent = parent;
        this.onAccept = onAccept;
    }

    @Override
    protected void init() {
        lines = font.split(Component.translatable("kuudrasuite.disclaimer.body"), TEXT_WIDTH);
        final int buttonY = textTop() + lines.size() * LINE_HEIGHT + 16;
        addRenderableWidget(Button.builder(Component.translatable("kuudrasuite.disclaimer.accept"), button -> {
            onAccept.run();
            minecraft.gui.setScreen(parent);
        }).bounds(width / 2 - 100, buttonY, 200, 20).build());
    }

    private int textTop() {
        return height / 2 - 40;
    }

    @Override
    public void extractRenderState(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY,
                                   final float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        graphics.centeredText(font, title, width / 2, textTop() - 20, TITLE_COLOR);
        int y = textTop();
        for (final FormattedCharSequence line : lines) {
            graphics.centeredText(font, line, width / 2, y, TEXT_COLOR);
            y += LINE_HEIGHT;
        }
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }
}
