package dev.legitassist;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Selects the mace from the hotbar while falling onto a target. It never attacks by itself. */
public final class MaceHelper {
    private static LocalPlayer owner;
    private static int previousSlot = -1, maceSlot, lost;
    /** Set after the player changes the slot or there is no mace, until landing. */
    private static boolean blocked;

    private MaceHelper() {}

    public static boolean busy() {
        return previousSlot >= 0;
    }

    public static void tick(Minecraft client) {
        LocalPlayer self = client.player;
        // A new player object means death, respawn or another world.
        if (self != owner) {
            owner = self;
            previousSlot = -1;
            blocked = false;
        }
        if (self == null || client.level == null || !self.isAlive()) return;
        if (self.onGround()) blocked = false;
        if (client.gui.screen() != null) return;

        boolean enabled = Setting.MACE.on() && !Freecam.active();
        boolean falling = !self.onGround() && !self.isInWater() && !self.onClimbable()
                && self.fallDistance >= Setting.MACE_FALL.value && self.getDeltaMovement().y < 0;
        boolean active = enabled && falling && hasTarget(client, self);

        if (previousSlot >= 0) {
            if (self.getInventory().getSelectedSlot() != maceSlot) {
                // Someone else picked a slot: leave it alone.
                previousSlot = -1;
                blocked = true;
                return;
            }
            lost = active ? 0 : lost + 1;
            // A short wait, so the hit on landing is still made with the mace.
            if (lost > 8 || !enabled) {
                if (Setting.MACE_RESTORE.on()) self.getInventory().setSelectedSlot(previousSlot);
                previousSlot = -1;
            }
            return;
        }

        if (!active || blocked || !Setting.MACE_SWITCH.on() || FastUse.busy() || AutoTotem.busy()
                || self.isUsingItem() || self.getMainHandItem().is(Items.MACE)) return;
        for (int slot = 0; slot < 9; slot++) {
            if (!self.getInventory().getItem(slot).is(Items.MACE)) continue;
            previousSlot = self.getInventory().getSelectedSlot();
            maceSlot = slot;
            lost = 0;
            self.getInventory().setSelectedSlot(slot);
            return;
        }
        self.sendOverlayMessage(Component.literal("Нет булавы на хотбаре"));
        blocked = true;
    }

    private static boolean hasTarget(Minecraft client, LocalPlayer self) {
        for (AbstractClientPlayer target : client.level.players()) {
            if (target == self || !target.isAlive() || target.isSpectator()
                    || self.distanceTo(target) > Setting.MACE_RANGE.value
                    || (target.isInvisible() && !Setting.MACE_INVIS.on())) continue;
            boolean friend = Friends.is(target) || self.isAlliedTo(target);
            boolean bot = client.getConnection() != null
                    && client.getConnection().getPlayerInfo(target.getUUID()) == null;
            Setting type = friend ? Setting.MACE_FRIENDS : bot ? Setting.MACE_BOTS : Setting.MACE_PLAYERS;
            if (type.on() && aimedAt(client, self, target)) return true;
        }
        return false;
    }

    private static boolean aimedAt(Minecraft client, LocalPlayer self, Player target) {
        // Indexes of AimAssist points: head, neck, upper body, body.
        int mode = Setting.MACE_POINT.index();
        for (int i = 0; i < 4; i++) {
            if (mode != 4 && mode != i) continue;
            Vec3 point = AimAssist.pointAt(target, i == 3 ? 4 : i + 1);
            if (AimAssist.angleTo(self, point) > Setting.MACE_FOV.value / 2.0) continue;
            if (!Setting.MACE_VISIBLE.on() || client.level.clip(new ClipContext(self.getEyePosition(), point,
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, self)).getType() == HitResult.Type.MISS) {
                return true;
            }
        }
        return false;
    }
}
