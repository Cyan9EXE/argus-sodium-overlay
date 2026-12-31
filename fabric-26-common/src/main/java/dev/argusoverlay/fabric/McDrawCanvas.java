package dev.argusoverlay.fabric;

import dev.argusoverlay.core.DrawCanvas;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class McDrawCanvas implements DrawCanvas {
    private final GuiGraphicsExtractor graphics;
    private final Font font;

    public McDrawCanvas(GuiGraphicsExtractor graphics, Font font) {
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
        graphics.text(font, text, x, y, argb, shadow);
    }

    @Override
    public void pushScale(float translateX, float translateY, float scale) {
        graphics.pose().pushMatrix();
        graphics.pose().translate(translateX, translateY);
        graphics.pose().scale(scale, scale);
    }

    @Override
    public void popScale() {
        graphics.pose().popMatrix();
    }
}
