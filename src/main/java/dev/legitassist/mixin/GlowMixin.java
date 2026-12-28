package dev.legitassist.mixin;

import dev.legitassist.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** ESP outline: the game's own glowing effect, which follows the body shape. */
@Mixin(Minecraft.class)
public abstract class GlowMixin {
    @Inject(method = "shouldEntityAppearGlowing", at = @At("HEAD"), cancellable = true)
    private void legitassist$glow(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (Setting.ESP.on() && Setting.OUTLINE.on() && Setting.ESP_TYPE.index() == 0 && entity instanceof Player player
                && player != Minecraft.getInstance().player && !player.isSpectator()) {
            cir.setReturnValue(true);
        }
    }
}
