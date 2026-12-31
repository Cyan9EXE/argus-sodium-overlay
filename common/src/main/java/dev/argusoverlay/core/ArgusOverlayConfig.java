package dev.argusoverlay.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

public class ArgusOverlayConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public enum OverlayStyle {
        ARGUS_COMPACT("argusoverlay.option.style.argus_compact"),
        SODIUM_TEXT("argusoverlay.option.style.sodium_text");

        private final String translationKey;

        OverlayStyle(String translationKey) {
            this.translationKey = translationKey;
        }

        public String getTranslationKey() {
            return translationKey;
        }

        public OverlayStyle next() {
            OverlayStyle[] values = values();
            return values[(ordinal() + 1) % values.length];
        }
    }

    public enum PositionMode {
        FOLLOW_SODIUM_EXTRA("argusoverlay.option.position_mode.follow_sodium_extra"),
        CUSTOM_ANCHOR("argusoverlay.option.position_mode.custom");

        private final String translationKey;

        PositionMode(String translationKey) {
            this.translationKey = translationKey;
        }

        public String getTranslationKey() {
            return translationKey;
        }
    }

    public enum AnchorCorner {
        TOP_LEFT("argusoverlay.option.anchor.top_left"),
        TOP_RIGHT("argusoverlay.option.anchor.top_right"),
        BOTTOM_LEFT("argusoverlay.option.anchor.bottom_left"),
        BOTTOM_RIGHT("argusoverlay.option.anchor.bottom_right");

        private final String translationKey;

        AnchorCorner(String translationKey) {
            this.translationKey = translationKey;
        }

        public String getTranslationKey() {
            return translationKey;
        }

        public AnchorCorner next() {
            AnchorCorner[] values = values();
            return values[(ordinal() + 1) % values.length];
        }
    }

    public volatile boolean enabled = true;
    public OverlayStyle style = OverlayStyle.ARGUS_COMPACT;
    public PositionMode positionMode = PositionMode.FOLLOW_SODIUM_EXTRA;
    public AnchorCorner anchor = AnchorCorner.BOTTOM_LEFT;

    public int offsetX = 4;
    public int offsetY = 4;
    public int fontScalePercent = 100;

    public boolean showSparklines = true;
    public boolean showCardBackground = true;
    public int backgroundOpacityPercent = 72;
    public boolean coloredText = true;
    public boolean hideInF3 = true;

    public volatile int refreshIntervalMs = 1000;
    public volatile int gpuIndex = -1; // -1 = auto discrete GPU
    public volatile String argusExecutablePath = "";

    // Default 7 metrics matching Argus taskbarMonitor
    public boolean showCpuUsage = true;
    public boolean showCpuTemp = true;
    public boolean showMemoryUsed = true;
    public boolean showGpuUsage = true;
    public boolean showVramUsage = true;
    public boolean showGpuClock = true;
    public boolean showGpuPower = true;

    // Additional optional Argus sensors (default OFF)
    public boolean showGpuTemp = false;
    public boolean showCpuClock = false;
    public boolean showCpuPower = false;
    public boolean showMemoryTemp = false;
    public boolean showDiskTemp = false;

    private transient Path filePath;
    private final transient Object saveLock = new Object();

    public void setFilePath(Path filePath) {
        this.filePath = filePath;
    }

    public Path getFilePath() {
        return filePath;
    }

    public static ArgusOverlayConfig load(Path path) {
        ArgusOverlayConfig config = null;
        if (Files.exists(path)) {
            try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                config = GSON.fromJson(reader, ArgusOverlayConfig.class);
            } catch (Exception ignored) {
                config = null;
            }
        }
        // Fallback to temp file if main file was empty/corrupted
        if (config == null) {
            Path tmp = path.resolveSibling(path.getFileName().toString() + ".tmp");
            if (Files.exists(tmp)) {
                try (Reader reader = Files.newBufferedReader(tmp, StandardCharsets.UTF_8)) {
                    config = GSON.fromJson(reader, ArgusOverlayConfig.class);
                } catch (Exception ignored) {
                    config = null;
                }
            }
        }
        boolean createdNew = (config == null);
        if (config == null) {
            config = new ArgusOverlayConfig();
        }
        config.setFilePath(path);
        config.sanitize();
        if (createdNew || !Files.exists(path)) {
            config.save();
        }
        return config;
    }

    public void sanitize() {
        if (style == null) style = OverlayStyle.ARGUS_COMPACT;
        if (positionMode == null) positionMode = PositionMode.FOLLOW_SODIUM_EXTRA;
        if (anchor == null) anchor = AnchorCorner.BOTTOM_LEFT;
        if (argusExecutablePath == null) argusExecutablePath = "";

        fontScalePercent = clamp(fontScalePercent, 50, 300);
        // snap to 5% step for clean scaling
        fontScalePercent = Math.round(fontScalePercent / 5.0f) * 5;
        fontScalePercent = clamp(fontScalePercent, 50, 300);

        offsetX = clamp(offsetX, 0, 3840);
        offsetY = clamp(offsetY, 0, 2160);
        backgroundOpacityPercent = clamp(backgroundOpacityPercent, 0, 100);
        backgroundOpacityPercent = Math.round(backgroundOpacityPercent / 5.0f) * 5;
        backgroundOpacityPercent = clamp(backgroundOpacityPercent, 0, 100);
        refreshIntervalMs = clamp(refreshIntervalMs, 250, 5000);
        refreshIntervalMs = Math.round(refreshIntervalMs / 250.0f) * 250;
        refreshIntervalMs = clamp(refreshIntervalMs, 250, 5000);
        gpuIndex = clamp(gpuIndex, -1, 7);
    }

    public void save() {
        Path target = filePath;
        if (target == null) return;
        synchronized (saveLock) {
            sanitize();
            try {
                Path parent = target.getParent();
                if (parent != null) {
                    Files.createDirectories(parent);
                }
                Path tmp = target.resolveSibling(target.getFileName().toString() + ".tmp");
                try (Writer writer = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
                    GSON.toJson(this, writer);
                    writer.flush();
                }
                try {
                    Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                } catch (AtomicMoveNotSupportedException e) {
                    Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
                }
            } catch (IOException ignored) {
            }
        }
    }

    public void resetPosition() {
        this.positionMode = PositionMode.FOLLOW_SODIUM_EXTRA;
        this.anchor = AnchorCorner.BOTTOM_LEFT;
        this.offsetX = 4;
        this.offsetY = 4;
        this.fontScalePercent = 100;
    }

    public float getFontScale() {
        return fontScalePercent / 100.0f;
    }

    public boolean anyMetricEnabled() {
        return showCpuUsage || showCpuTemp || showMemoryUsed || showGpuUsage
                || showVramUsage || showGpuClock || showGpuPower
                || showGpuTemp || showCpuClock || showCpuPower
                || showMemoryTemp || showDiskTemp;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
