package dev.argusoverlay.forge.mixin;

import dev.argusoverlay.forge.SodiumExtraBridge;
import me.flashyreese.mods.sodiumextra.client.gui.SodiumExtraHud;
import net.minecraft.network.chat.Component;
import net.minecraftforge.client.event.RenderGuiEvent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(value = SodiumExtraHud.class, remap = false)
public class MixinSodiumExtraHud {
    @Shadow
    @Final
    private static List<Component> TEXT_LIST;

    @Inject(method = "onHudRender", at = @At("TAIL"))
    private static void argusoverlay$onHudRender(RenderGuiEvent.Post event, CallbackInfo ci) {
        SodiumExtraBridge.renderInGameHud(event.getGuiGraphics(), TEXT_LIST != null ? TEXT_LIST.size() : 0);
    }
}
