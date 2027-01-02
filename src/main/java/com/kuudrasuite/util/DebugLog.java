package com.kuudrasuite.util;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.function.BooleanSupplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Appends diagnostic lines to {@code config/kuudrasuite/debug.log} so live
 * game data (location events, unmatched chat or scoreboard lines) can be
 * shared and used to refine the parsers. Rotates once it passes 1 MiB.
 */
public final class DebugLog {
    private static final Logger LOGGER = LoggerFactory.getLogger("KuudraSuite/DebugLog");
    private static final long MAX_BYTES = 1024L * 1024L;
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS");

    private final Path file;
    private final Path rotated;
    private final BooleanSupplier on;

    /** Writes nothing while it is not on. */
    public DebugLog(final Path directory, final BooleanSupplier on) {
        this.on = on;
        this.file = directory.resolve("debug.log");
        this.rotated = directory.resolve("debug.log.1");
    }

    public synchronized void write(final String category, final String message) {
        if (!on.getAsBoolean()) {
            return;
        }
        final String line = TIME.format(LocalDateTime.now()) + " [" + category + "] " + message + System.lineSeparator();
        try {
            Files.createDirectories(file.getParent());
            if (Files.exists(file) && Files.size(file) > MAX_BYTES) {
                Files.move(file, rotated, StandardCopyOption.REPLACE_EXISTING);
            }
            Files.writeString(file, line, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (final IOException e) {
            LOGGER.warn("Could not write debug log", e);
        }
    }

    public Path path() {
        return file;
    }
}
