package com.kuudrasuite.util;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** One value kept as a readable JSON file. A file that cannot be read is left alone instead of overwritten. */
public final class JsonFile<T> {
    private static final Logger LOGGER = LoggerFactory.getLogger("3dlat/Files");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final Path file;
    private final TypeToken<T> type;
    private boolean writable = true;

    public JsonFile(final Path file, final TypeToken<T> type) {
        this.file = file;
        this.type = type;
    }

    /** The saved value, or the given one when there is none. */
    public T load(final T fallback) {
        if (!Files.exists(file)) {
            return fallback;
        }
        try {
            final T saved = GSON.fromJson(Files.readString(file), type);
            return saved == null ? fallback : saved;
        } catch (final IOException | JsonParseException e) {
            writable = false;
            LOGGER.error("Could not read {}; changes are not saved", file, e);
            return fallback;
        }
    }

    public void save(final T value) {
        if (!writable) {
            return;
        }
        try {
            Files.createDirectories(file.getParent());
            final Path next = file.resolveSibling(file.getFileName() + ".tmp");
            Files.writeString(next, GSON.toJson(value, type.getType()));
            Files.move(next, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (final IOException e) {
            LOGGER.error("Could not save {}", file, e);
        }
    }
}
