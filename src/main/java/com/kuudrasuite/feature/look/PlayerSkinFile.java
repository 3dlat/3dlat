package com.kuudrasuite.feature.look;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.minecraft.MinecraftProfileTexture;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.server.Services;

/** Fetches the skin of a real player from Mojang, the way the game itself finds it. */
final class PlayerSkinFile {
    private static final String TEXTURE_HOST = "textures.minecraft.net";
    private static final int TIMEOUT_MILLIS = 10_000;
    /** Skins are a few kilobytes. */
    private static final int MAX_BYTES = 1 << 20;

    private PlayerSkinFile() {
    }

    /** Saves the skin as "name.png" in the folder and returns the file, or null when there is no such player. */
    static Path download(final String name, final Path folder) throws IOException {
        final Services services = Minecraft.getInstance().services();
        final Optional<GameProfile> profile = services.profileResolver().fetchByName(name);
        final MinecraftProfileTexture skin = profile.isEmpty() ? null
                : services.sessionService().getTextures(profile.get()).skin();
        if (skin == null) {
            return null;
        }
        final URI uri = URI.create(skin.getUrl().replaceFirst("^http:", "https:"));
        if (!"https".equals(uri.getScheme()) || !TEXTURE_HOST.equals(uri.getHost())) {
            throw new IOException("Unexpected skin address " + uri);
        }
        final HttpURLConnection connection =
                (HttpURLConnection) uri.toURL().openConnection(Minecraft.getInstance().getProxy());
        connection.setConnectTimeout(TIMEOUT_MILLIS);
        connection.setReadTimeout(TIMEOUT_MILLIS);
        connection.setInstanceFollowRedirects(false);
        try (InputStream in = connection.getInputStream()) {
            return Files.write(folder.resolve(profile.get().name() + ".png"), in.readNBytes(MAX_BYTES));
        } finally {
            connection.disconnect();
        }
    }
}
