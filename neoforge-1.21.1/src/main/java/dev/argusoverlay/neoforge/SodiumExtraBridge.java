package dev.argusoverlay.neoforge;

import dev.argusoverlay.core.ArgusOverlayConfig;
import dev.argusoverlay.core.ArgusOverlayCore;
import dev.argusoverlay.core.DrawCanvas;
import dev.argusoverlay.core.OverlayLayoutEngine;
import me.flashyreese.mods.sodiumextra.client.SodiumExtraClientMod;
import me.flashyreese.mods.sodiumextra.client.config.SodiumExtraGameOptions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

public final class SodiumExtraBridge {
    private SodiumExtraBridge() {
    }

    public static DrawCanvas.SodiumExtraState readState(int activeLineCount) {
        try {
            SodiumExtraGameOptions opts = SodiumExtraClientMod.options();
            String corner = opts.extraSettings.overlayCorner != null ? opts.extraSettings.overlayCorner.name() : "BOTTOM_LEFT";
            String contrast = opts.extraSettings.textContrast != null ? opts.extraSettings.textContrast.name() : "SHADOW";
            return DrawCanvas.SodiumExtraState.parse(corner, contrast, activeLineCount);
        } catch (Throwable t) {
            return new DrawCanvas.SodiumExtraState(
                    DrawCanvas.SodiumExtraState.CORNER_BOTTOM_LEFT,
                    DrawCanvas.SodiumExtraState.CONTRAST_SHADOW,
                    activeLineCount
            );
        }
    }

    public static void renderInGameHud(GuiGraphics graphics, int extraLineCount) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.options == null) return;
        if (mc.screen instanceof ArgusHudEditorScreen) return;
        if (mc.options.hideGui) return;

        ArgusOverlayConfig cfg = ArgusOverlayCore.config();
        if (!cfg.enabled) return;
        if (cfg.hideInF3 && mc.getDebugOverlay().showDebugScreen()) return;

        int sw = mc.getWindow().getGuiScaledWidth();
        int sh = mc.getWindow().getGuiScaledHeight();
        OverlayLayoutEngine.render(
                new McDrawCanvas(graphics, mc.font),
                cfg,
                ArgusOverlayCore.snapshot(),
                readState(extraLineCount),
                sw,
                sh,
                false
        );
    }
}
