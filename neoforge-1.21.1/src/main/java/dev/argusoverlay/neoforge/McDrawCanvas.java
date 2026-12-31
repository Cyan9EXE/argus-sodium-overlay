package dev.argusoverlay.neoforge;

import dev.argusoverlay.core.DrawCanvas;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

public final class McDrawCanvas implements DrawCanvas {
    private final GuiGraphics graphics;
    private final Font font;

    public McDrawCanvas(GuiGraphics graphics, Font font) {
        this.graphics = graphics;
        this.font = font;
    }

    @Override
    public int textWidth(String text) {
        return font.width(text);
    }

    @Override
    public int lineHeight() {
        return font.lineHeight;
    }

    @Override
    public void fillRect(int x1, int y1, int x2, int y2, int argb) {
        graphics.fill(x1, y1, x2, y2, argb);
    }

    @Override
    public void drawText(String text, int x, int y, int argb, boolean shadow) {
        graphics.drawString(font, text, x, y, argb, shadow);
    }

    @Override
    public void pushScale(float translateX, float translateY, float scale) {
        graphics.pose().pushPose();
        graphics.pose().translate(translateX, translateY, 0.0f);
        graphics.pose().scale(scale, scale, 1.0f);
    }

    @Override
    public void popScale() {
        graphics.pose().popPose();
    }
}
