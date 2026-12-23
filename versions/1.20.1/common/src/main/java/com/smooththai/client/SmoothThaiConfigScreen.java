package com.smooththai.client;

import com.smooththai.Constants;
import com.smooththai.config.SmoothThaiConfig;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * SmoothThai options screen shared by Fabric (ModMenu) and NeoForge (mod list config button).
 * Shows bundled PNG previews for every Thai font, downloads a font only when the player picks
 * it, and offers the optional on-demand Caxton installer.
 */
public class SmoothThaiConfigScreen extends Screen {

    private static final int VIEWPORT_TOP = 30;
    private static final int BOTTOM_MARGIN = 80;
    private static final int ROW_HEIGHT = 72;
    private static final int CARD_HEIGHT = 68;
    private static final int PREVIEW_WIDTH = 192;
    private static final int PREVIEW_HEIGHT = 63;
    private static final int PREVIEW_TEX_WIDTH = 440;
    private static final int PREVIEW_TEX_HEIGHT = 144;
    private static final int BUTTON_WIDTH = 104;
    private static final int BUTTON_HEIGHT = 20;
    private static final int LIST_MAX_WIDTH = 600;

    private final Screen parent;
    private volatile double appliedScale;
    private volatile String appliedFont;
    private final Map<String, Button> fontButtons = new LinkedHashMap<>();
    private List<String> fontIds = List.of();

    private Button caxtonButton;
    private double scroll;

    public SmoothThaiConfigScreen(Screen parent) {
        super(Component.translatable("options.smooththai.title"));
        this.parent = parent;
        this.appliedScale = SmoothThaiConfig.getFontScale();
        this.appliedFont = SmoothThaiConfig.getFont();
    }

    @Override
    protected void init() {
        int centerX = this.width / 2;

        this.fontButtons.clear();
        this.fontIds = new ArrayList<>(SmoothThaiConfig.FONTS);
        this.fontIds.addAll(UserFonts.INSTANCE.ids());

        for (String id : this.fontIds) {
            Button button = Button.builder(Component.empty(), b -> activateFont(id))
                    .bounds(0, 0, BUTTON_WIDTH, BUTTON_HEIGHT)
                    .build();
            this.fontButtons.put(id, button);
            this.addRenderableWidget(button);
        }

        this.caxtonButton = Button.builder(Component.empty(), b -> activateCaxton())
                .bounds(centerX - 150, this.height - 72, 300, 20)
                .build();
        this.addRenderableWidget(this.caxtonButton);

        this.addRenderableWidget(new FontScaleSlider(centerX - 100, this.height - 48, 200, 20, this::applyIfChanged));

        this.addRenderableWidget(Button.builder(Component.translatable("options.smooththai.user_fonts.open"),
                        b -> openUserFontsFolder())
                .bounds(centerX - 60 - 4 - 130, this.height - 24, 130, 20)
                .tooltip(Tooltip.create(Component.translatable("options.smooththai.user_fonts.tooltip")))
                .build());
        this.addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> this.onClose())
                .bounds(centerX - 60, this.height - 24, 120, 20)
                .build());
        this.addRenderableWidget(Button.builder(Component.translatable("options.smooththai.user_fonts.refresh"), b -> {
                    UserFonts.INSTANCE.refresh();
                    this.rebuildWidgets();
                })
                .bounds(centerX + 60 + 4, this.height - 24, 130, 20)
                .tooltip(Tooltip.create(Component.translatable("options.smooththai.user_fonts.refresh.tooltip")))
                .build());

        if (SmoothThaiConfig.isCaxtonEnabled()
                && CaxtonManager.status() == CaxtonManager.State.FAILED) {
            // Opening the settings screen after a failed background attempt retries automatically.
            CaxtonManager.installAsync();
        }
    }

    private int viewportTop() {
        return VIEWPORT_TOP;
    }

    private int viewportBottom() {
        return Math.max(VIEWPORT_TOP + 20, this.height - BOTTOM_MARGIN);
    }

    private int listWidth() {
        return Math.max(200, Math.min(LIST_MAX_WIDTH, this.width - 20));
    }

    private int listX() {
        return (this.width - listWidth()) / 2;
    }

    private int maxScroll() {
        int contentHeight = this.fontIds.size() * ROW_HEIGHT;
        return Math.max(0, contentHeight - (viewportBottom() - viewportTop()));
    }

    /** Positions the row buttons for the current scroll offset and refreshes their labels. */
    private void layoutWidgets() {
        int top = viewportTop();
        int bottom = viewportBottom();
        int listX = listX();
        int listW = listWidth();
        int buttonX = listX + listW - 6 - BUTTON_WIDTH;
        this.scroll = Mth.clamp(this.scroll, 0.0, maxScroll());

        for (int i = 0; i < this.fontIds.size(); i++) {
            String id = this.fontIds.get(i);
            Button button = this.fontButtons.get(id);
            if (button == null) {
                continue;
            }
            int rowY = top + i * ROW_HEIGHT - (int) Math.round(this.scroll);
            // 1.20.1 widgets position/resize through setX/setY/setWidth.
            button.setWidth(BUTTON_WIDTH);
            button.setX(buttonX);
            button.setY(rowY + (CARD_HEIGHT - BUTTON_HEIGHT) / 2);
            button.visible = rowY >= top && rowY + CARD_HEIGHT <= bottom;

            FontRepository.State state = stateOf(id);
            boolean selected = id.equals(SmoothThaiConfig.getFont());
            Component label;
            boolean active;
            String tooltip = null;
            if (state == FontRepository.State.INSTALLED) {
                if (selected) {
                    label = Component.translatable("options.smooththai.font.selected");
                    active = false;
                } else {
                    label = Component.translatable("options.smooththai.font.use");
                    active = true;
                }
            } else if (state == FontRepository.State.DOWNLOADING) {
                label = Component.translatable("options.smooththai.font.downloading");
                active = false;
            } else if (state == FontRepository.State.FAILED) {
                label = Component.translatable("options.smooththai.font.retry");
                active = true;
                tooltip = FontRepository.error(id);
            } else {
                label = Component.translatable("options.smooththai.font.download_use");
                active = true;
            }
            button.setMessage(label);
            button.active = active;
            button.setTooltip(tooltip == null ? null : Tooltip.create(Component.literal(tooltip)));
        }

        int centerX = this.width / 2;
        this.caxtonButton.setX(centerX - 150);
        this.caxtonButton.setY(this.height - 72);
        CaxtonManager.State caxtonState = CaxtonManager.status();
        Component caxtonLabel;
        boolean caxtonActive;
        String caxtonTooltip = null;
        switch (caxtonState) {
            case LOADED -> {
                caxtonLabel = Component.translatable("options.smooththai.caxton.loaded");
                caxtonActive = false;
            }
            case RESTART_REQUIRED -> {
                caxtonLabel = Component.translatable("options.smooththai.caxton.restart");
                caxtonActive = false;
            }
            case DOWNLOADING -> {
                caxtonLabel = Component.translatable("options.smooththai.caxton.downloading");
                caxtonActive = false;
            }
            case FAILED -> {
                caxtonLabel = Component.translatable("options.smooththai.caxton.failed");
                caxtonActive = true;
                caxtonTooltip = CaxtonManager.error();
            }
            default -> {
                caxtonLabel = Component.translatable(SmoothThaiConfig.isCaxtonEnabled()
                        ? "options.smooththai.caxton.install"
                        : "options.smooththai.caxton.enable");
                caxtonActive = true;
            }
        }
        this.caxtonButton.setMessage(caxtonLabel);
        this.caxtonButton.active = caxtonActive;
        this.caxtonButton.setTooltip(caxtonTooltip == null ? null : Tooltip.create(Component.literal(caxtonTooltip)));
    }

    private static FontRepository.State stateOf(String id) {
        return SmoothThaiConfig.isUserFont(id) ? FontRepository.State.INSTALLED : FontRepository.state(id);
    }

    private void activateFont(String id) {
        FontRepository.State state = stateOf(id);
        if (state == FontRepository.State.DOWNLOADING) {
            return;
        }
        boolean selected = id.equals(SmoothThaiConfig.getFont());
        if (state == FontRepository.State.INSTALLED) {
            if (!selected) {
                SmoothThaiConfig.setFont(id);
                applyIfChanged();
            }
            return;
        }

        String previous = SmoothThaiConfig.getFont();
        if (!selected) {
            SmoothThaiConfig.setFont(id);
        }
        FontRepository.downloadAsync(id).whenComplete((ok, error) -> {
            if (Boolean.TRUE.equals(ok)) {
                // The repository reloads once the download is done; don't reload again on close.
                if (id.equals(SmoothThaiConfig.getFont())) {
                    this.appliedFont = id;
                }
            } else if (id.equals(SmoothThaiConfig.getFont())) {
                SmoothThaiConfig.setFont(previous);
            }
        });
    }

    private void activateCaxton() {
        CaxtonManager.State state = CaxtonManager.status();
        if (state == CaxtonManager.State.LOADED
                || state == CaxtonManager.State.RESTART_REQUIRED
                || state == CaxtonManager.State.DOWNLOADING) {
            return;
        }
        if (!SmoothThaiConfig.isCaxtonEnabled()) {
            SmoothThaiConfig.setCaxtonEnabled(true);
        }
        CaxtonManager.installAsync();
    }

    private void applyIfChanged() {
        boolean scaleChanged = Math.abs(SmoothThaiConfig.getFontScale() - this.appliedScale) > 1.0e-6;
        boolean fontChanged = !SmoothThaiConfig.getFont().equals(this.appliedFont);
        if (scaleChanged || fontChanged) {
            this.appliedScale = SmoothThaiConfig.getFontScale();
            this.appliedFont = SmoothThaiConfig.getFont();
            Minecraft.getInstance().reloadResourcePacks();
        }
    }

    private static void openUserFontsFolder() {
        Path dir = UserFonts.directory();
        if (dir == null) {
            return;
        }
        try {
            Files.createDirectories(dir);
            Util.getPlatform().openFile(dir.toFile());
        } catch (Exception e) {
            com.smooththai.Constants.LOG.warn("SmoothThai: could not open {}", dir, e);
        }
    }

    @Override
    public void onClose() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft != null) {
            minecraft.setScreen(this.parent);
            applyIfChanged();
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollY) {
        if (mouseX >= listX() && mouseX <= listX() + listWidth()
                && mouseY >= viewportTop() && mouseY <= viewportBottom()) {
            this.scroll = Mth.clamp(this.scroll - scrollY * 36.0, 0.0, maxScroll());
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollY);
    }

    @Override
    public void renderBackground(GuiGraphics guiGraphics) {
        super.renderBackground(guiGraphics);
        // Rows are painted on the backdrop, before Screen.render draws the widget buttons on top.
        drawRows(guiGraphics);
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        // 1.20.1 Screen.render does not call renderBackground itself; paint the backdrop and the
        // font rows first, otherwise the previous screen stays in the framebuffer.
        this.renderBackground(guiGraphics);
        layoutWidgets();
        super.render(guiGraphics, mouseX, mouseY, partialTick);
        guiGraphics.drawCenteredString(this.font, this.title, this.width / 2, 10, 0xFFFFFF);
        drawScrollbar(guiGraphics);
    }

    private void drawRows(GuiGraphics guiGraphics) {
        int top = viewportTop();
        int bottom = viewportBottom();
        int listX = listX();
        int listW = listWidth();
        int buttonX = listX + listW - 6 - BUTTON_WIDTH;

        guiGraphics.enableScissor(listX, top, listX + listW, bottom);
        try {
            for (int i = 0; i < this.fontIds.size(); i++) {
                String id = this.fontIds.get(i);
                int rowY = top + i * ROW_HEIGHT - (int) Math.round(this.scroll);
                if (rowY + ROW_HEIGHT < top || rowY > bottom) {
                    continue;
                }

                boolean selected = id.equals(SmoothThaiConfig.getFont());
                guiGraphics.fill(listX, rowY, listX + listW, rowY + CARD_HEIGHT,
                        selected ? 0x88264F78 : 0x661E1E2E);
                guiGraphics.renderOutline(listX, rowY, listW, CARD_HEIGHT,
                        selected ? 0xFF89B4FA : 0xFF45475A);

                int previewX = listX + 6;
                int previewY = rowY + 2;
                if (SmoothThaiConfig.isUserFont(id)) {
                    guiGraphics.fill(previewX, previewY, previewX + PREVIEW_WIDTH, previewY + PREVIEW_HEIGHT, 0x88101018);
                    guiGraphics.drawCenteredString(this.font, Component.translatable("options.smooththai.user_fonts.badge"),
                            previewX + PREVIEW_WIDTH / 2, previewY + (PREVIEW_HEIGHT - 8) / 2, 0xFFF9E2AF);
                } else {
                    guiGraphics.blit(previewTexture(id), previewX, previewY,
                            PREVIEW_WIDTH, PREVIEW_HEIGHT, 0.0F, 0.0F,
                            PREVIEW_TEX_WIDTH, PREVIEW_TEX_HEIGHT,
                            PREVIEW_TEX_WIDTH, PREVIEW_TEX_HEIGHT);
                }

                int infoX = previewX + PREVIEW_WIDTH + 8;
                int infoRight = buttonX - 6;
                int infoWidth = Math.max(10, infoRight - infoX);
                String name = this.font.plainSubstrByWidth(
                        SmoothThaiConfig.fontName(id).getString(), infoWidth);
                guiGraphics.drawString(this.font, name, infoX, rowY + 14,
                        selected ? 0xFFFFFF : 0xE0E0E0, false);

                FontRepository.State state = stateOf(id);
                Component status = switch (state) {
                    case INSTALLED -> Component.translatable("options.smooththai.status.installed");
                    case DOWNLOADING -> Component.translatable("options.smooththai.status.downloading");
                    case FAILED -> Component.translatable("options.smooththai.status.failed");
                    default -> Component.translatable("options.smooththai.status.not_downloaded");
                };
                int statusColor = switch (state) {
                    case INSTALLED -> 0xFF7EE787;
                    case DOWNLOADING -> 0xFFF9E2AF;
                    case FAILED -> 0xFFFF7B72;
                    default -> 0xFF9399B2;
                };
                String statusText = this.font.plainSubstrByWidth(status.getString(), infoWidth);
                guiGraphics.drawString(this.font, statusText, infoX, rowY + 32, statusColor, false);
            }
        } finally {
            guiGraphics.disableScissor();
        }
    }

    private void drawScrollbar(GuiGraphics guiGraphics) {
        int top = viewportTop();
        int bottom = viewportBottom();
        int viewportHeight = bottom - top;
        int contentHeight = this.fontIds.size() * ROW_HEIGHT;
        if (contentHeight <= viewportHeight || viewportHeight <= 0) {
            return;
        }
        int trackX = listX() + listWidth() + 3;
        guiGraphics.fill(trackX, top, trackX + 3, bottom, 0x66000000);
        int thumbHeight = Math.max(20, viewportHeight * viewportHeight / contentHeight);
        double fraction = this.scroll / Math.max(1, contentHeight - viewportHeight);
        int thumbY = top + (int) Math.round((viewportHeight - thumbHeight) * fraction);
        guiGraphics.fill(trackX, thumbY, trackX + 3, thumbY + thumbHeight, 0xFF89B4FA);
    }

    private static ResourceLocation previewTexture(String id) {
        return new ResourceLocation(Constants.MOD_ID,
                "textures/font_preview/" + id + ".png");
    }

    private static class FontScaleSlider extends AbstractSliderButton {

        private final Runnable onCommit;

        FontScaleSlider(int x, int y, int width, int height, Runnable onCommit) {
            super(x, y, width, height, Component.empty(), toSliderValue(SmoothThaiConfig.getFontScale()));
            this.onCommit = onCommit;
            this.updateMessage();
        }

        @Override
        public void onRelease(double mouseX, double mouseY) {
            super.onRelease(mouseX, mouseY);
            this.onCommit.run();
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
