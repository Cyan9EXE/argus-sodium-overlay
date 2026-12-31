package dev.argusoverlay.forge;

import com.mojang.blaze3d.platform.InputConstants;
import dev.argusoverlay.core.ArgusOverlayConfig;
import dev.argusoverlay.core.ArgusOverlayCore;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.fml.loading.FMLPaths;
import org.embeddedt.embeddium.api.OptionGUIConstructionEvent;
import org.lwjgl.glfw.GLFW;

@Mod(ArgusOverlayCore.MOD_ID)
public final class ArgusOverlayForgeMod {
    private KeyMapping openEditorKey;
    private KeyMapping toggleOverlayKey;

    public ArgusOverlayForgeMod() {
        if (FMLEnvironment.dist == Dist.CLIENT) {
            initClient();
        }
    }

    private void initClient() {
        ArgusOverlayCore.init(FMLPaths.CONFIGDIR.get());

        OptionGUIConstructionEvent.BUS.addListener(event -> event.addPage(ArgusOptionPage.create()));

        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        modBus.addListener(this::onRegisterKeyMappings);
        MinecraftForge.EVENT_BUS.addListener(this::onClientTick);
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

    private void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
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
