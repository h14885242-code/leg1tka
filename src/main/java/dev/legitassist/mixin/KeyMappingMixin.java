package dev.legitassist.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import dev.legitassist.Binds;
import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyMapping.class)
public abstract class KeyMappingMixin {
    @Inject(method = "set", at = @At("HEAD"))
    private static void legitassist$set(InputConstants.Key key, boolean down, CallbackInfo ci) {
        String name = key.getName();
        if (!name.startsWith("key.mouse.")) return;
        if (down) Binds.MOUSE.add(name);
        else Binds.MOUSE.remove(name);
    }
}
