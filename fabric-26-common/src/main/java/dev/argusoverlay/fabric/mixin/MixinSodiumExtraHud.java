package dev.argusoverlay.fabric.mixin;

import dev.argusoverlay.fabric.SodiumExtraBridge;
import me.flashyreese.mods.sodiumextra.client.gui.SodiumExtraHud;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(value = SodiumExtraHud.class, remap = false)
public class MixinSodiumExtraHud {
    @Shadow
    private List<Component> textList;

    @Inject(method = "onHudRender", at = @At("TAIL"))
    private void argusoverlay$onHudRender(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
        SodiumExtraBridge.renderInGameHud(graphics, this.textList != null ? this.textList.size() : 0);
    }
}
