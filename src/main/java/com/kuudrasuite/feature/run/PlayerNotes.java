package com.kuudrasuite.feature.run;

import com.google.gson.reflect.TypeToken;
import com.kuudrasuite.util.JsonFile;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** The user's own words about players, kept on this computer and never sent. */
public final class PlayerNotes {
    private static final String RANK = "(?:\\[[^\\]]+\\] )?";
    private static final Pattern JOINED = Pattern.compile("(?:Party Finder > )?" + RANK
            + "(\\w{1,16}) joined the (?:party\\.|group!.*)");
    private static final Pattern JOINED_THEM = Pattern.compile("You have joined " + RANK + "(\\w{1,16})'s? party!");
    private static final String WITH = "You'll be partying with: ";

    private final JsonFile<Map<String, String>> file;
    private final Map<String, String> notes = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);

    public PlayerNotes(final Path path) {
        file = new JsonFile<>(path, new TypeToken<>() { });
        notes.putAll(file.load(Map.of()));
    }

    /** Null without a note. */
    public String get(final String name) {
        return notes.get(name);
    }

    public Map<String, String> all() {
        return Collections.unmodifiableMap(notes);
    }

    public void set(final String name, final String note) {
        notes.put(name, note);
        file.save(notes);
    }

    /** Returns false when there was no note. */
    public boolean remove(final String name) {
        final boolean known = notes.remove(name) != null;
        file.save(notes);
        return known;
    }

    /** The players a chat line says are now in a party with the user. */
    public static List<String> joined(final String line) {
        if (line.startsWith(WITH)) {
            return Stream.of(line.substring(WITH.length()).split(",")).map(name -> name.replaceAll("\\[[^\\]]+\\]", "").trim())
                    .filter(name -> !name.isEmpty()).toList();
        }
        return Stream.of(JOINED, JOINED_THEM).map(pattern -> pattern.matcher(line)).filter(Matcher::matches)
                .map(matcher -> matcher.group(1)).toList();
    }
}
