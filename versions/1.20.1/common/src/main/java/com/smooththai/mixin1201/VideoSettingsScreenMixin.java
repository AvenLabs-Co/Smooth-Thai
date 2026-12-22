package com.smooththai.mixin1201;

import com.mojang.serialization.Codec;
import com.smooththai.client.FontRepository;
import com.smooththai.config.SmoothThaiConfig;
import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.gui.components.OptionsList;
import net.minecraft.client.gui.screens.VideoSettingsScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Adds a "Thai Font" selector and a "Thai Font Size" slider to Options -> Video Settings.
 * Picking a font downloads it on demand (see {@link FontRepository}); the slider applies
 * immediately and reloads the resource packs. Modelled after the 1.21.1 Video Settings entries.
 */
@Mixin(VideoSettingsScreen.class)
public abstract class VideoSettingsScreenMixin {

    @Inject(method = "init", at = @At("TAIL"))
    private void smooththai$addFontOptions(CallbackInfo ci) {
        OptionsList list = ((VideoSettingsScreenAccessor) (Object) this).smooththai$getList();
        if (list == null) {
            return;
        }

        List<Integer> fontIndices = IntStream.range(0, SmoothThaiConfig.FONTS.size()).boxed().toList();
        int initialFont = Math.max(0, SmoothThaiConfig.getFontIndex());
        OptionInstance<Integer> fontOption = new OptionInstance<>(
                "options.smooththai.font_selection",
                OptionInstance.noTooltip(),
                // 1.20.1 CycleButton already prefixes the value with the caption ("Thai Font: "),
                // so return only the font name here.
                (caption, value) -> SmoothThaiConfig.fontName(SmoothThaiConfig.FONTS.get(
                        Math.max(0, Math.min(SmoothThaiConfig.FONTS.size() - 1, value)))),
                new OptionInstance.Enum<>(fontIndices, Codec.INT),
                initialFont,
                value -> selectFont(SmoothThaiConfig.FONTS.get(
                        Math.max(0, Math.min(SmoothThaiConfig.FONTS.size() - 1, value)))));
        list.addBig(fontOption);

        int percent = (int) Math.round(SmoothThaiConfig.getFontScale() * 100.0);
        OptionInstance<Integer> fontScale = new OptionInstance<>(
                "options.smooththai.font_scale",
                OptionInstance.noTooltip(),
                (caption, value) -> caption.copy().append(Component.literal(": " + value + "%")),
                new OptionInstance.IntRange(
                        (int) Math.round(SmoothThaiConfig.MIN_FONT_SCALE * 100.0),
                        (int) Math.round(SmoothThaiConfig.MAX_FONT_SCALE * 100.0)),
                percent,
                value -> {
                    SmoothThaiConfig.setFontScale(value / 100.0);
                    reload();
                });
        list.addBig(fontScale);
    }

    private static void selectFont(String id) {
        if (id.equals(SmoothThaiConfig.getFont())) {
            return;
        }
        String previous = SmoothThaiConfig.getFont();
        SmoothThaiConfig.setFont(id);
        if (FontRepository.isInstalled(id)) {
            // Already downloaded: downloadAsync() would complete without scheduling a reload.
            reload();
            return;
        }
        FontRepository.downloadAsync(id).whenComplete((ok, error) -> {
            if (!Boolean.TRUE.equals(ok) && id.equals(SmoothThaiConfig.getFont())) {
                SmoothThaiConfig.setFont(previous);
                reload();
            }
        });
    }

    private static void reload() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft != null) {
            minecraft.reloadResourcePacks();
        }
    }
}
