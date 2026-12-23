package com.smooththai.client;

import com.smooththai.Constants;
import com.smooththai.config.SmoothThaiConfig;
import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Fonts the player drops into {@code config/smooththai/fonts/user/}. Every {@code .ttf} becomes a
 * selectable font with the id {@code user_<safe name>}; resource paths only allow
 * {@code [a-z0-9_.-]}, so the original file name is kept separately for display.
 */
public final class UserFonts implements SmoothThaiConfig.UserFonts {

    public static final UserFonts INSTANCE = new UserFonts();

    private static final String USER_DIR = "config/smooththai/fonts/user";

    private volatile Map<String, Entry> fonts = Map.of();
    private volatile boolean scanned;

    private record Entry(Path file, String displayName) {
    }

    private UserFonts() {
    }

    public static Path directory() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft == null ? null : minecraft.gameDirectory.toPath().resolve(USER_DIR);
    }

    public synchronized void refresh() {
        Path dir = directory();
        Map<String, Entry> found = new LinkedHashMap<>();
        if (dir != null && Files.isDirectory(dir)) {
            List<Path> files = new ArrayList<>();
            try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir)) {
                for (Path path : stream) {
                    String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
                    if (Files.isRegularFile(path) && name.endsWith(".ttf")) {
                        files.add(path);
                    }
                }
            } catch (IOException e) {
                Constants.LOG.warn("SmoothThai: could not scan {}", dir, e);
            }
            files.sort(Comparator.comparing(path -> path.getFileName().toString()));
            for (Path path : files) {
                String fileName = path.getFileName().toString();
                String stem = fileName.substring(0, fileName.length() - ".ttf".length());
                String safe = stem.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_.-]", "_");
                if (safe.replace("_", "").isEmpty()) {
                    safe = "font";
                }
                String id = SmoothThaiConfig.USER_FONT_PREFIX + safe;
                for (int n = 2; found.containsKey(id); n++) {
                    id = SmoothThaiConfig.USER_FONT_PREFIX + safe + "_" + n;
                }
                found.put(id, new Entry(path, stem));
            }
        }
        this.fonts = found;
        this.scanned = true;
    }

    private Map<String, Entry> fonts() {
        if (!scanned) {
            refresh();
        }
        return fonts;
    }

    public List<String> ids() {
        return List.copyOf(fonts().keySet());
    }

    public Path file(String id) {
        Entry entry = fonts().get(id);
        return entry == null ? null : entry.file();
    }

    @Override
    public boolean exists(String id) {
        return fonts().containsKey(id);
    }

    @Override
    public String displayName(String id) {
        Entry entry = fonts().get(id);
        return entry == null ? id : entry.displayName();
    }
}
