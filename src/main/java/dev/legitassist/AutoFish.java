package dev.legitassist;

import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.FishingRodItem;

import java.lang.reflect.Field;

/** Reels in when the bobber reports a bite, then casts again. No timed or random clicking. */
public final class AutoFish {
    private static Field biting;
    private static long reelAt, castAt;

    private AutoFish() {}

    public static void tick(Minecraft client) {
        LocalPlayer player = client.player;
        if (!Setting.FISH.on() || player == null || client.gui.screen() != null || Freecam.active()
                || !(player.getMainHandItem().getItem() instanceof FishingRodItem)) {
            reelAt = castAt = 0;
            return;
        }
        long now = System.currentTimeMillis();
        FishingHook hook = player.fishing;

        if (hook == null) {
            reelAt = 0;
            // Cast again only after this module reeled in.
            if (castAt != 0 && now >= castAt) {
                castAt = 0;
                use(client, "заброс");
            }
            return;
        }
        if (reelAt == 0 && castAt == 0 && isBiting(client, hook)) {
            reelAt = now + (long) Setting.FISH_REEL.value;
        }
        if (reelAt != 0 && now >= reelAt) {
            reelAt = 0;
            castAt = now + (long) Setting.FISH_CAST.value;
            use(client, "подсечка");
        }
    }

    /** The bite flag is synced from the server but has no public getter. */
    private static boolean isBiting(Minecraft client, FishingHook hook) {
        try {
            if (biting == null) {
                biting = FishingHook.class.getDeclaredField("biting");
                biting.setAccessible(true);
            }
            return biting.getBoolean(hook);
        } catch (ReflectiveOperationException e) {
            Setting.FISH.value = 0;
            client.player.sendOverlayMessage(Component.literal("AutoFish не поддерживается этой версией"));
            return false;
        }
    }

    private static void use(Minecraft client, String action) {
        KeyMapping.click(KeyMappingHelper.getBoundKeyOf(client.options.keyUse));
        if (Setting.FISH_NOTIFY.on()) {
            client.player.sendOverlayMessage(Component.literal("AutoFish: " + action));
        }
    }
}
