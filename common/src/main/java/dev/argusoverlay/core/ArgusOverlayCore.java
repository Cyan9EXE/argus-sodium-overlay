package dev.argusoverlay.core;

import java.nio.file.Path;
import java.nio.file.Paths;

public final class ArgusOverlayCore {
    public static final String MOD_ID = "argusoverlay";

    private static volatile ArgusOverlayConfig config;
    private static volatile ArgusMcpClient client;

    private ArgusOverlayCore() {
    }

    public static synchronized void init(Path configDir) {
        if (config != null) return;
        Path cfgFile = configDir.resolve("argus-overlay.json");
        config = ArgusOverlayConfig.load(cfgFile);
        client = new ArgusMcpClient(config);
        client.start();
    }

    public static ArgusOverlayConfig config() {
        if (config == null) {
            init(Paths.get("config"));
        }
        return config;
    }

    public static ArgusTelemetrySnapshot snapshot() {
        if (client == null) {
            init(Paths.get("config"));
        }
        return client.getSnapshot();
    }

    public static void saveConfig() {
        config().save();
    }
}
