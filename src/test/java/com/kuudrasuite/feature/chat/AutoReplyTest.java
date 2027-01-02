package com.kuudrasuite.feature.chat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AutoReplyTest {
    private static String answer(final AutoReply replies, final String line, final long now) {
        replies.onChat(line, 0, now);
        assertNull(replies.due(AutoReply.WAIT_TICKS - 1));
        return replies.due(AutoReply.WAIT_TICKS);
    }

    @Test
    void answersWhereItWasAsked(@TempDir final Path folder) {
        final AutoReply replies = new AutoReply(folder.resolve("replies.json"), () -> "Me");
        assertEquals("pc tyt", answer(replies, "Party > [MVP+] Ann: BRB!", 0));
        assertEquals("msg Bob tyt", answer(replies, "From [MVP++] Bob: brb", 10_000));
        assertEquals("msg Cat np", answer(replies, "From Cat: ty", 20_000));
        assertEquals("pc gg", answer(replies, "Party > \u2672 [MVP++] Dan \u273F: gg", 30_000));
    }

    @Test
    void staysQuiet(@TempDir final Path folder) {
        final AutoReply replies = new AutoReply(folder.resolve("replies.json"), () -> "Me");
        assertNull(answer(replies, "Party > [MVP+] Me: brb", 0), "own message");
        assertNull(answer(replies, "Party > Ann: brb in 5 minutes", 0), "more than the word");
        assertNull(answer(replies, "Guild > Ann: brb", 0));
        assertNull(answer(replies, "To [MVP+] Ann: brb", 0));
        assertEquals("pc gg", answer(replies, "Party > Ann: gg", 0));
        assertNull(answer(replies, "Party > Bob: gg", AutoReply.ANY_MILLIS - 1), "too soon after another");
        assertNull(answer(replies, "Party > Ann: brb", AutoReply.PLAYER_MILLIS - 1), "same player");
        assertEquals("pc tyt", answer(replies, "Party > Ann: brb", AutoReply.PLAYER_MILLIS));
    }

    @Test
    void keepsChanges(@TempDir final Path folder) {
        final Path file = folder.resolve("replies.json");
        final AutoReply replies = new AutoReply(file, () -> "Me");
        replies.set("Brb", "take your time");
        assertTrue(replies.remove("gg"));
        assertFalse(replies.remove("gg"));
        final AutoReply later = new AutoReply(file, () -> "Me");
        assertEquals("pc take your time", answer(later, "Party > Ann: brb", 0));
        assertNull(answer(later, "Party > Bob: gg", 10_000));
    }
}
