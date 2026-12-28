package dev.legitassist;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;

/** A short soft tone: higher when a module turns on, lower when it turns off. */
public final class Sounds {
    private Sounds() {}

    public static void toggled(boolean on) {
        if (!Setting.SOUND.on()) return;
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(
                SoundEvents.NOTE_BLOCK_PLING.value(), on ? 1.6F : 1.1F,
                (float) (Setting.SOUND_VOLUME.value / 100.0)));
    }
}
