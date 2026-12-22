package com.smooththai.fabric;

import com.smooththai.config.SmoothThaiConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Standalone options screen shown from ModMenu. Contains a single slider for the bundled Thai
 * font size; the resource packs are reloaded once the screen is closed so the new scale is
 * applied without reloading on every slider step.
 */
public class SmoothThaiConfigScreen extends Screen {

    private final Screen parent;
    private final double initialScale;

    public SmoothThaiConfigScreen(Screen parent) {
        super(Component.translatable("options.smooththai.title"));
        this.parent = parent;
        this.initialScale = SmoothThaiConfig.getFontScale();
    }

    @Override
    protected void init() {
        int centerX = this.width / 2;

        this.addRenderableWidget(Button.builder(SmoothThaiConfig.fontSelectionLabel(), button -> {
            SmoothThaiConfig.cycleFont(1);
            button.setMessage(SmoothThaiConfig.fontSelectionLabel());
            Minecraft.getInstance().reloadResourcePacks();
        }).bounds(centerX - 100, this.height / 6 + 24, 200, 20).build());

        this.addRenderableWidget(new FontScaleSlider(centerX - 100, this.height / 6 + 50, 200, 20));

        this.addRenderableWidget(Button.builder(Component.translatable("gui.done"), button -> this.onClose())
                .bounds(centerX - 60, this.height - 40, 120, 20)
                .build());
    }

    @Override
    public void onClose() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft != null) {
            if (Math.abs(SmoothThaiConfig.getFontScale() - this.initialScale) > 1.0e-6) {
                minecraft.reloadResourcePacks();
            }
            minecraft.setScreen(this.parent);
        }
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.render(guiGraphics, mouseX, mouseY, partialTick);
        guiGraphics.drawCenteredString(this.font, this.title, this.width / 2, 20, 0xFFFFFF);
    }

    private static class FontScaleSlider extends AbstractSliderButton {

        FontScaleSlider(int x, int y, int width, int height) {
            super(x, y, width, height, Component.empty(), toSliderValue(SmoothThaiConfig.getFontScale()));
            this.updateMessage();
        }

        @Override
        protected void updateMessage() {
            this.setMessage(Component.translatable("options.smooththai.font_scale")
                    .append(Component.literal(": " + toPercent() + "%")));
        }

        @Override
        protected void applyValue() {
            SmoothThaiConfig.setFontScale(fromSliderValue(this.value));
        }

        private int toPercent() {
            return (int) Math.round(SmoothThaiConfig.getFontScale() * 100.0);
        }

        private static double toSliderValue(double scale) {
            return (scale - SmoothThaiConfig.MIN_FONT_SCALE)
                    / (SmoothThaiConfig.MAX_FONT_SCALE - SmoothThaiConfig.MIN_FONT_SCALE);
        }

        private static double fromSliderValue(double value) {
            return SmoothThaiConfig.MIN_FONT_SCALE
                    + value * (SmoothThaiConfig.MAX_FONT_SCALE - SmoothThaiConfig.MIN_FONT_SCALE);
        }
    }
}
