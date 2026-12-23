package com.smooththai.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.smooththai.Constants;

import javax.swing.SwingUtilities;
import java.awt.GraphicsEnvironment;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.function.Predicate;
import java.util.stream.Stream;

/**
 * Runs before Minecraft starts: if Caxton is enabled but missing, shows an animated download
 * window ({@link PreLaunchWindow}), fetches Caxton into {@code mods/} and asks the player to
 * restart (mod loaders scan {@code mods/} before any mod code runs, so a freshly downloaded Caxton
 * can only load on the next launch).
 *
 * <p>This class must not touch any Minecraft class or {@code SmoothThaiConfig}: it runs before
 * the game classes are set up. Any failure is swallowed so it can never stop the game from
 * starting; the in-game installer is the fallback.</p>
 */
public final class PreLaunchCaxton {

    private static final String CAXTON_ID = "caxton";
    private static final long MIN_VISIBLE_NANOS = 1_400_000_000L;
    private static final Map<String, String> EN = new HashMap<>();
    private static final Map<String, String> TH = new HashMap<>();

    static {
        String[] en = {
            "TITLE", "SmoothThai",
            "DL_TITLE", "Downloading Caxton",
            "DL_DETAIL", "Needed for smooth, crisp Thai text. This only happens once.",
            "DONE_TITLE", "All set!",
            "DONE_DETAIL", "Caxton has been installed. Restart Minecraft to finish the setup.",
            "FAIL_TITLE", "Download failed",
            "FAIL_DETAIL", "%s\nThe game will continue without Caxton; SmoothThai will retry in game.",
            "CLOSE", "Close game",
            "CONTINUE", "Continue without Caxton",
            "OK", "Continue",
        };
        String[] th = {
            "TITLE", "SmoothThai",
            "DL_TITLE", "\u0e01\u0e33\u0e25\u0e31\u0e07\u0e14\u0e32\u0e27\u0e19\u0e4c\u0e42\u0e2b\u0e25\u0e14 Caxton",
            "DL_DETAIL", "\u0e08\u0e33\u0e40\u0e1b\u0e47\u0e19\u0e2a\u0e33\u0e2b\u0e23\u0e31\u0e1a\u0e01\u0e32\u0e23\u0e41\u0e2a\u0e14\u0e07\u0e15\u0e31\u0e27\u0e2d\u0e31\u0e01\u0e29\u0e23\u0e44\u0e17\u0e22\u0e43\u0e2b\u0e49\u0e04\u0e21\u0e19\u0e38\u0e48\u0e21\u0e19\u0e27\u0e25 \u0e17\u0e33\u0e04\u0e23\u0e31\u0e49\u0e07\u0e40\u0e14\u0e35\u0e22\u0e27\u0e40\u0e17\u0e48\u0e32\u0e19\u0e31\u0e49\u0e19",
            "DONE_TITLE", "\u0e40\u0e23\u0e35\u0e22\u0e1a\u0e23\u0e49\u0e2d\u0e22!",
            "DONE_DETAIL", "\u0e15\u0e34\u0e14\u0e15\u0e31\u0e49\u0e07 Caxton \u0e41\u0e25\u0e49\u0e27 \u0e01\u0e23\u0e38\u0e13\u0e32\u0e40\u0e1b\u0e34\u0e14 Minecraft \u0e43\u0e2b\u0e21\u0e48\u0e2d\u0e35\u0e01\u0e04\u0e23\u0e31\u0e49\u0e07\u0e40\u0e1e\u0e37\u0e48\u0e2d\u0e43\u0e2b\u0e49\u0e01\u0e32\u0e23\u0e15\u0e31\u0e49\u0e07\u0e04\u0e48\u0e32\u0e40\u0e2a\u0e23\u0e47\u0e08\u0e2a\u0e21\u0e1a\u0e39\u0e23\u0e13\u0e4c",
            "FAIL_TITLE", "\u0e14\u0e32\u0e27\u0e19\u0e4c\u0e42\u0e2b\u0e25\u0e14\u0e44\u0e21\u0e48\u0e2a\u0e33\u0e40\u0e23\u0e47\u0e08",
            "FAIL_DETAIL", "%s\n\u0e40\u0e01\u0e21\u0e08\u0e30\u0e40\u0e1b\u0e34\u0e14\u0e15\u0e48\u0e2d\u0e42\u0e14\u0e22\u0e44\u0e21\u0e48\u0e21\u0e35 Caxton \u0e41\u0e25\u0e30 SmoothThai \u0e08\u0e30\u0e25\u0e2d\u0e07\u0e43\u0e2b\u0e21\u0e48\u0e43\u0e19\u0e40\u0e01\u0e21",
            "CLOSE", "\u0e1b\u0e34\u0e14\u0e40\u0e01\u0e21",
            "CONTINUE", "\u0e40\u0e25\u0e48\u0e19\u0e15\u0e48\u0e2d\u0e42\u0e14\u0e22\u0e44\u0e21\u0e48\u0e43\u0e0a\u0e49 Caxton",
            "OK", "\u0e40\u0e25\u0e48\u0e19\u0e15\u0e48\u0e2d",
        };
        for (int i = 0; i < en.length; i += 2) {
            EN.put(en[i], en[i + 1]);
            TH.put(th[i], th[i + 1]);
        }
    }

    private PreLaunchCaxton() {
    }

    /**
     * @param modPresent whether a mod id exists in the loader's mod candidate list (not only
     *                   fully loaded mods, since this runs early)
     */
    public static void run(Path gameDir, String loader, Predicate<String> modPresent) {
        try {
            runInternal(gameDir, loader, modPresent);
        } catch (Throwable t) {
            Constants.LOG.warn("SmoothThai: pre-launch Caxton step skipped: {}", t.toString());
        }
    }

    private static void runInternal(Path gameDir, String loader, Predicate<String> modPresent) throws Exception {
        if (gameDir == null || modPresent.test(CAXTON_ID) || !caxtonEnabled(gameDir)) {
            return;
        }
        Path mods = gameDir.resolve("mods");
        if (jarPresent(mods)) {
            return;
        }
        DownloadManifest.Artifact artifact = DownloadManifest.get().caxtonArtifact(loader);
        if (artifact == null || !canShowWindow()) {
            return;
        }

        Map<String, String> text = "th".equals(Locale.getDefault().getLanguage()) ? TH : EN;
        PreLaunchWindow[] holder = new PreLaunchWindow[1];
        SwingUtilities.invokeAndWait(() -> holder[0] = PreLaunchWindow.open(text));
        PreLaunchWindow window = holder[0];

        String failure = null;
        try {
            byte[] data = DownloadUtil.fetch(
                    DownloadManifest.get().caxtonUrl(artifact), artifact.size(), artifact.sha256());
            Files.createDirectories(mods);
            DownloadUtil.writeAtomic(mods.resolve(artifact.file()), data);
            Constants.LOG.info("SmoothThai: downloaded Caxton {} before launch", DownloadManifest.get().caxtonVersion());
        } catch (Exception e) {
            failure = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
            Constants.LOG.warn("SmoothThai: could not download Caxton before launch: {}", e.toString());
        }

        // A very fast download would otherwise flash the window away before it can be read.
        long remaining = MIN_VISIBLE_NANOS - (System.nanoTime() - window.openedAtNanos());
        if (remaining > 0) {
            Thread.sleep(remaining / 1_000_000L);
        }

        String error = failure;
        CountDownLatch finished = new CountDownLatch(1);
        boolean[] closeGame = new boolean[1];
        SwingUtilities.invokeLater(() -> {
            if (error == null) {
                window.showSuccess(text, close -> {
                    closeGame[0] = close;
                    window.close(finished::countDown);
                });
            } else {
                window.showFailure(text, error, () -> window.close(finished::countDown));
            }
        });
        finished.await();

        if (closeGame[0]) {
            try {
                System.exit(0);
            } finally {
                Runtime.getRuntime().halt(0);
            }
        }
    }

    private static boolean canShowWindow() {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        // AWT before GLFW is unsafe on macOS; there the in-game installer is used instead.
        return !GraphicsEnvironment.isHeadless() && !os.contains("mac");
    }

    private static boolean caxtonEnabled(Path gameDir) {
        Path file = gameDir.resolve("config").resolve(Constants.MOD_ID + ".json");
        if (!Files.isRegularFile(file)) {
            return true;
        }
        try (var reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
            return !json.has("caxton") || json.get("caxton").getAsBoolean();
        } catch (Exception e) {
            return true;
        }
    }

    private static boolean jarPresent(Path mods) {
        if (!Files.isDirectory(mods)) {
            return false;
        }
        try (Stream<Path> entries = Files.list(mods)) {
            return entries.anyMatch(path -> {
                String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
                return name.startsWith(CAXTON_ID) && name.endsWith(".jar") && Files.isRegularFile(path);
            });
        } catch (IOException e) {
            return false;
        }
    }
}
