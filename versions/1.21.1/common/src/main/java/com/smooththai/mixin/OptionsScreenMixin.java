package com.smooththai.mixin;

import com.smooththai.client.SmoothThaiConfigScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.layouts.GridLayout;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Adds a "SmoothThai..." entry to the vanilla Options screen (the button grid opened from the
 * pause menu) that leads to the mod's own settings screen.
 */
@Mixin(OptionsScreen.class)
public abstract class OptionsScreenMixin {

    @Unique
    private GridLayout.RowHelper smooththai$rowHelper;

    @Redirect(method = "init",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/layouts/GridLayout;createRowHelper(I)Lnet/minecraft/client/gui/layouts/GridLayout$RowHelper;"))
    private GridLayout.RowHelper smooththai$captureRowHelper(GridLayout grid, int columns) {
        GridLayout.RowHelper helper = grid.createRowHelper(columns);
        this.smooththai$rowHelper = helper;
        return helper;
    }

    @Inject(method = "init",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/layouts/HeaderAndFooterLayout;visitWidgets(Ljava/util/function/Consumer;)V",
                    shift = At.Shift.BEFORE))
    private void smooththai$addOptionsButton(CallbackInfo ci) {
        if (this.smooththai$rowHelper == null) {
            return;
        }
        OptionsScreen screen = (OptionsScreen) (Object) this;
        Button button = Button.builder(
                        Component.translatable("options.smooththai.options_button"),
                        b -> Minecraft.getInstance().setScreen(new SmoothThaiConfigScreen(screen)))
                .tooltip(Tooltip.create(Component.translatable("options.smooththai.options_button.tooltip")))
                .build();
        // Appending after the vanilla buttons places it in the first column of the last row.
        this.smooththai$rowHelper.addChild(button);
    }
}
