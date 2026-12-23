package com.smooththai.client;

import com.smooththai.Constants;
import com.smooththai.config.SmoothThaiConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages Thai fonts that are downloaded on demand into
 * {@code <gameDir>/config/smooththai/fonts/}. Only the selected font is exposed to Minecraft's
 * resource manager (see {@link com.smooththai.mixin.LocalFontResourceMixin}); the small preview
 * images remain bundled in the mod so the picker works offline.
 */
public final class FontRepository {

    public enum State {
        NOT_INSTALLED,
        DOWNLOADING,
        INSTALLED,
        FAILED
    }

    private static final String FONT_DIR = "config/smooththai/fonts";
    private static final Map<String, CompletableFuture<Boolean>> IN_FLIGHT = new ConcurrentHashMap<>();
    private static final Map<String, String> ERRORS = new ConcurrentHashMap<>();
    private static final Set<String> INSTALLED = ConcurrentHashMap.newKeySet();
    private static volatile boolean pendingReload;

    private FontRepository() {
    }

    public static DownloadManifest.FontEntry entry(String id) {
        return DownloadManifest.get().font(id);
    }

    public static Path fontsDir() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null) {
            return null;
        }
        return minecraft.gameDirectory.toPath().resolve(FONT_DIR);
    }

    public static Path fontFile(String id) {
        DownloadManifest.FontEntry entry = entry(id);
        Path dir = fontsDir();
        if (entry == null || dir == null) {
            return null;
        }
        return dir.resolve(entry.file());
    }

    public static Path metaFile(String id) {
        DownloadManifest.FontEntry entry = entry(id);
        Path dir = fontsDir();
        if (entry == null || dir == null) {
            return null;
        }
        return dir.resolve(entry.file() + ".json");
    }

    public static boolean isInstalled(String id) {
        DownloadManifest.FontEntry entry = entry(id);
        if (entry == null) {
            return false;
        }
        Path dir = fontsDir();
        if (dir == null) {
            return false;
        }
        Path ttf = dir.resolve(entry.file());
        Path meta = dir.resolve(entry.file() + ".json");
        if (INSTALLED.contains(id)) {
            if (Files.isRegularFile(ttf) && Files.isRegularFile(meta)) {
                return true;
            }
            INSTALLED.remove(id);
        }
        try {
            if (!Files.isRegularFile(ttf) || !Files.isRegularFile(meta)
                    || Files.size(ttf) != entry.size()
                    || !DownloadUtil.sha256(ttf).equalsIgnoreCase(entry.sha256())) {
                return false;
            }
            INSTALLED.add(id);
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    /** Hook used by the shared font mixin to decide whether a {@code <id>.ttf} is available. */
    public static boolean isFileNameInstalled(String fileName) {
        if (fileName == null || !fileName.endsWith(".ttf")) {
            return false;
        }
        String id = fileName.substring(0, fileName.length() - ".ttf".length());
        if (SmoothThaiConfig.isUserFont(id)) {
            return UserFonts.INSTANCE.exists(id);
        }
        return entry(id) != null && isInstalled(id);
    }

    public static State state(String id) {
        if (isInstalled(id)) {
            return State.INSTALLED;
        }
        if (IN_FLIGHT.containsKey(id)) {
            return State.DOWNLOADING;
        }
        if (ERRORS.containsKey(id)) {
            return State.FAILED;
        }
        return State.NOT_INSTALLED;
    }

    public static String error(String id) {
        return ERRORS.get(id);
    }

    /**
     * Starts downloading a font in the background (or returns the already running download).
     * When it finishes successfully and the font is still the selected one, the resource packs
     * are reloaded on the client thread so the new font takes effect immediately.
     */
    public static CompletableFuture<Boolean> downloadAsync(String id) {
        DownloadManifest.FontEntry entry = entry(id);
        if (entry == null) {
            return CompletableFuture.completedFuture(false);
        }
        if (isInstalled(id)) {
            INSTALLED.add(id);
            ERRORS.remove(id);
            return CompletableFuture.completedFuture(true);
        }

        synchronized (IN_FLIGHT) {
            CompletableFuture<Boolean> existing = IN_FLIGHT.get(id);
            if (existing != null) {
                return existing;
            }
            CompletableFuture<Boolean> future = new CompletableFuture<>();
            IN_FLIGHT.put(id, future);
            ERRORS.remove(id);

            DownloadUtil.EXECUTOR.execute(() -> {
                boolean ok = false;
                try {
                    Path dir = fontsDir();
                    if (dir == null) {
                        throw new IOException("Game directory is not available yet");
                    }
                    byte[] data = DownloadUtil.fetch(
                            DownloadManifest.get().fontUrl(entry), entry.size(), entry.sha256());
                    Files.createDirectories(dir);
                    DownloadUtil.writeAtomic(dir.resolve(entry.file()), data);
                    DownloadUtil.writeAtomic(dir.resolve(entry.file() + ".json"),
                            DownloadManifest.get().caxtonTechJson().getBytes(java.nio.charset.StandardCharsets.UTF_8));
                    INSTALLED.add(id);
                    ok = true;
                    Constants.LOG.info("SmoothThai: downloaded font {} ({} bytes)", id, data.length);
                } catch (Exception e) {
                    ERRORS.put(id, e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName());
                    Constants.LOG.warn("SmoothThai: could not download font {}: {}", id, e.toString());
                    if (id.equals(SmoothThaiConfig.getFont())) {
                        notifyFailed();
                    }
                } finally {
                    IN_FLIGHT.remove(id, future);
                    future.complete(ok);
                    if (ok) {
                        reloadIfSelected(id);
                    }
                }
            });
            return future;
        }
    }

    private static void reloadIfSelected(String id) {
        if (!id.equals(SmoothThaiConfig.getFont())) {
            return;
        }
        // Called from the download thread; the client tick hook performs the actual reload on the
        // render thread once the startup loading overlay is gone.
        pendingReload = true;
    }

    private static void notifyFailed() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null) {
            return;
        }
        minecraft.execute(() -> {
            try {
                net.minecraft.client.gui.components.toasts.SystemToast.add(minecraft.getToasts(),
                        net.minecraft.client.gui.components.toasts.SystemToast.SystemToastId.PERIODIC_NOTIFICATION,
                        net.minecraft.network.chat.Component.translatable("message.smooththai.font_failed.title"),
                        net.minecraft.network.chat.Component.translatable("message.smooththai.font_failed"));
            } catch (Exception e) {
                Constants.LOG.warn("SmoothThai: could not show the font download failure toast", e);
            }
        });
    }

    /**
     * Called every client tick on the render thread. Applies a downloaded/selected font as soon as
     * no loading overlay is active (reloading resources during startup would be lost).
     */
    public static void tickPendingReload(Minecraft minecraft) {
        if (!pendingReload || minecraft == null) {
            return;
        }
        if (minecraft.getOverlay() != null) {
            return;
        }
        pendingReload = false;
        minecraft.reloadResourcePacks();
    }

    /**
     * Returns a synthetic resource for one of the selected font's files when the resource
     * location maps to a downloaded file and that font is the currently selected one.
     * Returning {@code null} means "not handled; use the normal pack stack".
     */
    public static Resource localResource(ResourceLocation location) {
        if (location == null || !"minecraft".equals(location.getNamespace())) {
            return null;
        }
        String path = location.getPath();
        String id;
        boolean meta;
        if (path.startsWith("font/") && path.endsWith(".ttf")) {
            id = path.substring("font/".length(), path.length() - ".ttf".length());
            meta = false;
        } else if (path.startsWith("textures/font/") && path.endsWith(".ttf")) {
            id = path.substring("textures/font/".length(), path.length() - ".ttf".length());
            meta = false;
        } else if (path.startsWith("textures/font/") && path.endsWith(".ttf.json")) {
            id = path.substring("textures/font/".length(), path.length() - ".ttf.json".length());
            meta = true;
        } else {
            return null;
        }

        if (SmoothThaiConfig.isUserFont(id)) {
            return userResource(id, meta);
        }

        // Only the selected font is served. This keeps a stale/unselected font from being loaded
        // and lets the shared mixin's availability check and the served resources agree.
        if (!id.equals(SmoothThaiConfig.getFont()) || !isInstalled(id)) {
            return null;
        }
        Path file = meta ? metaFile(id) : fontFile(id);
        if (file == null || !Files.isRegularFile(file)) {
            return null;
        }
        return new Resource(LocalFontPack.INSTANCE, () -> Files.newInputStream(file));
    }

    private static Resource userResource(String id, boolean meta) {
        if (!id.equals(SmoothThaiConfig.getFont())) {
            return null;
        }
        Path file = UserFonts.INSTANCE.file(id);
        if (file == null || !Files.isRegularFile(file)) {
            return null;
        }
        if (meta) {
            byte[] json = DownloadManifest.get().caxtonTechJson().getBytes(java.nio.charset.StandardCharsets.UTF_8);
            return new Resource(LocalFontPack.INSTANCE, () -> new java.io.ByteArrayInputStream(json));
        }
        return new Resource(LocalFontPack.INSTANCE, () -> Files.newInputStream(file));
    }

    /**
     * Local resources under a resource-manager directory path, for list operations. Only the
     * selected font is included (see {@link #localResource(ResourceLocation)}).
     */
    public static Map<ResourceLocation, Resource> localResources(String directory) {
        String selected = SmoothThaiConfig.getFont();
        Map<ResourceLocation, Resource> result = new LinkedHashMap<>();
        String dir = directory.endsWith("/") ? directory.substring(0, directory.length() - 1) : directory;
        if (SmoothThaiConfig.isUserFont(selected)) {
            if ("font".equals(dir)) {
                addUser(result, "font/" + selected + ".ttf", selected, false);
            } else if ("textures/font".equals(dir) || "textures".equals(dir)) {
                addUser(result, "textures/font/" + selected + ".ttf", selected, false);
                addUser(result, "textures/font/" + selected + ".ttf.json", selected, true);
            }
            return result;
        }
        if (!isInstalled(selected)) {
            return Map.of();
        }
        if ("font".equals(dir)) {
            addResource(result, "font/" + selected + ".ttf", fontFile(selected));
        } else if ("textures/font".equals(dir)) {
            addResource(result, "textures/font/" + selected + ".ttf", fontFile(selected));
            addResource(result, "textures/font/" + selected + ".ttf.json", metaFile(selected));
        } else if ("textures".equals(dir)) {
            addResource(result, "textures/font/" + selected + ".ttf", fontFile(selected));
            addResource(result, "textures/font/" + selected + ".ttf.json", metaFile(selected));
        }
        return result;
    }

    private static void addUser(Map<ResourceLocation, Resource> result, String path, String id, boolean meta) {
        Resource resource = userResource(id, meta);
        if (resource != null) {
            result.put(ResourceLocation.fromNamespaceAndPath("minecraft", path), resource);
        }
    }

    private static void addResource(Map<ResourceLocation, Resource> result, String path, Path file) {
        if (file == null || !Files.isRegularFile(file)) {
            return;
        }
        ResourceLocation location = ResourceLocation.fromNamespaceAndPath("minecraft", path);
        result.put(location, new Resource(LocalFontPack.INSTANCE, () -> Files.newInputStream(file)));
    }
}
