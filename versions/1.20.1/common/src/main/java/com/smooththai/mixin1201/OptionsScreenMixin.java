package com.smooththai.mixin1201;

import com.smooththai.client.SmoothThaiConfigScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.layouts.GridLayout;
import net.minecraft.client.gui.layouts.LayoutElement;
import net.minecraft.client.gui.layouts.SpacerElement;
import net.minecraft.client.gui.screens.OptionsScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Adds a "SmoothThai..." entry to the vanilla Options screen (the button grid opened from the
 * pause menu) that leads to the mod's own settings screen.
 *
 * <p>1.20.1 lays the Options buttons out in a vertical grid and aligns it from the top, so
 * appending a new row pushes the button past the bottom edge on small windows. Instead the
 * button takes the first cell of the spacer row that separates the FOV/Online row from the
 * rest of the screen buttons, keeping the grid height unchanged.</p>
 */
@Mixin(OptionsScreen.class)
public abstract class OptionsScreenMixin {

    @Redirect(method = "init",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/layouts/GridLayout$RowHelper;addChild(Lnet/minecraft/client/gui/layouts/LayoutElement;I)Lnet/minecraft/client/gui/layouts/LayoutElement;"))
    private LayoutElement smooththai$replaceSpacer(GridLayout.RowHelper helper, LayoutElement spacer, int columns) {
        OptionsScreen screen = (OptionsScreen) (Object) this;
        Button button = Button.builder(
                        Component.translatable("options.smooththai.options_button"),
                        b -> Minecraft.getInstance().setScreen(new SmoothThaiConfigScreen(screen)))
                .tooltip(Tooltip.create(Component.translatable("options.smooththai.options_button.tooltip")))
                .width(150)
                .build();
        helper.addChild(button);
        // Fill the second column so the following buttons still start on a fresh row.
        return helper.addChild(SpacerElement.width(0));
    }
}
