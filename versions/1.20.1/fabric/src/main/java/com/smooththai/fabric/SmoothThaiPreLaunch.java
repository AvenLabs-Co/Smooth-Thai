package com.smooththai.fabric;

import com.smooththai.client.PreLaunchCaxton;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.entrypoint.PreLaunchEntrypoint;

/**
 * Runs before Minecraft starts so a missing Caxton can be downloaded with a progress window and
 * the player asked to restart, instead of discovering it only once the game is already running.
 */
public class SmoothThaiPreLaunch implements PreLaunchEntrypoint {

    @Override
    public void onPreLaunch() {
        FabricLoader loader = FabricLoader.getInstance();
        PreLaunchCaxton.run(loader.getGameDir(), "fabric", loader::isModLoaded);
    }
}
