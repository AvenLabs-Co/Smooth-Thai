package com.smooththai.neoforge;

import com.smooththai.client.PlatformAdapter;
import com.smooththai.client.SmoothThaiClient;
import net.neoforged.fml.ModList;

/**
 * Client-only NeoForge glue: wires the loader bridge. The per-tick startup hook lives in the
 * loader-independent {@code MinecraftClientMixin}.
 */
public final class SmoothThaiNeoForgeClient {

    private static final PlatformAdapter PLATFORM = new PlatformAdapter() {
        @Override
        public String loaderName() {
            return "neoforge";
        }

        @Override
        public boolean isModLoaded(String modId) {
            return ModList.get().isLoaded(modId);
        }
    };

    private SmoothThaiNeoForgeClient() {
    }

    public static void init() {
        SmoothThaiClient.init(PLATFORM);
    }
}
