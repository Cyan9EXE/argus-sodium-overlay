package dev.argusoverlay.core;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Safely keeps Sodium 0.8+/0.9+ ConfigManager cached option states synchronized with
 * direct edits made inside ArgusHudEditorScreen (e.g. dragging or wheel-scaling).
 * Silently no-ops on Sodium 0.5-0.7 / Embeddium where ConfigManager does not exist.
 */
public final class SodiumConfigSync {
    private SodiumConfigSync() {
    }

    public static void flushPendingBeforeEditor() {
        try {
            Object cfg = getSodiumConfig();
            if (cfg == null) return;
            Method anyChanged = cfg.getClass().getMethod("anyOptionChanged");
            if (Boolean.TRUE.equals(anyChanged.invoke(cfg))) {
                Method applyAll = cfg.getClass().getMethod("applyAllOptions");
                applyAll.invoke(cfg);
            }
        } catch (Throwable ignored) {
        }
    }

    public static void refreshBindingsFromConfig() {
        try {
            Object cfg = getSodiumConfig();
            if (cfg == null) return;
            Method anyChanged = cfg.getClass().getMethod("anyOptionChanged");
            if (!Boolean.TRUE.equals(anyChanged.invoke(cfg))) {
                Method resetAll = cfg.getClass().getMethod("resetAllOptionsFromBindings");
                resetAll.invoke(cfg);
            }
        } catch (Throwable ignored) {
        }
    }

    private static Object getSodiumConfig() throws Exception {
        Class<?> mgr = Class.forName("net.caffeinemc.mods.sodium.client.config.ConfigManager");
        Field field = mgr.getField("CONFIG");
        return field.get(null);
    }
}
