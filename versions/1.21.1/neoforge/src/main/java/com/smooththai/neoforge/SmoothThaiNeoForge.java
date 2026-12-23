package com.smooththai.neoforge;

import com.smooththai.Constants;
import com.smooththai.client.PreLaunchCaxton;
import com.smooththai.client.SmoothThaiConfigScreen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModLoadingContext;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.fml.loading.LoadingModList;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

@Mod(Constants.MOD_ID)
public class SmoothThaiNeoForge {

    public SmoothThaiNeoForge(IEventBus eventBus) {
        if (FMLEnvironment.dist == Dist.CLIENT) {
            PreLaunchCaxton.run(FMLPaths.GAMEDIR.get(), "neoforge",
                    id -> LoadingModList.get().getModFileById(id) != null);
            SmoothThaiNeoForgeClient.init();
            // Adds a "Config" button to SmoothThai's entry in NeoForge's mod list.
            ModLoadingContext.get().registerExtensionPoint(IConfigScreenFactory.class,
                    () -> (container, parent) -> new SmoothThaiConfigScreen(parent));
        }
        Constants.LOG.info("SmoothThai initialized");
    }
}
