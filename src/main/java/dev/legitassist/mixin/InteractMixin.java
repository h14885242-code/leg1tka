package dev.legitassist.mixin;

import dev.legitassist.Freecam;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** No attacking or block picking from the detached camera. */
@Mixin(Minecraft.class)
public abstract class InteractMixin {
    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void legitassist$attack(CallbackInfoReturnable<Boolean> cir) {
        if (Freecam.active()) cir.setReturnValue(false);
    }

    @Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
    private void legitassist$mine(CallbackInfo ci) {
        if (Freecam.active()) ci.cancel();
    }

    @Inject(method = "pickBlockOrEntity", at = @At("HEAD"), cancellable = true)
    private void legitassist$pick(CallbackInfo ci) {
        if (Freecam.active()) ci.cancel();
    }
}
