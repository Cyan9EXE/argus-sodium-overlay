package dev.argusoverlay.fabric;

import com.mojang.blaze3d.platform.InputConstants;
import dev.argusoverlay.core.ArgusOverlayConfig;
import dev.argusoverlay.core.ArgusOverlayCore;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.glfw.GLFW;

public final class ArgusOverlayMod implements ClientModInitializer {
    private static final KeyMapping.Category KEY_CATEGORY = KeyMapping.Category.register(
            ResourceLocation.fromNamespaceAndPath(ArgusOverlayCore.MOD_ID, "main")
    );

    private KeyMapping openEditorKey;
    private KeyMapping toggleOverlayKey;

    @Override
    public void onInitializeClient() {
        ArgusOverlayCore.init(FabricLoader.getInstance().getConfigDir());

        openEditorKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.argusoverlay.open_editor",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_F8,
                KEY_CATEGORY
        ));
        toggleOverlayKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.argusoverlay.toggle_overlay",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_UNKNOWN,
                KEY_CATEGORY
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openEditorKey.consumeClick()) {
                if (client.screen == null) {
                    client.setScreen(new ArgusHudEditorScreen(null));
                }
            }
            while (toggleOverlayKey.consumeClick()) {
                ArgusOverlayConfig cfg = ArgusOverlayCore.config();
                cfg.enabled = !cfg.enabled;
                cfg.save();
            }
        });
    }
}
