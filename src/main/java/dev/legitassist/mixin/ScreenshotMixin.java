package dev.legitassist.mixin;

import com.mojang.blaze3d.pipeline.RenderTarget;
import dev.legitassist.CleanShot;
import net.minecraft.client.Screenshot;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.io.File;
import java.util.function.Consumer;

/** Clean F2 screenshots. */
@Mixin(Screenshot.class)
public abstract class ScreenshotMixin {
    @Inject(method = "grab(Ljava/io/File;Lcom/mojang/blaze3d/pipeline/RenderTarget;Ljava/util/function/Consumer;)V",
            at = @At("HEAD"), cancellable = true, require = 0)
    private static void legitassist$grab(File directory, RenderTarget target, Consumer<Component> message,
                                         CallbackInfo ci) {
        if (CleanShot.intercept(directory, target, message)) ci.cancel();
    }
}
