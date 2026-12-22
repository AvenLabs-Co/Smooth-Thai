package com.smooththai.fabric;

import com.smooththai.client.PlatformAdapter;
import com.smooththai.client.SmoothThaiClient;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Fabric client entrypoint: wires the loader bridge. The per-tick startup hook lives in the
 * loader-independent {@code MinecraftClientMixin}.
 */
public class SmoothThaiFabricClient implements ClientModInitializer {

    private static final PlatformAdapter PLATFORM = new PlatformAdapter() {
        @Override
        public String loaderName() {
            return "fabric";
        }

        @Override
        public boolean isModLoaded(String modId) {
            return FabricLoader.getInstance().isModLoaded(modId);
        }
    };

    @Override
    public void onInitializeClient() {
        SmoothThaiClient.init(PLATFORM);
    }
}
