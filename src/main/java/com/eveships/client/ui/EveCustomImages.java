package com.eveships.client.ui;

import com.eveships.EveShipsMod;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/**
 * Loads player-supplied PNG images for "image" HUD widgets from
 * config/eveships-ui/images/. Files are cached by modification time, so replacing
 * the PNG in the folder refreshes it on the next reload of the texture (re-enter
 * the HUD layout editor / reopen the template list).
 */
public final class EveCustomImages {
    private EveCustomImages() {
    }

    public static final class Entry {
        public ResourceLocation location;
        public int width;
        public int height;
    }

    private static final Map<String, Entry> CACHE = new HashMap<>();
    private static final Map<String, Long> MTIME = new HashMap<>();

    public static Path imagesDir() {
        return EveThemes.folder().resolve("images");
    }

    /** Load (or reuse) the image; null when the file is missing / not a valid PNG. */
    public static Entry get(String name) {
        if (name == null || name.isBlank()) {
            return null;
        }
        String file = name.replace('\\', '/');
        if (file.contains("..")) {
            return null;
        }
        Path dir = imagesDir().normalize();
        Path p = dir.resolve(file).normalize();
        if (!p.startsWith(dir) || !Files.isRegularFile(p)) {
            return null;
        }
        try {
            long mt = Files.getLastModifiedTime(p).toMillis();
            Entry e = CACHE.get(name);
            if (e != null && MTIME.getOrDefault(name, -1L) == mt) {
                return e;
            }
            NativeImage img;
            try (InputStream in = Files.newInputStream(p)) {
                img = NativeImage.read(in);
            }
            DynamicTexture tex = new DynamicTexture(img);
            ResourceLocation rl = EveShipsMod.id("ui_img_" + Integer.toHexString(name.hashCode()));
            Minecraft.getInstance().getTextureManager().register(rl, tex);
            e = new Entry();
            e.location = rl;
            e.width = img.getWidth();
            e.height = img.getHeight();
            CACHE.put(name, e);
            MTIME.put(name, mt);
            return e;
        } catch (Exception ex) {
            EveShipsMod.LOGGER.warn("could not load UI image {}: {}", name, ex.toString());
            return null;
        }
    }
}
