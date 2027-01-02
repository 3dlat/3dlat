package com.kuudrasuite.feature.run;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PlayerNotesTest {
    @Test
    void knowsWhoJoined() {
        assertEquals(List.of("Ann"), PlayerNotes.joined("Party Finder > Ann joined the group! (Combat Level 60)"));
        assertEquals(List.of("Ann"), PlayerNotes.joined("[MVP+] Ann joined the party."));
        assertEquals(List.of("Ann"), PlayerNotes.joined("You have joined [MVP++] Ann's party!"));
        assertEquals(List.of("Ann", "Bob"), PlayerNotes.joined("You'll be partying with: [MVP+] Ann, Bob"));
        assertEquals(List.of(), PlayerNotes.joined("Party > [MVP+] Ann: Bob joined the party."));
    }

    @Test
    void keepsNotes(@TempDir final Path folder) {
        final Path file = folder.resolve("notes.json");
        new PlayerNotes(file).set("Ann", "slow");
        final PlayerNotes later = new PlayerNotes(file);
        assertEquals("slow", later.get("ann"));
        assertTrue(later.remove("ANN"));
        assertFalse(later.remove("Ann"));
        assertNull(new PlayerNotes(file).get("Ann"));
    }
}
