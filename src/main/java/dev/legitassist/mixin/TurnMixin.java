package dev.legitassist.mixin;

import dev.legitassist.Freecam;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** In Freecam the mouse turns the camera instead of the player. */
@Mixin(Entity.class)
public abstract class TurnMixin {
    @Inject(method = "turn", at = @At("HEAD"), cancellable = true)
    private void legitassist$turn(double yaw, double pitch, CallbackInfo ci) {
        if (Freecam.active() && (Object) this == Minecraft.getInstance().player) {
            Freecam.turn(yaw, pitch);
            ci.cancel();
        }
    }
}
