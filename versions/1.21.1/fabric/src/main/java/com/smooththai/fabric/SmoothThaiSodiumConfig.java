package com.smooththai.fabric;

import com.smooththai.Constants;
import com.smooththai.client.FontRepository;
import com.smooththai.config.SmoothThaiConfig;
import net.caffeinemc.mods.sodium.api.config.ConfigEntryPoint;
import net.caffeinemc.mods.sodium.api.config.structure.ConfigBuilder;
import net.caffeinemc.mods.sodium.api.config.structure.IntegerOptionBuilder;
import net.caffeinemc.mods.sodium.api.config.structure.ModOptionsBuilder;
import net.caffeinemc.mods.sodium.api.config.structure.OptionGroupBuilder;
import net.caffeinemc.mods.sodium.api.config.structure.OptionPageBuilder;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * Registers SmoothThai's "Thai Font Size" slider with Sodium's config API. Reese's Sodium
 * Options renders every option that is registered this way, so a single registration makes the
 * slider appear in Sodium's own options screen and in Reese's Sodium Options alike.
 *
 * <p>Loaded through the {@code sodium:config_api_user} entrypoint and therefore only active when
 * Sodium (0.8.x or newer) is installed.</p>
 */
public class SmoothThaiSodiumConfig implements ConfigEntryPoint {

    private static final int MIN_PERCENT = (int) Math.round(SmoothThaiConfig.MIN_FONT_SCALE * 100.0);
    private static final int MAX_PERCENT = (int) Math.round(SmoothThaiConfig.MAX_FONT_SCALE * 100.0);
    private static final int STEP_PERCENT = 5;

    @Override
    public void registerConfigLate(ConfigBuilder builder) {
        ModOptionsBuilder modOptions = builder.registerOwnModOptions()
                .setNonTintedIcon(ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "icon.png"));

        IntegerOptionBuilder font = builder
                .createIntegerOption(ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "font"))
                .setName(Component.translatable("options.smooththai.font_selection"))
                .setTooltip(Component.translatable("options.smooththai.font_selection.tooltip"))
                .setDefaultValue(0)
                .setRange(0, SmoothThaiConfig.FONTS.size() - 1, 1)
                .setValueFormatter(SmoothThaiSodiumConfig::fontNameAt)
                .setStorageHandler(() -> { })
                .setBinding(SmoothThaiSodiumConfig::applyFont, SmoothThaiConfig::getFontIndex);

        IntegerOptionBuilder fontScale = builder
                .createIntegerOption(ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "font_scale"))
                .setName(Component.translatable("options.smooththai.font_scale"))
                .setTooltip(Component.translatable("options.smooththai.font_scale.tooltip"))
                .setDefaultValue(100)
                .setRange(MIN_PERCENT, MAX_PERCENT, STEP_PERCENT)
                .setValueFormatter(value -> Component.literal(value + "%"))
                // Sodium requires every stateful option to carry a storage handler (it is notified
                // whenever the value is written). SmoothThai persists and re-applies the value in
                // its own binding, so the handler itself has nothing left to do.
                .setStorageHandler(() -> { })
                .setBinding(SmoothThaiSodiumConfig::applyFontScale, SmoothThaiSodiumConfig::currentPercent);

        OptionGroupBuilder group = builder.createOptionGroup()
                .setName(Component.translatable("options.smooththai.group"))
                .addOption(font)
                .addOption(fontScale);

        OptionPageBuilder page = builder.createOptionPage()
                .setName(Component.translatable("options.smooththai.page"))
                .addOptionGroup(group);

        modOptions.addPage(page);
    }

    private static Component fontNameAt(int index) {
        int clamped = Math.max(0, Math.min(SmoothThaiConfig.FONTS.size() - 1, index));
        return SmoothThaiConfig.fontName(SmoothThaiConfig.FONTS.get(clamped));
    }

    private static void applyFont(int index) {
        SmoothThaiConfig.setFontIndex(index);
        String id = SmoothThaiConfig.getFont();
        if (!FontRepository.isInstalled(id)) {
            // Selecting a font in Sodium's options also downloads it on demand; the repository
            // reloads the resource packs once the download finishes.
            FontRepository.downloadAsync(id);
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft != null) {
            minecraft.reloadResourcePacks();
        }
    }

    private static void applyFontScale(int percent) {
        SmoothThaiConfig.setFontScale(percent / 100.0);
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft != null) {
            minecraft.reloadResourcePacks();
        }
    }

    private static int currentPercent() {
        return (int) Math.round(SmoothThaiConfig.getFontScale() * 100.0);
    }
}
