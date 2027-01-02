package com.kuudrasuite.feature.lastbreath;

/** One party message, sent again when the server says it came too soon after another one. */
public final class PartyMessage {
    static final String TOO_FAST = "Woah slow down";
    static final int RETRY_TICKS = 40;
    /** A refusal later than this after sending is about some other message. */
    static final int ANSWER_TICKS = 40;
    private static final int TRIES = 3;

    private String text;
    private long sendAt;
    private long sentAt;
    private int tries;
    private boolean waiting;

    public void set(final String message, final long tick) {
        text = message;
        sendAt = tick;
        tries = 0;
        waiting = false;
    }

    /** Watches chat for our own message arriving, or for the server refusing it. */
    public void message(final String chat, final long tick) {
        if (text == null || !waiting) {
            return;
        }
        if (tick > sentAt + ANSWER_TICKS || chat.startsWith("Party >") && chat.endsWith(": " + text)) {
            text = null;
        } else if (chat.startsWith(TOO_FAST) && tries < TRIES) {
            waiting = false;
            sendAt = tick + RETRY_TICKS;
        }
    }

    /** Returns the text to send on this tick, or null. */
    public String due(final long tick) {
        if (text == null || waiting || tick < sendAt) {
            return null;
        }
        tries++;
        waiting = true;
        sentAt = tick;
        return text;
    }

    public void clear() {
        text = null;
    }
}
