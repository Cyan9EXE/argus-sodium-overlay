package dev.argusoverlay.neoforge;

import dev.argusoverlay.core.ArgusOverlayConfig;
import dev.argusoverlay.core.ArgusOverlayCore;
import dev.argusoverlay.core.DrawCanvas;
import dev.argusoverlay.core.OverlayLayoutEngine;
import dev.argusoverlay.core.SodiumConfigSync;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

public final class ArgusHudEditorScreen extends Screen {
    private final Screen parent;
    private OverlayLayoutEngine.OverlayBounds lastBounds;
    private boolean dragging = false;
    private double dragGrabOffsetX = 0;
    private double dragGrabOffsetY = 0;

    private Button styleBtn;
    private Button graphBtn;
    private Button anchorBtn;
    private Button scaleLabelBtn;

    public ArgusHudEditorScreen(Screen parent) {
        super(Component.translatable("argusoverlay.editor.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int btnH = 20;
        int y2 = this.height - 28;
        int y1 = y2 - 24;
        int cx = this.width / 2;

        styleBtn = Button.builder(styleLabel(), b -> {
            ArgusOverlayConfig cfg = ArgusOverlayCore.config();
            cfg.style = cfg.style.next();
            ArgusOverlayCore.saveConfig();
            refreshButtons();
        }).bounds(cx - 196, y1, 130, btnH).build();

        graphBtn = Button.builder(graphLabel(), b -> {
            ArgusOverlayConfig cfg = ArgusOverlayCore.config();
            cfg.showSparklines = !cfg.showSparklines;
            ArgusOverlayCore.saveConfig();
            refreshButtons();
        }).bounds(cx - 62, y1, 90, btnH).build();

        anchorBtn = Button.builder(anchorLabel(), b -> {
            cycleAnchor();
            refreshButtons();
        }).bounds(cx + 32, y1, 164, btnH).build();

        Button minusBtn = Button.builder(Component.literal("-5%"), b -> adjustScale(-5))
                .bounds(cx - 196, y2, 42, btnH).build();

        scaleLabelBtn = Button.builder(scaleLabel(), b -> {
            ArgusOverlayCore.config().fontScalePercent = 100;
            ArgusOverlayCore.saveConfig();
            refreshButtons();
        }).bounds(cx - 150, y2, 74, btnH).build();

        Button plusBtn = Button.builder(Component.literal("+5%"), b -> adjustScale(5))
                .bounds(cx - 72, y2, 42, btnH).build();

        Button resetBtn = Button.builder(Component.translatable("argusoverlay.editor.reset"), b -> {
            ArgusOverlayCore.config().resetPosition();
            ArgusOverlayCore.saveConfig();
            refreshButtons();
        }).bounds(cx - 24, y2, 92, btnH).build();

        Button doneBtn = Button.builder(Component.translatable("argusoverlay.editor.done"), b -> onClose())
                .bounds(cx + 72, y2, 124, btnH).build();

        addRenderableWidget(styleBtn);
        addRenderableWidget(graphBtn);
        addRenderableWidget(anchorBtn);
        addRenderableWidget(minusBtn);
        addRenderableWidget(scaleLabelBtn);
        addRenderableWidget(plusBtn);
        addRenderableWidget(resetBtn);
        addRenderableWidget(doneBtn);
    }

    private void cycleAnchor() {
        ArgusOverlayConfig cfg = ArgusOverlayCore.config();
        if (cfg.positionMode == ArgusOverlayConfig.PositionMode.FOLLOW_SODIUM_EXTRA) {
            cfg.positionMode = ArgusOverlayConfig.PositionMode.CUSTOM_ANCHOR;
            cfg.anchor = ArgusOverlayConfig.AnchorCorner.TOP_LEFT;
        } else if (cfg.anchor == ArgusOverlayConfig.AnchorCorner.BOTTOM_RIGHT) {
            cfg.positionMode = ArgusOverlayConfig.PositionMode.FOLLOW_SODIUM_EXTRA;
        } else {
            cfg.anchor = cfg.anchor.next();
        }
        cfg.sanitize();
        ArgusOverlayCore.saveConfig();
    }

    private void adjustScale(int delta) {
        ArgusOverlayConfig cfg = ArgusOverlayCore.config();
        cfg.fontScalePercent += delta;
        cfg.sanitize();
        ArgusOverlayCore.saveConfig();
        refreshButtons();
    }

    private void refreshButtons() {
        if (styleBtn != null) styleBtn.setMessage(styleLabel());
        if (graphBtn != null) graphBtn.setMessage(graphLabel());
        if (anchorBtn != null) anchorBtn.setMessage(anchorLabel());
        if (scaleLabelBtn != null) scaleLabelBtn.setMessage(scaleLabel());
    }

    private Component styleLabel() {
        ArgusOverlayConfig cfg = ArgusOverlayCore.config();
        return Component.translatable("argusoverlay.editor.style", Component.translatable(cfg.style.getTranslationKey()));
    }

    private Component graphLabel() {
        ArgusOverlayConfig cfg = ArgusOverlayCore.config();
        return Component.translatable("argusoverlay.editor.graphs",
                Component.translatable(cfg.showSparklines ? "argusoverlay.on" : "argusoverlay.off"));
    }

    private Component anchorLabel() {
        ArgusOverlayConfig cfg = ArgusOverlayCore.config();
        if (cfg.positionMode == ArgusOverlayConfig.PositionMode.FOLLOW_SODIUM_EXTRA) {
            return Component.translatable("argusoverlay.editor.anchor_follow");
        }
        return Component.translatable("argusoverlay.editor.anchor_custom",
                Component.translatable(cfg.anchor.getTranslationKey()));
    }

    private Component scaleLabel() {
        return Component.literal(ArgusOverlayCore.config().fontScalePercent + "%");
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, this.width, this.height, 0x48101018);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);

        Component hint = Component.translatable("argusoverlay.editor.hint");
        graphics.drawCenteredString(this.font, this.title, this.width / 2, 10, 0xFFFFFFFF);
        graphics.drawCenteredString(this.font, hint, this.width / 2, 23, 0xFFB8C2D6);

        ArgusOverlayConfig cfg = ArgusOverlayCore.config();
        DrawCanvas canvas = new McDrawCanvas(graphics, this.font);
        DrawCanvas.SodiumExtraState st = SodiumExtraBridge.readState(0);
        lastBounds = OverlayLayoutEngine.render(
                canvas, cfg, ArgusOverlayCore.snapshot(), st, this.width, this.height, true
        );
        OverlayLayoutEngine.renderEditorChrome(canvas, lastBounds, cfg, this.width, this.height, dragging);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && lastBounds != null && lastBounds.contains(mouseX, mouseY)) {
            dragging = true;
            dragGrabOffsetX = mouseX - lastBounds.x;
            dragGrabOffsetY = mouseY - lastBounds.y;
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (dragging && button == 0 && lastBounds != null) {
            int newX = (int) Math.round(mouseX - dragGrabOffsetX);
            int newY = (int) Math.round(mouseY - dragGrabOffsetY);
            OverlayLayoutEngine.applyTopLeftToConfig(
                    ArgusOverlayCore.config(), newX, newY,
                    lastBounds.width, lastBounds.height, this.width, this.height, true
            );
            refreshButtons();
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0 && dragging) {
            dragging = false;
            ArgusOverlayCore.saveConfig();
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY != 0) {
            adjustScale(scrollY > 0 ? 5 : -5);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (lastBounds != null) {
            int step = Screen.hasShiftDown() ? 10 : 1;
            int dx = 0;
            int dy = 0;
            if (keyCode == GLFW.GLFW_KEY_LEFT) dx = -step;
            else if (keyCode == GLFW.GLFW_KEY_RIGHT) dx = step;
            else if (keyCode == GLFW.GLFW_KEY_UP) dy = -step;
            else if (keyCode == GLFW.GLFW_KEY_DOWN) dy = step;
            if (dx != 0 || dy != 0) {
                OverlayLayoutEngine.applyTopLeftToConfig(
                        ArgusOverlayCore.config(),
                        lastBounds.x + dx, lastBounds.y + dy,
                        lastBounds.width, lastBounds.height, this.width, this.height
                );
                ArgusOverlayCore.saveConfig();
                refreshButtons();
                return true;
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void removed() {
        ArgusOverlayCore.saveConfig();
        SodiumConfigSync.refreshBindingsFromConfig();
        super.removed();
    }

    @Override
    public void onClose() {
        ArgusOverlayCore.saveConfig();
        SodiumConfigSync.refreshBindingsFromConfig();
        if (this.minecraft != null) {
            this.minecraft.setScreen(parent);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
