package dev.legitassist;

import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;

/** Attacks the player under the crosshair when the hit is ready. */
public final class TriggerBot {
    private static long readySince;
    private static long delay;
    private static int releaseTicks;

    private TriggerBot() {}

    public static void tick(Minecraft client) {
        // Give the movement keys back after a sprint reset.
        if (releaseTicks > 0 && --releaseTicks == 0) KeyMapping.setAll();

        LocalPlayer self = client.player;
        if (!Setting.TRIGGER.on() || Freecam.active() || self == null || client.gui.screen() != null) {
            readySince = 0;
            return;
        }
        String block = null;
        if (self.isUsingItem()) block = "используется предмет";
        else if (Setting.TRIG_WEAPON.on() && !LegitAssistConfig.holdsWeapon(self)) block = "в руке не меч/топор";
        else if (!(client.hitResult instanceof EntityHitResult hit)) block = "нет цели под прицелом";
        else if (!(hit.getEntity() instanceof LivingEntity target)
                || !(target instanceof Player || Setting.TRIG_MOBS.on())) block = "тип цели отключён";
        else if (!target.isAlive() || target.isSpectator()) block = "цель мертва или наблюдатель";
        else if (self.isAlliedTo(target) || (target instanceof Player p && Friends.is(p))) block = "союзник или друг";
        else if (target.isInvisible() && !Setting.TRIG_INVIS.on()) block = "цель невидима";
        else if (self.getEyePosition().distanceTo(hit.getLocation()) > Setting.RANGE.value) block = "далеко";
        else if (self.getAttackStrengthScale(0.5F) * 100 < Setting.CHARGE.value) block = "удар не заряжен";
        if (block != null) {
            debug(self, block);
            readySince = 0;
            return;
        }

        boolean canCrit = !self.isInWater() && !self.onClimbable() && !self.isPassenger()
                && !self.hasEffect(MobEffects.BLINDNESS);
        boolean airborne = !self.onGround() && canCrit;
        boolean falling = airborne && self.fallDistance > 0 && self.getDeltaMovement().y < 0;
        int mode = Setting.MODE.index();

        // Crits only: wait for the fall. Smart: hit on the ground, but wait for the fall after a jump.
        if ((mode == 0 && !falling) || (mode == 1 && airborne && !falling)) {
            debug(self, "режим ждёт падения для крита");
            return;
        }

        // A sprinting hit cannot crit: let go of forward and hit on a later tick.
        if (falling && self.isSprinting() && mode != 2) {
            if (Setting.SPRINT_RESET.on()) {
                client.options.keyUp.setDown(false);
                client.options.keySprint.setDown(false);
                self.setSprinting(false);
                releaseTicks = 2;
                return;
            }
            if (mode == 0) return;
        }

        long now = System.currentTimeMillis();
        if (readySince == 0) {
            double min = Setting.DELAY_MIN.value;
            double max = Math.max(min, Setting.DELAY_MAX.value);
            readySince = now;
            delay = (long) (min + Math.random() * (max - min));
        }
        if (now - readySince < delay) return;

        KeyMapping.click(KeyMappingHelper.getBoundKeyOf(client.options.keyAttack));
        readySince = 0;
    }

    private static void debug(LocalPlayer self, String reason) {
        if (Setting.TRIG_DEBUG.on()) self.sendOverlayMessage(Component.literal("Триггер: " + reason));
    }
}
