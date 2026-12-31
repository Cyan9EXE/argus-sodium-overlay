package dev.argusoverlay.fabric;

import dev.argusoverlay.core.ArgusOverlayConfig;
import dev.argusoverlay.core.ArgusOverlayCore;
import dev.argusoverlay.core.DrawCanvas;
import dev.argusoverlay.core.OverlayLayoutEngine;
import me.flashyreese.mods.sodiumextra.client.SodiumExtraClientMod;
import me.flashyreese.mods.sodiumextra.client.config.SodiumExtraGameOptions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;

public final class SodiumExtraBridge {
    private SodiumExtraBridge() {
    }

    public static Screen getScreen(Minecraft mc) {
        return mc.gui != null ? mc.gui.screen() : null;
    }

    public static void setScreen(Minecraft mc, Screen screen) {
        if (mc.gui != null) {
            mc.gui.setScreen(screen);
        }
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

    public static void renderInGameHud(GuiGraphicsExtractor graphics, int extraLineCount) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.gui == null) return;
        if (mc.gui.screen() instanceof ArgusHudEditorScreen) return;
        if (mc.gui.hud.isHidden()) return;

        ArgusOverlayConfig cfg = ArgusOverlayCore.config();
        if (!cfg.enabled) return;
        if (cfg.hideInF3 && mc.debugEntries.isOverlayVisible()) return;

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
