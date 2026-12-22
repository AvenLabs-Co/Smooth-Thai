package com.smooththai.mixin;

import com.smooththai.config.SmoothThaiConfig;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.OptionsList;
import net.minecraft.client.gui.screens.options.VideoSettingsScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Adds a "Thai Font" selector and a "Thai Font Size" slider to Options -> Video Settings. Both
 * commit on release, which reloads the resource packs so the change takes effect immediately.
 */
@Mixin(VideoSettingsScreen.class)
public abstract class VideoSettingsScreenMixin {

    @Inject(method = "addOptions", at = @At("TAIL"))
    private void smooththai$addFontOptions(CallbackInfo ci) {
        OptionsList list = ((OptionsSubScreenAccessor) (Object) this).smooththai$getList();
        if (list == null) {
            return;
        }

        Button fontButton = Button.builder(SmoothThaiConfig.fontSelectionLabel(), button -> {
            SmoothThaiConfig.cycleFont(1);
            button.setMessage(SmoothThaiConfig.fontSelectionLabel());
            reload();
        }).bounds(0, 0, 310, 20).build();
        list.addSmall(List.<AbstractWidget>of(fontButton));

        int percent = (int) Math.round(SmoothThaiConfig.getFontScale() * 100.0);
        OptionInstance<Integer> fontScale = new OptionInstance<>(
                "options.smooththai.font_scale",
                OptionInstance.noTooltip(),
                (caption, value) -> Component.literal(value + "%"),
                new OptionInstance.IntRange(
                        (int) Math.round(SmoothThaiConfig.MIN_FONT_SCALE * 100.0),
                        (int) Math.round(SmoothThaiConfig.MAX_FONT_SCALE * 100.0),
                        true),
                percent,
                value -> {
                    SmoothThaiConfig.setFontScale(value / 100.0);
                    reload();
                });

        list.addBig(fontScale);
    }

    private static void reload() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft != null) {
            minecraft.reloadResourcePacks();
        }
    }
}
