package dev.legitassist.mixin;

import dev.legitassist.Freecam;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The player keeps ticking and sending its position while the camera is elsewhere. */
@Mixin(LocalPlayer.class)
public abstract class LocalPlayerMixin {
    @Inject(method = "isControlledCamera", at = @At("HEAD"), cancellable = true)
    private void legitassist$controlled(CallbackInfoReturnable<Boolean> cir) {
        if (Freecam.active()) cir.setReturnValue(true);
    }
}
