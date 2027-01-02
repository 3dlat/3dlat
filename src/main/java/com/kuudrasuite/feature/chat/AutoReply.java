package com.kuudrasuite.feature.chat;

import com.google.gson.reflect.TypeToken;
import com.kuudrasuite.util.JsonFile;
import java.nio.file.Path;
import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Short answers to short messages from the party and in private, such as "tyt" to "brb". */
public final class AutoReply {
    static final int WAIT_TICKS = 20;
    /** Two people with this mod must not answer each other for ever. */
    static final long PLAYER_MILLIS = 60_000;
    static final long ANY_MILLIS = 3_000;
    private static final Map<String, String> STANDARD = Map.ofEntries(Map.entry("brb", "tyt"), Map.entry("gg", "gg"),
            Map.entry("ty", "np"), Map.entry("tysm", "np"), Map.entry("thx", "np"), Map.entry("thanks", "np"),
            Map.entry("gj", "ty"), Map.entry("wp", "ty"), Map.entry("wb", "ty"), Map.entry("back", "wb"),
            Map.entry("sry", "np"), Map.entry("sorry", "np"), Map.entry("gl", "gl"), Map.entry("hi", "hi"),
            Map.entry("hey", "hey"), Map.entry("hello", "hey"), Map.entry("gn", "gn"));

    /** The rank and other signs before the name, and signs after it, are optional. */
    private static final Pattern MESSAGE = Pattern.compile(
            "(From|Party >) (?:[^\\w\\s\\[]+ )?(?:\\[[^\\]]+\\] )?([A-Za-z0-9_]{1,16})(?: [^\\w\\s:]+)?: (.{1,40})");

    private final JsonFile<Map<String, String>> file;
    private final Map<String, String> replies;
    private final Supplier<String> self;
    private final Map<String, Long> answered = new HashMap<>();
    private long lastMillis = -ANY_MILLIS;
    private String command;
    private long sendAt;

    public AutoReply(final Path path, final Supplier<String> self) {
        this.self = self;
        file = new JsonFile<>(path, new TypeToken<>() { });
        replies = new TreeMap<>(file.load(STANDARD));
    }

    /** Only a message that is nothing but a known word gets an answer. */
    public void onChat(final String line, final long tick, final long now) {
        final Matcher message = MESSAGE.matcher(line);
        if (!message.matches() || message.group(2).equalsIgnoreCase(self.get())) {
            return;
        }
        final String name = message.group(2);
        final String reply = replies.get(word(message.group(3)));
        if (reply == null || now - lastMillis < ANY_MILLIS
                || now - answered.getOrDefault(name, -PLAYER_MILLIS) < PLAYER_MILLIS) {
            return;
        }
        lastMillis = now;
        answered.put(name, now);
        command = (message.group(1).equals("From") ? "msg " + name : "pc") + " " + reply;
        sendAt = tick + WAIT_TICKS;
    }

    private static String word(final String text) {
        return text.toLowerCase(Locale.ROOT).replaceAll("[!?.\\s]+$", "").trim();
    }

    /** The command to send on this tick, or null. */
    public String due(final long tick) {
        if (command == null || tick < sendAt) {
            return null;
        }
        final String due = command;
        command = null;
        return due;
    }

    public void clear() {
        command = null;
    }

    public Map<String, String> all() {
        return Collections.unmodifiableMap(replies);
    }

    public void set(final String word, final String reply) {
        replies.put(word(word), reply);
        file.save(replies);
    }

    /** Returns false when there was no answer to this word. */
    public boolean remove(final String word) {
        final boolean known = replies.remove(word(word)) != null;
        file.save(replies);
        return known;
    }
}
