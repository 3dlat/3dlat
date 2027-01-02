package com.kuudrasuite.ui;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** Lines in the player's own chat, all with the same prefix. Nothing is sent to the server. */
public final class Chat {
    private Chat() {
    }

    public static void show(final Component text) {
        final Minecraft client = Minecraft.getInstance();
        if (client.player != null) {
            client.player.sendSystemMessage(line(text));
        }
    }

    public static Component line(final Component text) {
        final MutableComponent line = Component.empty().withStyle(ChatFormatting.GRAY);
        final String name = "3dlat";
        for (int i = 0; i < name.length(); i++) {
            final int color = Draw.mix(Draw.theme().main(), Draw.theme().deep(), i * 0.2F) & 0xFFFFFF;
            line.append(Component.literal(name.substring(i, i + 1))
                    .withStyle(style -> style.withColor(color).withBold(true)));
        }
        return line.append(Component.literal(" \u00BB ").withStyle(ChatFormatting.DARK_GRAY)).append(text);
    }

    /** A name or value that should stand out within a line. */
    public static Component strong(final String text) {
        return Component.literal(text).withStyle(ChatFormatting.WHITE);
    }
}
