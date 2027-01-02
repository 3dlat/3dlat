package com.kuudrasuite.ui.hud;

import com.kuudrasuite.ui.Draw;
import com.kuudrasuite.ui.FlatButton;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Drag cards to move them, scroll over one to resize it, right-click it to put it back. */
public final class HudEditor extends Screen {
    private static final int BUTTON_WIDTH = 74;
    private static final float SNAP = 5;
    private static final float SCALE_STEP = 0.1F;
    private static final int RIGHT_BUTTON = 1;

    private final Screen parent;
    private final List<HudCard<?>> cards;
    private HudCard<?> dragged;
    private double grabX;
    private double grabY;
    private boolean centred;

    public HudEditor(final Screen parent, final List<HudCard<?>> cards) {
        super(Component.translatable("kuudrasuite.hud.title"));
        this.parent = parent;
        this.cards = cards;
    }

    @Override
    protected void init() {
        final int y = height - 26;
        addRenderableWidget(new FlatButton(width / 2 - BUTTON_WIDTH - 3, y, BUTTON_WIDTH, 18,
                Component.translatable("kuudrasuite.hud.reset"), false, () -> cards.forEach(HudLayout::reset)));
        addRenderableWidget(new FlatButton(width / 2 + 3, y, BUTTON_WIDTH, 18,
                Component.translatable("gui.done"), true, this::onClose));
    }

    private float left(final HudCard<?> card) {
        return HudLayout.get(card).left(width, card.width());
    }

    private float top(final HudCard<?> card) {
        return HudLayout.get(card).top(height, card.sampleHeight());
    }

    /** The card under the pointer; the one drawn last lies on top. */
    private HudCard<?> cardAt(final double x, final double y) {
        for (final HudCard<?> card : cards.reversed()) {
            final float scale = HudLayout.get(card).scale();
            if (x >= left(card) && x < left(card) + card.width() * scale
                    && y >= top(card) && y < top(card) + card.sampleHeight() * scale) {
                return card;
            }
        }
        return null;
    }

    private void place(final HudCard<?> card, final double left, final double top, final float scale) {
        HudLayout.set(card, HudLayout.Place.at((float) left, (float) top, scale, width, height,
                card.width(), card.sampleHeight()));
    }

    @Override
    public boolean mouseClicked(final MouseButtonEvent event, final boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }
        final HudCard<?> card = cardAt(event.x(), event.y());
        if (card == null) {
            return false;
        }
        if (event.button() == RIGHT_BUTTON) {
            HudLayout.reset(card);
        } else {
            dragged = card;
            grabX = event.x() - left(card);
            grabY = event.y() - top(card);
        }
        return true;
    }

    @Override
    public boolean mouseDragged(final MouseButtonEvent event, final double dragX, final double dragY) {
        if (dragged == null) {
            return super.mouseDragged(event, dragX, dragY);
        }
        final float scale = HudLayout.get(dragged).scale();
        final double middle = (width - dragged.width() * scale) / 2;
        double left = event.x() - grabX;
        centred = Math.abs(left - middle) < SNAP;
        if (centred) {
            left = middle;
        }
        place(dragged, left, event.y() - grabY, scale);
        return true;
    }

    @Override
    public boolean mouseReleased(final MouseButtonEvent event) {
        dragged = null;
        centred = false;
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(final double x, final double y, final double horizontal, final double vertical) {
        final HudCard<?> card = cardAt(x, y);
        if (card == null) {
            return super.mouseScrolled(x, y, horizontal, vertical);
        }
        final float scale = HudLayout.get(card).scale() + (float) Math.signum(vertical) * SCALE_STEP;
        place(card, left(card), top(card), Math.clamp(scale, HudLayout.MIN_SCALE, HudLayout.MAX_SCALE));
        return true;
    }

    @Override
    public void extractBackground(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY,
                                  final float partialTick) {
        graphics.fill(0, 0, width, height, 0x90000000);
        final Component help = Component.translatable("kuudrasuite.hud.help");
        graphics.text(font, help, (width - font.width(help)) / 2, height / 2 + 14, Draw.TEXT, false);
        if (centred) {
            graphics.fill(width / 2, 0, width / 2 + 1, height, Draw.fade(Draw.theme().main(), 0.6F));
        }
        final HudCard<?> active = dragged != null ? dragged : cardAt(mouseX, mouseY);
        for (final HudCard<?> card : cards) {
            if (card == active) {
                final float scale = HudLayout.get(card).scale();
                Draw.rounded(graphics, left(card) - 1.5F, top(card) - 1.5F, card.width() * scale + 3,
                        card.sampleHeight() * scale + 3, 5 * scale + 1, Draw.theme().main(), Draw.theme().deep());
            }
            card.drawSample(graphics);
        }
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    @Override
    public void removed() {
        HudLayout.save();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
