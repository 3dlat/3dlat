package com.kuudrasuite.integration;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Read-only feed of server game messages (not player chat signed messages,
 * not the action bar), with formatting codes stripped. Never cancels or
 * modifies a message.
 */
public final class ChatParser {
    private static final Logger LOGGER = LoggerFactory.getLogger("KuudraSuite/Chat");

    private final List<Consumer<String>> listeners = new CopyOnWriteArrayList<>();

    public void register() {
        ClientReceiveMessageEvents.GAME.register(this::onGameMessage);
    }

    public void addListener(final Consumer<String> listener) {
        listeners.add(listener);
    }

    private void onGameMessage(final Component message, final boolean overlay) {
        if (overlay || message == null) {
            return;
        }
        final String plain = strip(message.getString());
        if (plain.isEmpty()) {
            return;
        }
        for (final Consumer<String> listener : listeners) {
            try {
                listener.accept(plain);
            } catch (final RuntimeException e) {
                LOGGER.error("Chat listener failed", e);
            }
        }
    }

    /**
     * Removes formatting codes (including the non-standard ones Hypixel uses to
     * split sidebar text) and surrounding whitespace; never returns null.
     */
    public static String strip(final String text) {
        if (text == null) {
            return "";
        }
        final String stripped = ChatFormatting.stripFormatting(text);
        return stripped == null ? "" : ANY_CODE.matcher(stripped).replaceAll("").trim();
    }

    private static final Pattern ANY_CODE = Pattern.compile("\u00A7.?");
}
