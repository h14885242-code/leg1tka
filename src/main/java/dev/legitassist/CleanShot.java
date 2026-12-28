package dev.legitassist;

import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.Screenshot;
import net.minecraft.network.chat.Component;

import java.io.File;
import java.util.function.Consumer;

/** F2 takes the picture a few frames later, with the client's visuals hidden. */
public final class CleanShot {
    private static boolean hiding, replaying;
    private static int frames;
    private static long since;
    private static File directory;
    private static RenderTarget target;
    private static Consumer<Component> message;

    private CleanShot() {}

    public static boolean hiding() {
        return hiding;
    }

    /** Called by the mixin. Returns true if the screenshot is postponed. */
    public static boolean intercept(File dir, RenderTarget renderTarget, Consumer<Component> receiver) {
        if (replaying || !Setting.CLEAN_SHOT.on()) return false;
        directory = dir;
        target = renderTarget;
        message = receiver;
        hiding = true;
        frames = 0;
        since = System.currentTimeMillis();
        return true;
    }

    public static void frame() {
        if (hiding) frames++;
    }

    public static void tick() {
        // The time limit covers a hidden HUD (F1), when no frames are counted.
        if (!hiding || (frames < 3 && System.currentTimeMillis() - since < 500)) return;
        replaying = true;
        try {
            Screenshot.grab(directory, target, message);
        } finally {
            replaying = false;
            hiding = false;
        }
    }
}
