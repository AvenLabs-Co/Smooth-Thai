package com.smooththai.forge;

import com.smooththai.Constants;
import com.smooththai.client.PlatformAdapter;
import com.smooththai.client.SmoothThaiClient;
import com.smooththai.client.SmoothThaiConfigScreen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLEnvironment;

@Mod(Constants.MOD_ID)
public class SmoothThaiForge {

    private static final PlatformAdapter PLATFORM = new PlatformAdapter() {
        @Override
        public String loaderName() {
            return "forge";
        }

        @Override
        public boolean isModLoaded(String modId) {
            return ModList.get().isLoaded(modId);
        }
    };

    public SmoothThaiForge() {
        if (FMLEnvironment.dist == Dist.CLIENT) {
            SmoothThaiClient.init(PLATFORM);
            // Adds a "Config" button to SmoothThai's entry in Forge's mod list.
            ModLoadingContext.get().registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
                    () -> new ConfigScreenHandler.ConfigScreenFactory(
                            (minecraft, parent) -> new SmoothThaiConfigScreen(parent)));
        }
        Constants.LOG.info("SmoothThai initialized");
    }
}
