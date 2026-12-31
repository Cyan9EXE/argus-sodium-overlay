package dev.argusoverlay.fabric;

import com.mojang.blaze3d.platform.InputConstants;
import dev.argusoverlay.core.ArgusOverlayConfig;
import dev.argusoverlay.core.ArgusOverlayCore;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

public final class ArgusOverlayMod implements ClientModInitializer {
    private static final KeyMapping.Category KEY_CATEGORY = KeyMapping.Category.register(
            Identifier.fromNamespaceAndPath(ArgusOverlayCore.MOD_ID, "main")
    );

    private KeyMapping openEditorKey;
    private KeyMapping toggleOverlayKey;

    @Override
    public void onInitializeClient() {
        ArgusOverlayCore.init(FabricLoader.getInstance().getConfigDir());

        openEditorKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.argusoverlay.open_editor",
                InputConstants.KEY_F8,
                KEY_CATEGORY
        ));
        toggleOverlayKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.argusoverlay.toggle_overlay",
                InputConstants.UNKNOWN.getValue(),
                KEY_CATEGORY
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openEditorKey.consumeClick()) {
                if (SodiumExtraBridge.getScreen(client) == null) {
                    SodiumExtraBridge.setScreen(client, new ArgusHudEditorScreen(null));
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
