package dev.argusoverlay.core;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure Java renderer for both Argus Compact Card mode (matching Argus taskbar monitor)
 * and Sodium Extra Plain Text mode, plus shared layout/bounds calculation for the drag editor.
 */
public final class OverlayLayoutEngine {
    // Palette matching Argus Monitor screenshot
    public static final int COLOR_CPU = 0xFF4CC9F0;     // Sky Cyan
    public static final int COLOR_MEM = 0xFF9399FF;     // Soft Lavender
    public static final int COLOR_GPU = 0xFFF06D9B;     // Coral Pink
    public static final int COLOR_DISK = 0xFFFFB74D;    // Warm Amber
    public static final int COLOR_VALUE = 0xFFFFFFFF;   // Pure White
    public static final int COLOR_UNIT = 0xFFB8C2D6;    // Soft Slate Gray
    public static final int COLOR_SEP = 0xFF7B859C;     // Muted Divider
    public static final int COLOR_WARN = 0xFFFFCC66;    // Status Amber
    public static final int SODIUM_BG = 0x90505050;     // Exact Sodium Extra background int (-1873784752)

    private static final int CARD_PAD_X = 6;
    private static final int CARD_PAD_Y = 4;
    private static final int COL_GAP = 9;
    private static final int ROW_GAP = 3;
    private static final int ROW_HEIGHT_WITH_GRAPH = 13;
    private static final int ROW_HEIGHT_NO_GRAPH = 11;

    private OverlayLayoutEngine() {
    }

    public static final class OverlayBounds {
        public final int x;
        public final int y;
        public final int width;
        public final int height;
        public final int unscaledWidth;
        public final int unscaledHeight;
        public final float scale;

        public OverlayBounds(int x, int y, int width, int height, int unscaledWidth, int unscaledHeight, float scale) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
            this.unscaledWidth = unscaledWidth;
            this.unscaledHeight = unscaledHeight;
            this.scale = scale;
        }

        public boolean contains(double mouseX, double mouseY) {
            return mouseX >= x - 2 && mouseX <= x + width + 2 && mouseY >= y - 2 && mouseY <= y + height + 2;
        }
    }

    public static OverlayBounds render(
            DrawCanvas canvas,
            ArgusOverlayConfig config,
            ArgusTelemetrySnapshot snap,
            DrawCanvas.SodiumExtraState sodiumState,
            int screenWidth,
            int screenHeight,
            boolean forceShowPlaceholder
    ) {
        if (!config.enabled && !forceShowPlaceholder) {
            return null;
        }
        if (!config.anyMetricEnabled() && !forceShowPlaceholder) {
            return null;
        }

        float scale = config.getFontScale();
        boolean connected = snap != null && snap.connected;

        if (config.style == ArgusOverlayConfig.OverlayStyle.SODIUM_TEXT) {
            List<TextLine> lines = buildPlainTextLines(config, snap, connected);
            int lineH = Math.max(9, canvas.lineHeight());
            int rowStep = lineH + 2;
            int maxW = 0;
            for (TextLine line : lines) {
                int w = measureTextLine(canvas, line);
                if (w > maxW) maxW = w;
            }
            int unscaledW = Math.max(40, maxW);
            int unscaledH = Math.max(lineH, lines.size() * rowStep - 2);
            OverlayBounds bounds = computeBounds(config, sodiumState, screenWidth, screenHeight, unscaledW, unscaledH, scale);

            canvas.pushScale(bounds.x, bounds.y, scale);
            boolean rightAlign = isRightAligned(config, sodiumState);
            boolean drawBg = sodiumState.textContrast == DrawCanvas.SodiumExtraState.CONTRAST_BACKGROUND;
            boolean shadow = sodiumState.textContrast == DrawCanvas.SodiumExtraState.CONTRAST_SHADOW;

            int y = 0;
            for (TextLine line : lines) {
                int lw = measureTextLine(canvas, line);
                int x = rightAlign ? (unscaledW - lw) : 0;
                if (drawBg) {
                    canvas.fillRect(x - 1, y - 1, x + lw + 1, y + lineH + 1, SODIUM_BG);
                }
                int cx = x;
                for (TextSeg seg : line.segments) {
                    int color = config.coloredText ? seg.color : COLOR_VALUE;
                    canvas.drawText(seg.text, cx, y, color, shadow);
                    cx += canvas.textWidth(seg.text);
                }
                y += rowStep;
            }
            canvas.popScale();
            return bounds;
        } else {
            // ARGUS_COMPACT card layout
            if (!connected) {
                String msg = (snap != null && snap.statusMessage != null && !snap.statusMessage.isEmpty())
                        ? snap.statusMessage : "Argus 未连接";
                int lineH = Math.max(9, canvas.lineHeight());
                int unscaledW = canvas.textWidth(msg) + CARD_PAD_X * 2;
                int unscaledH = lineH + CARD_PAD_Y * 2;
                OverlayBounds bounds = computeBounds(config, sodiumState, screenWidth, screenHeight, unscaledW, unscaledH, scale);
                canvas.pushScale(bounds.x, bounds.y, scale);
                drawCardBackdrop(canvas, config, unscaledW, unscaledH);
                canvas.drawText(msg, CARD_PAD_X, CARD_PAD_Y, COLOR_WARN, true);
                canvas.popScale();
                return bounds;
            }

            List<MetricColumn> columns = buildCompactColumns(canvas, config, snap);
            if (columns.isEmpty()) {
                return null;
            }
            boolean hasTwoRows = false;
            int totalColsW = 0;
            for (int i = 0; i < columns.size(); i++) {
                MetricColumn col = columns.get(i);
                if (col.bottom != null) hasTwoRows = true;
                totalColsW += col.width;
                if (i > 0) totalColsW += COL_GAP;
            }
            int rowH = config.showSparklines ? ROW_HEIGHT_WITH_GRAPH : ROW_HEIGHT_NO_GRAPH;
            int contentH = hasTwoRows ? (rowH * 2 + ROW_GAP) : rowH;
            int unscaledW = totalColsW + CARD_PAD_X * 2;
            int unscaledH = contentH + CARD_PAD_Y * 2;

            OverlayBounds bounds = computeBounds(config, sodiumState, screenWidth, screenHeight, unscaledW, unscaledH, scale);
            canvas.pushScale(bounds.x, bounds.y, scale);
            drawCardBackdrop(canvas, config, unscaledW, unscaledH);

            boolean shadow = sodiumState.textContrast != DrawCanvas.SodiumExtraState.CONTRAST_NONE
                    || !config.showCardBackground;

            int cx = CARD_PAD_X;
            for (MetricColumn col : columns) {
                if (col.bottom == null && hasTwoRows) {
                    int centerY = CARD_PAD_Y + (contentH - rowH) / 2;
                    drawCompactCell(canvas, config, col.top, cx, centerY, col.width, rowH, shadow);
                } else {
                    drawCompactCell(canvas, config, col.top, cx, CARD_PAD_Y, col.width, rowH, shadow);
                    if (col.bottom != null) {
                        drawCompactCell(canvas, config, col.bottom, cx, CARD_PAD_Y + rowH + ROW_GAP, col.width, rowH, shadow);
                    }
                }
                cx += col.width + COL_GAP;
            }

            canvas.popScale();
            return bounds;
        }
    }

    public static void renderEditorChrome(
            DrawCanvas canvas,
            OverlayBounds bounds,
            ArgusOverlayConfig config,
            int screenWidth,
            int screenHeight,
            boolean dragging
    ) {
        if (bounds == null) return;
        int x1 = bounds.x - 2;
        int y1 = bounds.y - 2;
        int x2 = bounds.x + bounds.width + 2;
        int y2 = bounds.y + bounds.height + 2;

        int borderCol = dragging ? 0xFF4CC9F0 : 0xCCFFFFFF;
        // Selection rectangle border
        canvas.fillRect(x1, y1, x2, y1 + 1, borderCol);
        canvas.fillRect(x1, y2 - 1, x2, y2, borderCol);
        canvas.fillRect(x1, y1, x1 + 1, y2, borderCol);
        canvas.fillRect(x2 - 1, y1, x2, y2, borderCol);

        // Corner handles
        int hs = 3;
        canvas.fillRect(x1 - 1, y1 - 1, x1 + hs, y1 + hs, 0xFF4CC9F0);
        canvas.fillRect(x2 - hs, y1 - 1, x2 + 1, y1 + hs, 0xFF4CC9F0);
        canvas.fillRect(x1 - 1, y2 - hs, x1 + hs, y2 + 1, 0xFF4CC9F0);
        canvas.fillRect(x2 - hs, y2 - hs, x2 + 1, y2 + 1, 0xFF4CC9F0);

        // Subtle snap guide lines when close to screen center
        int centerX = bounds.x + bounds.width / 2;
        int centerY = bounds.y + bounds.height / 2;
        if (Math.abs(centerX - screenWidth / 2) <= 4) {
            canvas.fillRect(screenWidth / 2, 0, screenWidth / 2 + 1, screenHeight, 0x664CC9F0);
        }
        if (Math.abs(centerY - screenHeight / 2) <= 4) {
            canvas.fillRect(0, screenHeight / 2, screenWidth, screenHeight / 2 + 1, 0x664CC9F0);
        }

        // Info badge above or below selection box
        String badge = String.format(
                "X:%d  Y:%d  字号:%d%%",
                config.offsetX, config.offsetY, config.fontScalePercent
        );
        int bw = canvas.textWidth(badge) + 8;
        int bh = Math.max(9, canvas.lineHeight()) + 4;
        int bx = Math.max(4, Math.min(screenWidth - bw - 4, bounds.x));
        int by = (y1 - bh - 4 >= 4) ? (y1 - bh - 4) : Math.min(screenHeight - bh - 4, y2 + 4);
        canvas.fillRect(bx, by, bx + bw, by + bh, 0xCC181828);
        canvas.drawText(badge, bx + 4, by + 2, 0xFF4CC9F0, false);
    }

    /**
     * Converts a desired top-left screen coordinate (newX, newY) into anchor-relative offsets in config.
     * When autoSelectNearestCorner is true (e.g. mouse drag), automatically anchors to the nearest screen
     * corner so offsets stay small and survive windowed/fullscreen resolution changes cleanly.
     */
    public static void applyTopLeftToConfig(
            ArgusOverlayConfig config,
            int newX,
            int newY,
            int scaledW,
            int scaledH,
            int screenWidth,
            int screenHeight
    ) {
        applyTopLeftToConfig(config, newX, newY, scaledW, scaledH, screenWidth, screenHeight, false);
    }

    public static void applyTopLeftToConfig(
            ArgusOverlayConfig config,
            int newX,
            int newY,
            int scaledW,
            int scaledH,
            int screenWidth,
            int screenHeight,
            boolean autoSelectNearestCorner
    ) {
        int clampedX = Math.max(0, Math.min(Math.max(0, screenWidth - scaledW), newX));
        int clampedY = Math.max(0, Math.min(Math.max(0, screenHeight - scaledH), newY));

        config.positionMode = ArgusOverlayConfig.PositionMode.CUSTOM_ANCHOR;
        if (autoSelectNearestCorner) {
            boolean right = (clampedX + scaledW / 2.0) >= (screenWidth / 2.0);
            boolean bottom = (clampedY + scaledH / 2.0) >= (screenHeight / 2.0);
            if (!right && !bottom) config.anchor = ArgusOverlayConfig.AnchorCorner.TOP_LEFT;
            else if (right && !bottom) config.anchor = ArgusOverlayConfig.AnchorCorner.TOP_RIGHT;
            else if (!right) config.anchor = ArgusOverlayConfig.AnchorCorner.BOTTOM_LEFT;
            else config.anchor = ArgusOverlayConfig.AnchorCorner.BOTTOM_RIGHT;
        }
        switch (config.anchor) {
            case TOP_LEFT:
                config.offsetX = clampedX;
                config.offsetY = clampedY;
                break;
            case TOP_RIGHT:
                config.offsetX = Math.max(0, screenWidth - scaledW - clampedX);
                config.offsetY = clampedY;
                break;
            case BOTTOM_LEFT:
                config.offsetX = clampedX;
                config.offsetY = Math.max(0, screenHeight - scaledH - clampedY);
                break;
            case BOTTOM_RIGHT:
                config.offsetX = Math.max(0, screenWidth - scaledW - clampedX);
                config.offsetY = Math.max(0, screenHeight - scaledH - clampedY);
                break;
        }
        config.sanitize();
    }

    private static OverlayBounds computeBounds(
            ArgusOverlayConfig config,
            DrawCanvas.SodiumExtraState sodiumState,
            int screenWidth,
            int screenHeight,
            int unscaledW,
            int unscaledH,
            float scale
    ) {
        int scaledW = Math.max(1, Math.round(unscaledW * scale));
        int scaledH = Math.max(1, Math.round(unscaledH * scale));

        int corner;
        int extraLineOffsetY = 0;
        if (config.positionMode == ArgusOverlayConfig.PositionMode.FOLLOW_SODIUM_EXTRA) {
            corner = sodiumState.overlayCorner;
            if (sodiumState.activeLineCount > 0) {
                extraLineOffsetY = sodiumState.activeLineCount * 11 + 3;
            }
        } else {
            switch (config.anchor) {
                case TOP_LEFT:
                    corner = DrawCanvas.SodiumExtraState.CORNER_TOP_LEFT;
                    break;
                case TOP_RIGHT:
                    corner = DrawCanvas.SodiumExtraState.CORNER_TOP_RIGHT;
                    break;
                case BOTTOM_RIGHT:
                    corner = DrawCanvas.SodiumExtraState.CORNER_BOTTOM_RIGHT;
                    break;
                case BOTTOM_LEFT:
                default:
                    corner = DrawCanvas.SodiumExtraState.CORNER_BOTTOM_LEFT;
                    break;
            }
        }

        int x;
        int y;
        switch (corner) {
            case DrawCanvas.SodiumExtraState.CORNER_TOP_RIGHT:
                x = screenWidth - scaledW - config.offsetX;
                y = config.offsetY + extraLineOffsetY;
                break;
            case DrawCanvas.SodiumExtraState.CORNER_BOTTOM_LEFT:
                x = config.offsetX;
                y = screenHeight - scaledH - config.offsetY - extraLineOffsetY;
                break;
            case DrawCanvas.SodiumExtraState.CORNER_BOTTOM_RIGHT:
                x = screenWidth - scaledW - config.offsetX;
                y = screenHeight - scaledH - config.offsetY - extraLineOffsetY;
                break;
            case DrawCanvas.SodiumExtraState.CORNER_TOP_LEFT:
            default:
                x = config.offsetX;
                y = config.offsetY + extraLineOffsetY;
                break;
        }

        // Keep safely visible within screen bounds
        x = Math.max(0, Math.min(Math.max(0, screenWidth - scaledW), x));
        y = Math.max(0, Math.min(Math.max(0, screenHeight - scaledH), y));

        return new OverlayBounds(x, y, scaledW, scaledH, unscaledW, unscaledH, scale);
    }

    private static boolean isRightAligned(ArgusOverlayConfig config, DrawCanvas.SodiumExtraState sodiumState) {
        if (config.positionMode == ArgusOverlayConfig.PositionMode.FOLLOW_SODIUM_EXTRA) {
            return sodiumState.overlayCorner == DrawCanvas.SodiumExtraState.CORNER_TOP_RIGHT
                    || sodiumState.overlayCorner == DrawCanvas.SodiumExtraState.CORNER_BOTTOM_RIGHT;
        }
        return config.anchor == ArgusOverlayConfig.AnchorCorner.TOP_RIGHT
                || config.anchor == ArgusOverlayConfig.AnchorCorner.BOTTOM_RIGHT;
    }

    private static void drawCardBackdrop(DrawCanvas canvas, ArgusOverlayConfig config, int w, int h) {
        if (!config.showCardBackground || config.backgroundOpacityPercent <= 0) return;
        int alpha = Math.round(config.backgroundOpacityPercent * 2.55f);
        int bgColor = (alpha << 24) | 0x201E34; // Deep Argus slate-violet
        canvas.fillRect(0, 0, w, h, bgColor);

        int borderAlpha = Math.min(255, Math.max(24, alpha / 2));
        int border = (borderAlpha << 24) | 0x5A5880;
        canvas.fillRect(0, 0, w, 1, border);
        canvas.fillRect(0, h - 1, w, h, border);
        canvas.fillRect(0, 0, 1, h, border);
        canvas.fillRect(w - 1, 0, w, h, border);
    }

    private static void drawCompactCell(
            DrawCanvas canvas,
            ArgusOverlayConfig config,
            MetricCell cell,
            int x,
            int y,
            int width,
            int height,
            boolean shadow
    ) {
        int labelCol = config.coloredText ? cell.accentColor : COLOR_VALUE;

        // Draw sparkline behind/under text (Argus style)
        if (config.showSparklines && cell.history != null && cell.history.length >= 2) {
            drawSparkline(canvas, cell.history, cell.minScale, cell.maxScale,
                    x, y + 1, width, height - 1, cell.accentColor);
        } else if (config.showSparklines) {
            // Subtle baseline underline when history is still warming up
            int baseCol = (0x55 << 24) | (cell.accentColor & 0x00FFFFFF);
            canvas.fillRect(x, y + height - 2, x + width, y + height - 1, baseCol);
        }

        int textY = y + Math.max(0, (height - Math.max(9, canvas.lineHeight())) / 2);
        canvas.drawText(cell.label, x, textY, labelCol, shadow);

        int unitW = cell.unit.isEmpty() ? 0 : canvas.textWidth(cell.unit);
        int valW = canvas.textWidth(cell.value);
        int unitGap = cell.unit.isEmpty() ? 0 : (cell.unit.equals("%") ? 0 : 1);
        int valX = x + width - unitW - unitGap - valW;
        canvas.drawText(cell.value, valX, textY, COLOR_VALUE, shadow);
        if (!cell.unit.isEmpty()) {
            int unitColor = cell.unit.equals("%") ? COLOR_VALUE : COLOR_UNIT;
            canvas.drawText(cell.unit, valX + valW + unitGap, textY, unitColor, shadow);
        }
    }

    private static void drawSparkline(
            DrawCanvas canvas,
            float[] samples,
            float fixedMin,
            float fixedMax,
            int x,
            int y,
            int width,
            int height,
            int accentColor
    ) {
        if (width < 4 || height < 4 || samples.length < 2) return;
        float minV = fixedMin;
        float maxV = fixedMax;
        if (Float.isNaN(maxV)) {
            float peak = 1.0f;
            for (float s : samples) {
                if (s > peak) peak = s;
            }
            maxV = peak * 1.15f;
        }
        float range = Math.max(0.001f, maxV - minV);

        int rgb = accentColor & 0x00FFFFFF;
        int fillCol = 0x33000000 | rgb;
        int lineCol = 0xA8000000 | rgb;

        int n = samples.length;
        int bottomY = y + height;
        int prevPy = -1;

        for (int px = 0; px < width; px++) {
            float t = (width == 1) ? 1.0f : ((float) px / (float) (width - 1));
            float idxF = t * (n - 1);
            int idx0 = Math.min(n - 1, (int) idxF);
            int idx1 = Math.min(n - 1, idx0 + 1);
            float frac = idxF - idx0;
            float val = samples[idx0] * (1.0f - frac) + samples[idx1] * frac;
            float norm = Math.max(0.0f, Math.min(1.0f, (val - minV) / range));
            int py = bottomY - 1 - Math.round(norm * (height - 2));

            if (py < bottomY) {
                canvas.fillRect(x + px, py, x + px + 1, bottomY, fillCol);
            }
            if (prevPy >= 0) {
                int top = Math.min(prevPy, py);
                int bot = Math.max(prevPy, py) + 1;
                canvas.fillRect(x + px, top, x + px + 1, Math.min(bottomY, bot), lineCol);
            } else {
                canvas.fillRect(x + px, py, x + px + 1, Math.min(bottomY, py + 1), lineCol);
            }
            prevPy = py;
        }
    }

    private static List<MetricColumn> buildCompactColumns(DrawCanvas canvas, ArgusOverlayConfig cfg, ArgusTelemetrySnapshot s) {
        List<MetricColumn> cols = new ArrayList<>();

        // Column 1: CPU Usage + CPU Temp
        addPairedColumn(canvas, cols,
                cfg.showCpuUsage ? cell("CPU", ArgusTelemetrySnapshot.fmtInt(s.cpuUsagePercent), "%",
                        "CPU", "100", "%", COLOR_CPU, s.getHistory(ArgusTelemetrySnapshot.MetricKey.CPU_USAGE), 0f, 100f) : null,
                cfg.showCpuTemp ? cell("温度", ArgusTelemetrySnapshot.fmtInt(s.cpuTempC), "°C",
                        "温度", "99", "°C", COLOR_CPU, s.getHistory(ArgusTelemetrySnapshot.MetricKey.CPU_TEMP), 25f, 105f) : null
        );

        // Column 2: Memory Used (+ optional Memory Temp)
        float memMax = (s.memTotalGiB != null && s.memTotalGiB > 1.0) ? s.memTotalGiB.floatValue() : 32.0f;
        addPairedColumn(canvas, cols,
                cfg.showMemoryUsed ? cell("内存", ArgusTelemetrySnapshot.fmtOneDecimal(s.memUsedGiB), "GB",
                        "内存", "32.0", "GB", COLOR_MEM, s.getHistory(ArgusTelemetrySnapshot.MetricKey.MEM_USED), 0f, memMax) : null,
                cfg.showMemoryTemp ? cell("内温", ArgusTelemetrySnapshot.fmtInt(s.memTempC), "°C",
                        "内温", "99", "°C", COLOR_MEM, s.getHistory(ArgusTelemetrySnapshot.MetricKey.MEM_TEMP), 20f, 90f) : null
        );

        // Column 3: GPU Usage + VRAM Usage
        addPairedColumn(canvas, cols,
                cfg.showGpuUsage ? cell("GPU", ArgusTelemetrySnapshot.fmtInt(s.gpuUsagePercent), "%",
                        "GPU", "100", "%", COLOR_GPU, s.getHistory(ArgusTelemetrySnapshot.MetricKey.GPU_USAGE), 0f, 100f) : null,
                cfg.showVramUsage ? cell("显存", ArgusTelemetrySnapshot.fmtInt(s.vramUsedPercent), "%",
                        "显存", "100", "%", COLOR_GPU, s.getHistory(ArgusTelemetrySnapshot.MetricKey.VRAM_USAGE), 0f, 100f) : null
        );

        // Column 4: GPU Clock + GPU Power
        addPairedColumn(canvas, cols,
                cfg.showGpuClock ? cell("GPU", ArgusTelemetrySnapshot.fmtClockValue(s.gpuClockMHz),
                        ArgusTelemetrySnapshot.fmtClockUnit(s.gpuClockMHz),
                        "GPU", "2.99", "GHz", COLOR_GPU, s.getHistory(ArgusTelemetrySnapshot.MetricKey.GPU_CLOCK), 0f, Float.NaN) : null,
                cfg.showGpuPower ? cell("功耗", ArgusTelemetrySnapshot.fmtInt(s.gpuPowerW), "W",
                        "功耗", "199", "W", COLOR_GPU, s.getHistory(ArgusTelemetrySnapshot.MetricKey.GPU_POWER), 0f, Float.NaN) : null
        );

        // Optional Extra Column(s): GPU Temp, CPU Clock, CPU Power, Disk Temp
        List<MetricCell> extras = new ArrayList<>();
        if (cfg.showGpuTemp) {
            extras.add(cell("G温", ArgusTelemetrySnapshot.fmtInt(s.gpuTempC), "°C",
                    "G温", "99", "°C", COLOR_GPU, s.getHistory(ArgusTelemetrySnapshot.MetricKey.GPU_TEMP), 25f, 100f));
        }
        if (cfg.showCpuClock) {
            extras.add(cell("C频", ArgusTelemetrySnapshot.fmtClockValue(s.cpuClockMHz),
                    ArgusTelemetrySnapshot.fmtClockUnit(s.cpuClockMHz),
                    "C频", "5.50", "GHz", COLOR_CPU, s.getHistory(ArgusTelemetrySnapshot.MetricKey.CPU_CLOCK), 0f, Float.NaN));
        }
        if (cfg.showCpuPower) {
            extras.add(cell("C功", ArgusTelemetrySnapshot.fmtInt(s.cpuPowerW), "W",
                    "C功", "150", "W", COLOR_CPU, s.getHistory(ArgusTelemetrySnapshot.MetricKey.CPU_POWER), 0f, Float.NaN));
        }
        if (cfg.showDiskTemp) {
            extras.add(cell("硬盘", ArgusTelemetrySnapshot.fmtInt(s.diskTempC), "°C",
                    "硬盘", "85", "°C", COLOR_DISK, s.getHistory(ArgusTelemetrySnapshot.MetricKey.DISK_TEMP), 20f, 80f));
        }
        for (int i = 0; i < extras.size(); i += 2) {
            MetricCell top = extras.get(i);
            MetricCell bot = (i + 1 < extras.size()) ? extras.get(i + 1) : null;
            addPairedColumn(canvas, cols, top, bot);
        }

        return cols;
    }

    private static void addPairedColumn(DrawCanvas canvas, List<MetricColumn> cols, MetricCell first, MetricCell second) {
        if (first == null && second == null) return;
        MetricCell top = first != null ? first : second;
        MetricCell bottom = (first != null && second != null) ? second : null;
        int w = measureCellWidth(canvas, top);
        if (bottom != null) {
            w = Math.max(w, measureCellWidth(canvas, bottom));
        }
        cols.add(new MetricColumn(top, bottom, w));
    }

    private static int measureCellWidth(DrawCanvas canvas, MetricCell cell) {
        int actual = canvas.textWidth(cell.label) + 4 + canvas.textWidth(cell.value)
                + (cell.unit.isEmpty() ? 0 : (cell.unit.equals("%") ? 0 : 1) + canvas.textWidth(cell.unit));
        int sample = canvas.textWidth(cell.sampleLabel) + 4 + canvas.textWidth(cell.sampleVal)
                + (cell.sampleUnit.isEmpty() ? 0 : (cell.sampleUnit.equals("%") ? 0 : 1) + canvas.textWidth(cell.sampleUnit));
        return Math.max(actual, sample);
    }

    private static List<TextLine> buildPlainTextLines(ArgusOverlayConfig cfg, ArgusTelemetrySnapshot s, boolean connected) {
        List<TextLine> lines = new ArrayList<>();
        if (!connected) {
            TextLine l = new TextLine();
            String msg = (s != null && s.statusMessage != null && !s.statusMessage.isEmpty())
                    ? s.statusMessage : "Argus 未连接";
            l.add(msg, COLOR_WARN);
            lines.add(l);
            return lines;
        }

        // Line 1: CPU + Memory
        TextLine line1 = new TextLine();
        if (cfg.showCpuUsage || cfg.showCpuTemp || cfg.showCpuClock || cfg.showCpuPower) {
            line1.add("CPU", COLOR_CPU);
            if (cfg.showCpuUsage) line1.add(" " + ArgusTelemetrySnapshot.fmtInt(s.cpuUsagePercent) + "%", COLOR_VALUE);
            if (cfg.showCpuTemp) line1.add(" " + ArgusTelemetrySnapshot.fmtInt(s.cpuTempC) + "°C", COLOR_VALUE);
            if (cfg.showCpuClock) line1.add(" " + ArgusTelemetrySnapshot.fmtClockValue(s.cpuClockMHz) + ArgusTelemetrySnapshot.fmtClockUnit(s.cpuClockMHz), COLOR_VALUE);
            if (cfg.showCpuPower) line1.add(" " + ArgusTelemetrySnapshot.fmtInt(s.cpuPowerW) + "W", COLOR_VALUE);
        }
        if (cfg.showMemoryUsed || cfg.showMemoryTemp) {
            if (!line1.segments.isEmpty()) line1.add(" | ", COLOR_SEP);
            line1.add("内存", COLOR_MEM);
            if (cfg.showMemoryUsed) line1.add(" " + ArgusTelemetrySnapshot.fmtOneDecimal(s.memUsedGiB) + "GB", COLOR_VALUE);
            if (cfg.showMemoryTemp) line1.add(" " + ArgusTelemetrySnapshot.fmtInt(s.memTempC) + "°C", COLOR_VALUE);
        }
        if (!line1.segments.isEmpty()) lines.add(line1);

        // Line 2: GPU + Disk
        TextLine line2 = new TextLine();
        if (cfg.showGpuUsage || cfg.showVramUsage || cfg.showGpuClock || cfg.showGpuPower || cfg.showGpuTemp) {
            line2.add("GPU", COLOR_GPU);
            if (cfg.showGpuUsage) line2.add(" " + ArgusTelemetrySnapshot.fmtInt(s.gpuUsagePercent) + "%", COLOR_VALUE);
            if (cfg.showVramUsage) {
                line2.add(" 显存", COLOR_GPU);
                line2.add(" " + ArgusTelemetrySnapshot.fmtInt(s.vramUsedPercent) + "%", COLOR_VALUE);
            }
            if (cfg.showGpuClock) line2.add(" " + ArgusTelemetrySnapshot.fmtClockValue(s.gpuClockMHz) + ArgusTelemetrySnapshot.fmtClockUnit(s.gpuClockMHz), COLOR_VALUE);
            if (cfg.showGpuPower) line2.add(" " + ArgusTelemetrySnapshot.fmtInt(s.gpuPowerW) + "W", COLOR_VALUE);
            if (cfg.showGpuTemp) line2.add(" " + ArgusTelemetrySnapshot.fmtInt(s.gpuTempC) + "°C", COLOR_VALUE);
        }
        if (cfg.showDiskTemp) {
            if (!line2.segments.isEmpty()) line2.add(" | ", COLOR_SEP);
            line2.add("硬盘", COLOR_DISK);
            line2.add(" " + ArgusTelemetrySnapshot.fmtInt(s.diskTempC) + "°C", COLOR_VALUE);
        }
        if (!line2.segments.isEmpty()) lines.add(line2);

        if (lines.isEmpty()) {
            TextLine empty = new TextLine();
            empty.add("Argus: 未启用指标", COLOR_WARN);
            lines.add(empty);
        }
        return lines;
    }

    private static int measureTextLine(DrawCanvas canvas, TextLine line) {
        int w = 0;
        for (TextSeg seg : line.segments) {
            w += canvas.textWidth(seg.text);
        }
        return w;
    }

    private static MetricCell cell(
            String label, String value, String unit,
            String sampleLabel, String sampleVal, String sampleUnit,
            int color, float[] history, float minScale, float maxScale
    ) {
        return new MetricCell(label, value, unit, sampleLabel, sampleVal, sampleUnit, color, history, minScale, maxScale);
    }

    private static final class MetricCell {
        final String label;
        final String value;
        final String unit;
        final String sampleLabel;
        final String sampleVal;
        final String sampleUnit;
        final int accentColor;
        final float[] history;
        final float minScale;
        final float maxScale;

        MetricCell(String label, String value, String unit,
                   String sampleLabel, String sampleVal, String sampleUnit,
                   int accentColor, float[] history, float minScale, float maxScale) {
            this.label = label;
            this.value = value;
            this.unit = unit;
            this.sampleLabel = sampleLabel;
            this.sampleVal = sampleVal;
            this.sampleUnit = sampleUnit;
            this.accentColor = accentColor;
            this.history = history;
            this.minScale = minScale;
            this.maxScale = maxScale;
        }
    }

    private static final class MetricColumn {
        final MetricCell top;
        final MetricCell bottom;
        final int width;

        MetricColumn(MetricCell top, MetricCell bottom, int width) {
            this.top = top;
            this.bottom = bottom;
            this.width = width;
        }
    }

    private static final class TextSeg {
        final String text;
        final int color;

        TextSeg(String text, int color) {
            this.text = text;
            this.color = color;
        }
    }

    private static final class TextLine {
        final List<TextSeg> segments = new ArrayList<>();

        void add(String text, int color) {
            segments.add(new TextSeg(text, color));
        }
    }
}
