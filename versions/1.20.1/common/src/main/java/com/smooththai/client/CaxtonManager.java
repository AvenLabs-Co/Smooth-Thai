package com.smooththai.client;

import com.smooththai.Constants;
import com.smooththai.config.SmoothThaiConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.network.chat.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

/**
 * Downloads the matching Caxton jar into {@code mods/} on demand. Caxton cannot be loaded into a
 * running game, so after a successful download the player is asked (via toast and in the config
 * screen) to restart. Until Caxton is present the game simply uses the vanilla TrueType renderer.
 */
public final class CaxtonManager {

    public static final String MOD_ID = "caxton";

    public enum State {
        LOADED,
        RESTART_REQUIRED,
        DOWNLOADING,
        FAILED,
        NOT_INSTALLED
    }

    private static boolean autoAttempted;
    private static CompletableFuture<Boolean> inFlight;
    private static volatile String error;

    private CaxtonManager() {
    }

    public static boolean isLoaded() {
        return SmoothThaiClient.isCaxtonLoaded();
    }

    public static Path modsDir() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null) {
            return null;
        }
        return minecraft.gameDirectory.toPath().resolve("mods");
    }

    public static DownloadManifest.Artifact artifact() {
        PlatformAdapter platform = SmoothThaiClient.platform();
        if (platform == null) {
            return null;
        }
        return DownloadManifest.get().caxtonArtifact(platform.loaderName());
    }

    /** True when a Caxton jar already exists in {@code mods/} (even if it is not loaded yet). */
    public static boolean isJarPresent() {
        if (isLoaded()) {
            return true;
        }
        Path mods = modsDir();
        if (mods == null || !Files.isDirectory(mods)) {
            return false;
        }
        try (Stream<Path> entries = Files.list(mods)) {
            return entries.anyMatch(path -> {
                String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
                return name.startsWith("caxton") && name.endsWith(".jar") && Files.isRegularFile(path);
            });
        } catch (IOException e) {
            return false;
        }
    }

    public static State status() {
        if (isLoaded()) {
            return State.LOADED;
        }
        synchronized (CaxtonManager.class) {
            if (inFlight != null) {
                return State.DOWNLOADING;
            }
        }
        if (isJarPresent()) {
            return State.RESTART_REQUIRED;
        }
        if (error != null) {
            return State.FAILED;
        }
        return State.NOT_INSTALLED;
    }

    public static String error() {
        return error;
    }

    /** Called once on the first client tick when Caxton auto-install is enabled in the config. */
    public static void autoInstallIfNeeded() {
        if (autoAttempted) {
            return;
        }
        autoAttempted = true;
        if (isLoaded() || isJarPresent()) {
            return;
        }
        installAsync();
    }

    public static CompletableFuture<Boolean> installAsync() {
        if (isLoaded() || isJarPresent()) {
            return CompletableFuture.completedFuture(true);
        }

        synchronized (CaxtonManager.class) {
            if (inFlight != null) {
                return inFlight;
            }
            CompletableFuture<Boolean> future = new CompletableFuture<>();
            inFlight = future;
            error = null;

            DownloadUtil.EXECUTOR.execute(() -> {
                boolean ok = false;
                try {
                    DownloadManifest.Artifact artifact = artifact();
                    if (artifact == null) {
                        throw new IOException("No Caxton artifact is configured for this loader");
                    }
                    Path mods = modsDir();
                    if (mods == null) {
                        throw new IOException("Game directory is not available yet");
                    }
                    byte[] data = DownloadUtil.fetch(
                            DownloadManifest.get().caxtonUrl(artifact), artifact.size(), artifact.sha256());
                    Files.createDirectories(mods);
                    DownloadUtil.writeAtomic(mods.resolve(artifact.file()), data);
                    ok = true;
                    Constants.LOG.info("SmoothThai: downloaded Caxton {} ({} bytes) into {}",
                            DownloadManifest.get().caxtonVersion(), data.length, mods);
                } catch (Exception e) {
                    error = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
                    Constants.LOG.warn("SmoothThai: could not download Caxton: {}", e.toString());
                } finally {
                    synchronized (CaxtonManager.class) {
                        inFlight = null;
                    }
                    future.complete(ok);
                    if (ok) {
                        notifyInstalled();
                    } else {
                        notifyFailed();
                    }
                }
            });
            return future;
        }
    }

    private static void notifyInstalled() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null) {
            return;
        }
        minecraft.execute(() -> {
            try {
                SystemToast.add(minecraft.getToasts(),
                        SystemToast.SystemToastIds.PERIODIC_NOTIFICATION,
                        Component.translatable("message.smooththai.caxton_installed.title"),
                        Component.translatable("message.smooththai.caxton_installed"));
            } catch (Exception e) {
                Constants.LOG.warn("SmoothThai: could not show the Caxton restart toast", e);
            }
        });
    }

    private static void notifyFailed() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null) {
            return;
        }
        String detail = error;
        minecraft.execute(() -> {
            try {
                SystemToast.add(minecraft.getToasts(),
                        SystemToast.SystemToastIds.PERIODIC_NOTIFICATION,
                        Component.translatable("message.smooththai.caxton_failed.title"),
                        Component.translatable("message.smooththai.caxton_failed"));
                if (minecraft.player != null) {
                    Component message = Component.translatable("message.smooththai.caxton_failed")
                            .withStyle(net.minecraft.ChatFormatting.YELLOW);
                    if (detail != null && !detail.isEmpty()) {
                        message = message.copy().append(Component.literal(" (" + detail + ")"));
                    }
                    minecraft.player.displayClientMessage(message, false);
                }
            } catch (Exception e) {
                Constants.LOG.warn("SmoothThai: could not show the Caxton download failure toast", e);
            }
        });
    }
}
