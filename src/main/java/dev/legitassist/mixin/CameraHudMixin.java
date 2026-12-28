package dev.legitassist.mixin;

import dev.legitassist.Freecam;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Hud;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Hotbar and health keep showing the real player. */
@Mixin(Hud.class)
public abstract class CameraHudMixin {
    @Inject(method = "getCameraPlayer", at = @At("HEAD"), cancellable = true)
    private void legitassist$player(CallbackInfoReturnable<Player> cir) {
        if (Freecam.active()) cir.setReturnValue(Minecraft.getInstance().player);
    }
}
