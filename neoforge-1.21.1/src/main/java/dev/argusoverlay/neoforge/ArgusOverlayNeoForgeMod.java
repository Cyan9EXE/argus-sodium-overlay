package dev.argusoverlay.neoforge;

import com.mojang.blaze3d.platform.InputConstants;
import dev.argusoverlay.core.ArgusOverlayConfig;
import dev.argusoverlay.core.ArgusOverlayCore;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;

@Mod(value = ArgusOverlayCore.MOD_ID, dist = Dist.CLIENT)
public final class ArgusOverlayNeoForgeMod {
    private KeyMapping openEditorKey;
    private KeyMapping toggleOverlayKey;

    public ArgusOverlayNeoForgeMod(IEventBus modEventBus) {
        ArgusOverlayCore.init(FMLPaths.CONFIGDIR.get());
        modEventBus.addListener(this::onRegisterKeyMappings);
        NeoForge.EVENT_BUS.addListener(this::onClientTick);
    }

    private void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        openEditorKey = new KeyMapping(
                "key.argusoverlay.open_editor",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_F8,
                "key.categories.argusoverlay"
        );
        toggleOverlayKey = new KeyMapping(
                "key.argusoverlay.toggle_overlay",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_UNKNOWN,
                "key.categories.argusoverlay"
        );
        event.register(openEditorKey);
        event.register(toggleOverlayKey);
    }

    private void onClientTick(ClientTickEvent.Post event) {
        Minecraft client = Minecraft.getInstance();
        if (openEditorKey != null) {
            while (openEditorKey.consumeClick()) {
                if (client.screen == null) {
                    client.setScreen(new ArgusHudEditorScreen(null));
                }
            }
        }
        if (toggleOverlayKey != null) {
            while (toggleOverlayKey.consumeClick()) {
                ArgusOverlayConfig cfg = ArgusOverlayCore.config();
                cfg.enabled = !cfg.enabled;
                cfg.save();
            }
        }
    }
}
