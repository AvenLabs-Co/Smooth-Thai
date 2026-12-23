package com.smooththai.client;

import com.smooththai.config.SmoothThaiConfig;
import net.minecraft.client.Minecraft;

/**
 * Client-side bootstrap shared by the Fabric and NeoForge entrypoints.
 */
public final class SmoothThaiClient {

    private static PlatformAdapter platform;
    private static boolean clientTickSeen;

    private SmoothThaiClient() {
    }

    public static void init(PlatformAdapter adapter) {
        platform = adapter;
        // Only the 1.21.1 build has on-demand fonts; tell the shared default.json mixin how to
        // check whether the selected font has been downloaded into this game directory.
        SmoothThaiConfig.setFontAvailability(FontRepository::isFileNameInstalled);
        SmoothThaiConfig.setUserFonts(UserFonts.INSTANCE);
    }

    public static PlatformAdapter platform() {
        return platform;
    }

    public static boolean isCaxtonLoaded() {
        PlatformAdapter current = platform;
        if (current != null) {
            return current.isModLoaded(CaxtonManager.MOD_ID);
        }
        return false;
    }

    /**
     * Called on every client tick by the loader-specific entrypoint. On the first tick the game
     * directory and toast manager exist, so this is a safe place to kick off the optional
     * background Caxton download and to fetch the currently selected font if it is missing (the
     * default font is therefore available on a fresh install without opening the settings).
     */
    public static void onClientTick() {
        Minecraft minecraft = Minecraft.getInstance();
        if (!clientTickSeen) {
            clientTickSeen = true;
            String selected = SmoothThaiConfig.getFont();
            if (!FontRepository.isInstalled(selected)) {
                FontRepository.downloadAsync(selected);
            }
            if (SmoothThaiConfig.isCaxtonEnabled()) {
                CaxtonManager.autoInstallIfNeeded();
            }
        }
        FontRepository.tickPendingReload(minecraft);
    }
}
