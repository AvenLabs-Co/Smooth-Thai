package com.smooththai.fabric;

import com.smooththai.client.SmoothThaiConfigScreen;
import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

/**
 * Exposes the SmoothThai options screen through ModMenu's mods list.
 */
public class SmoothThaiModMenu implements ModMenuApi {

    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return SmoothThaiConfigScreen::new;
    }
}
