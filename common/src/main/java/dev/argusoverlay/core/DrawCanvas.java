package dev.argusoverlay.core;

/**
 * Version-independent 2D drawing surface bridged to Minecraft's GuiGraphics / GuiGraphicsExtractor.
 */
public interface DrawCanvas {
    int textWidth(String text);

    int lineHeight();

    void fillRect(int x1, int y1, int x2, int y2, int argb);

    void drawText(String text, int x, int y, int argb, boolean shadow);

    void pushScale(float translateX, float translateY, float scale);

    void popScale();

    /**
     * Snapshot of Sodium Extra's current overlay corner, text contrast, and active line count.
     */
    final class SodiumExtraState {
        public static final int CORNER_TOP_LEFT = 0;
        public static final int CORNER_TOP_RIGHT = 1;
        public static final int CORNER_BOTTOM_LEFT = 2;
        public static final int CORNER_BOTTOM_RIGHT = 3;

        public static final int CONTRAST_NONE = 0;
        public static final int CONTRAST_BACKGROUND = 1;
        public static final int CONTRAST_SHADOW = 2;

        public final int overlayCorner;
        public final int textContrast;
        public final int activeLineCount;

        public SodiumExtraState(int overlayCorner, int textContrast, int activeLineCount) {
            this.overlayCorner = overlayCorner;
            this.textContrast = textContrast;
            this.activeLineCount = activeLineCount;
        }

        public static SodiumExtraState parse(String cornerEnumName, String contrastEnumName, int activeLineCount) {
            int corner = CORNER_BOTTOM_LEFT;
            if ("TOP_LEFT".equals(cornerEnumName)) corner = CORNER_TOP_LEFT;
            else if ("TOP_RIGHT".equals(cornerEnumName)) corner = CORNER_TOP_RIGHT;
            else if ("BOTTOM_LEFT".equals(cornerEnumName)) corner = CORNER_BOTTOM_LEFT;
            else if ("BOTTOM_RIGHT".equals(cornerEnumName)) corner = CORNER_BOTTOM_RIGHT;

            int contrast = CONTRAST_SHADOW;
            if ("NONE".equals(contrastEnumName)) contrast = CONTRAST_NONE;
            else if ("BACKGROUND".equals(contrastEnumName)) contrast = CONTRAST_BACKGROUND;
            else if ("SHADOW".equals(contrastEnumName)) contrast = CONTRAST_SHADOW;

            return new SodiumExtraState(corner, contrast, Math.max(0, activeLineCount));
        }
    }
}
