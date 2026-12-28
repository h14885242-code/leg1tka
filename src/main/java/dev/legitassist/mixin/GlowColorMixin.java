package dev.legitassist.mixin;

import dev.legitassist.Friends;
import dev.legitassist.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Chosen color for the ESP body outline. */
@Mixin(Entity.class)
public abstract class GlowColorMixin {
    @Inject(method = "getTeamColor", at = @At("HEAD"), cancellable = true)
    private void legitassist$color(CallbackInfoReturnable<Integer> cir) {
        if (Setting.ESP.on() && Setting.OUTLINE.on() && Setting.ESP_TYPE.index() == 0 && (Object) this instanceof Player player
                && player != Minecraft.getInstance().player) {
            int color = Friends.is(player) ? Friends.COLOR : Setting.OUTLINE_COLOR.color();
            cir.setReturnValue(color & 0xFFFFFF);
        }
    }
}
