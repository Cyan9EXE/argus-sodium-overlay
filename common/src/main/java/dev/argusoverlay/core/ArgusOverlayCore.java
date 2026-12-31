package dev.argusoverlay.core;

import java.nio.file.Path;
import java.nio.file.Paths;

public final class ArgusOverlayCore {
    public static final String MOD_ID = "argusoverlay";

    private static volatile ArgusOverlayConfig config;
    private static volatile boolean explicitConfigDirInitialized = false;
    private static volatile ArgusMcpClient client;

    private ArgusOverlayCore() {
    }

    public static synchronized void init(Path configDir) {
        Path normalized = configDir.toAbsolutePath().normalize();
        Path cfgFile = normalized.resolve("argus-overlay.json");

        if (config != null) {
            if (!explicitConfigDirInitialized) {
                // Re-anchor to the authoritative loader config directory if fallback ran earlier
                Path existing = config.getFilePath();
                if (existing == null || !existing.toAbsolutePath().normalize().equals(cfgFile)) {
                    ArgusOverlayConfig reloaded = ArgusOverlayConfig.load(cfgFile);
                    copyFields(reloaded, config);
                    config.setFilePath(cfgFile);
                }
                explicitConfigDirInitialized = true;
            }
            return;
        }

        config = ArgusOverlayConfig.load(cfgFile);
        explicitConfigDirInitialized = true;
        client = new ArgusMcpClient(config);
        client.start();
    }

    public static ArgusOverlayConfig config() {
        if (config == null) {
            synchronized (ArgusOverlayCore.class) {
                if (config == null) {
                    Path cfgFile = Paths.get("config").toAbsolutePath().normalize().resolve("argus-overlay.json");
                    config = ArgusOverlayConfig.load(cfgFile);
                    client = new ArgusMcpClient(config);
                    client.start();
                }
            }
        }
        return config;
    }

    public static ArgusTelemetrySnapshot snapshot() {
        if (client == null) {
            config();
        }
        return client.getSnapshot();
    }

    public static void saveConfig() {
        config().save();
    }

    private static void copyFields(ArgusOverlayConfig src, ArgusOverlayConfig dst) {
        dst.enabled = src.enabled;
        dst.style = src.style;
        dst.positionMode = src.positionMode;
        dst.anchor = src.anchor;
        dst.offsetX = src.offsetX;
        dst.offsetY = src.offsetY;
        dst.fontScalePercent = src.fontScalePercent;
        dst.showSparklines = src.showSparklines;
        dst.showCardBackground = src.showCardBackground;
        dst.backgroundOpacityPercent = src.backgroundOpacityPercent;
        dst.coloredText = src.coloredText;
        dst.hideInF3 = src.hideInF3;
        dst.refreshIntervalMs = src.refreshIntervalMs;
        dst.gpuIndex = src.gpuIndex;
        dst.argusExecutablePath = src.argusExecutablePath;
        dst.showCpuUsage = src.showCpuUsage;
        dst.showCpuTemp = src.showCpuTemp;
        dst.showMemoryUsed = src.showMemoryUsed;
        dst.showGpuUsage = src.showGpuUsage;
        dst.showVramUsage = src.showVramUsage;
        dst.showGpuClock = src.showGpuClock;
        dst.showGpuPower = src.showGpuPower;
        dst.showGpuTemp = src.showGpuTemp;
        dst.showCpuClock = src.showCpuClock;
        dst.showCpuPower = src.showCpuPower;
        dst.showMemoryTemp = src.showMemoryTemp;
        dst.showDiskTemp = src.showDiskTemp;
        dst.sanitize();
    }
}
