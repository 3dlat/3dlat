package com.kuudrasuite.feature.look;

import com.kuudrasuite.config.KuudraConfig;
import com.kuudrasuite.mixin.SkinTextureDownloaderInvoker;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** The player's own skin pictures: PNG files in a folder of the mod, used only on this computer. */
public final class CustomSkins {
    private static final Logger LOGGER = LoggerFactory.getLogger("3dlat/Skins");
    private static final int SIZE = 64;
    /** Larger pictures only cost memory. */
    private static final int MAX_SIZE = 1024;

    /** One picture, known by its file name. */
    public record Skin(String file, PlayerSkin look) {
        public boolean on() {
            return !KuudraConfig.get().skinsOff.contains(file);
        }
    }

    private final Path folder;
    private List<Skin> skins = List.of();
    private int loads;

    public CustomSkins(final Path folder) {
        this.folder = folder;
    }

    public Path folder() {
        try {
            Files.createDirectories(folder);
        } catch (final IOException e) {
            LOGGER.warn("Could not create {}", folder, e);
        }
        return folder;
    }

    public List<Skin> all() {
        return skins;
    }

    /** The looks that are switched on. */
    List<PlayerSkin> looks() {
        return skins.stream().filter(Skin::on).map(Skin::look).toList();
    }

    public void toggle(final Skin skin) {
        final List<String> off = KuudraConfig.get().skinsOff;
        if (!off.remove(skin.file)) {
            off.add(skin.file);
        }
        KuudraConfig.save();
    }

    /** Copies a picture into the folder. Returns false, and copies nothing, when it is not a skin. */
    public boolean add(final Path picture) {
        try (NativeImage image = read(picture)) {
            if (image == null) {
                return false;
            }
            final String name = picture.getFileName().toString().replaceFirst("(?i)\\.png$", "");
            Path target = folder().resolve(name + ".png");
            for (int i = 2; Files.exists(target); i++) {
                target = folder.resolve(name + " " + i + ".png");
            }
            Files.copy(picture, target);
            return true;
        } catch (final IOException e) {
            LOGGER.warn("Could not add {}", picture, e);
            return false;
        }
    }

    /** Adds the skin of a real player; slow, so not for the render thread. Returns false when that fails. */
    public boolean addPlayer(final String name) {
        try {
            final Path temporary = Files.createTempDirectory("3dlat-skin");
            try {
                final Path file = PlayerSkinFile.download(name, temporary);
                final boolean added = file != null && add(file);
                if (file != null) {
                    Files.delete(file);
                }
                return added;
            } finally {
                Files.deleteIfExists(temporary);
            }
        } catch (final IOException | RuntimeException e) {
            LOGGER.warn("Could not get the skin of {}", name, e);
            return false;
        }
    }

    /** Reads the folder again; call on the render thread. */
    public void load() {
        final List<Skin> loaded = new ArrayList<>();
        loads++;
        try (Stream<Path> files = Files.list(folder())) {
            for (final Path file : files.filter(CustomSkins::isPng).sorted().toList()) {
                final PlayerSkin look = register(file, loaded.size());
                if (look != null) {
                    loaded.add(new Skin(file.getFileName().toString(), look));
                }
            }
        } catch (final IOException e) {
            LOGGER.warn("Could not read {}", folder, e);
        }
        for (final Skin old : skins) {
            Minecraft.getInstance().getTextureManager().release(old.look.body().texturePath());
        }
        skins = List.copyOf(loaded);
    }

    private static boolean isPng(final Path file) {
        return file.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".png");
    }

    private PlayerSkin register(final Path file, final int index) {
        try {
            NativeImage image = read(file);
            if (image == null) {
                return null;
            }
            final PlayerModelType model = isSlim(image) ? PlayerModelType.SLIM : PlayerModelType.WIDE;
            if (image.getWidth() == SIZE) {
                // The game's own clean-up, which also completes the old half-height skins.
                image = SkinTextureDownloaderInvoker.kuudrasuite$process(image, file.toString());
            }
            // A new name each time, because the old textures are still in use until the new list is ready.
            final Identifier id = Identifier.fromNamespaceAndPath("kuudrasuite", "skins/" + loads + "/" + index);
            Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(id::toString, image));
            return PlayerSkin.insecure(new ClientAsset.DownloadedTexture(id, ""), null, null, model);
        } catch (final IOException | IllegalStateException e) {
            LOGGER.warn("Could not load the skin {}", file, e);
            return null;
        }
    }

    /** Null when the picture does not have the shape of a skin. */
    private static NativeImage read(final Path file) throws IOException {
        final NativeImage image;
        try (InputStream in = Files.newInputStream(file)) {
            image = NativeImage.read(in);
        }
        final int width = image.getWidth();
        final int height = image.getHeight();
        if (width == SIZE && height == SIZE / 2
                || width == height && width >= SIZE && width % SIZE == 0 && width <= MAX_SIZE) {
            return image;
        }
        image.close();
        return null;
    }

    /** Slim skins leave the last two columns of the right arm empty, or filled with plain black or white. */
    private static boolean isSlim(final NativeImage image) {
        if (image.getHeight() < image.getWidth()) {
            return false;
        }
        final int scale = image.getWidth() / SIZE;
        final int first = image.getPixel(54 * scale, 20 * scale);
        if (first >>> 24 != 0 && first != 0xFF000000 && first != 0xFFFFFFFF) {
            return false;
        }
        for (int x = 54 * scale; x < 56 * scale; x++) {
            for (int y = 20 * scale; y < 32 * scale; y++) {
                if (image.getPixel(x, y) != first) {
                    return false;
                }
            }
        }
        return true;
    }
}
