package dev.legitassist;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Client-side PvP aim assistance.
 * Finds the best visible player target inside the configured distance/FOV
 * and smoothly adjusts the local player's view angles.
 */
public final class AimAssist {
    private AimAssist() {}

    private static LivingEntity locked;
    private static int point = -1;
    private static long lastFrame;
    private static double engage;
    private static double reaction;
    private static double time;

    /** The locked player, or null while aim assist is idle. */
    public static LivingEntity target() {
        return Setting.AIM.on() ? locked : null;
    }

    public static void frame(Minecraft client, float partialTick) {
        long now = System.nanoTime();
        double dt = Math.min((now - lastFrame) / 1.0e9, 0.05);
        lastFrame = now;
        if (!Setting.AIM.on() || Freecam.active()
                || client.player == null
                || client.level == null
                || client.gui.screen() != null
                || (Setting.AIM_CLICK.on() && !client.options.keyAttack.isDown())
                || (Setting.AIM_WEAPON.on() && !LegitAssistConfig.holdsWeapon(client.player))) {
            locked = null;
            engage = 0;
            return;
        }

        AbstractClientPlayer self = client.player;
        // Keep the current target while it stays valid, instead of jumping between players.
        if (locked == null || locked.level() != client.level || !isValid(client, locked, 1.2)) {
            locked = findTarget(client);
            point = -1;
            // A new target is picked up after a short, slightly random delay.
            reaction = Setting.REACTION.value / 1000.0 * (0.8 + Math.random() * 0.4);
            engage = 0;
        }
        LivingEntity target = locked;

        if (target == null) return;
        if (reaction > 0) {
            reaction -= dt;
            return;
        }
        time += dt;

        // Positions between ticks, so the target point moves every frame instead of 20 times a second.
        point = choosePoint(client, target, point);
        if (point < 0) return;
        Vec3 aimPoint = pointAt(target, point).add(target.getPosition(partialTick).subtract(target.position()));
        Vec3 eyes = self.getEyePosition(partialTick);
        double dx = aimPoint.x - eyes.x;
        double dy = aimPoint.y - eyes.y;
        double dz = aimPoint.z - eyes.z;
        double horizontal = Math.sqrt(dx * dx + dz * dz);

        float wantedYaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        float wantedPitch = (float) -Math.toDegrees(Math.atan2(dy, horizontal));

        float yawDelta = Mth.wrapDegrees(wantedYaw - self.getYRot());
        float pitchDelta = Mth.wrapDegrees(wantedPitch - self.getXRot());

        // Slow drift so the crosshair does not stick to one exact pixel.
        yawDelta += (float) (Math.sin(time * 2.3) * 0.7 + Math.sin(time * 5.1) * 0.3) * (float) Setting.DRIFT.value;
        pitchDelta += (float) (Math.sin(time * 1.7 + 1.0) * 0.5 * Setting.DRIFT.value);

        // Small errors are ignored, so the camera does not tremble around the point.
        double error = Math.hypot(yawDelta, pitchDelta);
        if (error <= Setting.DEADZONE.value) return;
        double outside = (error - Setting.DEADZONE.value) / error;
        yawDelta *= (float) outside;
        pitchDelta *= (float) outside;

        // Soft start, then exponential approach: no momentum, so no overshoot or wobble.
        engage = Math.min(1.0, engage + dt * 6.0 / Setting.SMOOTH.value);
        double blend = (1.0 - Math.exp(-Setting.SPEED.value * 8.0 * (Setting.SENS.value / 100.0) / Setting.SMOOTH.value * dt)) * engage * engage * (3 - 2 * engage);
        double maxStep = Setting.SPEED.value * 40.0 * dt;
        float yawStep = (float) Mth.clamp(yawDelta * blend, -maxStep, maxStep);
        float pitchStep = (float) (Mth.clamp(pitchDelta * blend, -maxStep, maxStep) * Setting.V_SPEED.value / 100.0);
        float oldPitch = self.getXRot();
        float newPitch = Mth.clamp(oldPitch + pitchStep, -90.0F, 90.0F);

        // Shift the previous-tick rotation too, like mouse input does. Without this the camera jerks.
        self.setYRot(self.getYRot() + yawStep);
        self.setXRot(newPitch);
        self.yRotO += yawStep;
        self.xRotO += newPitch - oldPitch;
    }

    /** Circle around the crosshair showing where targets are picked up. */
    public static void drawFov(Minecraft client, GuiGraphicsExtractor g) {
        if (!Setting.AIM.on() || !Setting.SHOW_FOV.on() || client.player == null
                || client.gui.screen() != null) return;
        double half = Setting.FOV.value / 2.0;
        if (half >= 80) return; // The circle would be far outside the screen.
        double radius = Math.tan(Math.toRadians(half)) * g.guiHeight() / 2.0
                / Math.tan(Math.toRadians(Esp.fov(client)) / 2.0);
        int points = (int) Math.min(1000, Math.max(60, radius * 7));
        for (int i = 0; i < points; i++) {
            double a = Math.PI * 2 * i / points;
            int x = (int) Math.round(g.guiWidth() / 2.0 + Math.cos(a) * radius);
            int y = (int) Math.round(g.guiHeight() / 2.0 + Math.sin(a) * radius);
            g.fill(x, y, x + 1, y + 1, 0xC0FFFFFF);
        }
    }

    /** Angle in degrees between where the player looks and the point, matching the drawn circle. */
    static double angleTo(AbstractClientPlayer self, Vec3 point) {
        double cos = self.getViewVector(1.0F).dot(point.subtract(self.getEyePosition()).normalize());
        return Math.toDegrees(Math.acos(Mth.clamp(cos, -1.0, 1.0)));
    }

    private static LivingEntity findTarget(Minecraft client) {
        LivingEntity best = null;
        double bestScore = Double.MAX_VALUE;
        for (Entity entity : client.level.entitiesForRendering()) {
            if (!(entity instanceof LivingEntity candidate) || !isValid(client, candidate, 1.0)) continue;
            // Prefer targets closest to the crosshair, with a small distance tie-break.
            double score = angleTo(client.player, pointAt(candidate, choosePoint(client, candidate, -1)))
                    + client.player.distanceTo(candidate) * 0.015;
            if (score < bestScore) {
                bestScore = score;
                best = candidate;
            }
        }
        return best;
    }

    private static boolean wanted(Minecraft client, LivingEntity entity) {
        if (entity instanceof Player player) {
            // A player entity missing from the tab list is treated as a bot.
            boolean bot = client.getConnection() != null
                    && client.getConnection().getPlayerInfo(player.getUUID()) == null;
            return !Friends.is(player) && (bot ? Setting.T_BOTS.on() : Setting.T_PLAYERS.on());
        }
        if (entity instanceof ArmorStand) return false;
        MobCategory category = entity.getType().getCategory();
        if (category == MobCategory.MONSTER) return Setting.T_MOBS.on();
        if (category != MobCategory.MISC) return Setting.T_ANIMALS.on();
        return Setting.T_OTHER.on();
    }

    private static boolean isValid(Minecraft client, LivingEntity candidate, double fovScale) {
        AbstractClientPlayer self = client.player;
        if (candidate == self || candidate.isRemoved() || !candidate.isAlive() || candidate.isSpectator()
                || self.isAlliedTo(candidate) || (candidate.isInvisible() && !Setting.T_INVIS.on())
                || !wanted(client, candidate)) {
            return false;
        }
        double distance = self.distanceTo(candidate);
        if (distance > Setting.DISTANCE.value || distance < 0.01) return false;
        int chosen = choosePoint(client, candidate, -1);
        return chosen >= 0 && angleTo(self, pointAt(candidate, chosen)) <= Setting.FOV.value / 2.0 * fovScale;
    }

    /** Neck and torso points only exist on the player model. */
    private static boolean exists(LivingEntity target, int i) {
        return target instanceof Player || i == 0 || i == 1 || i == 4 || i == 6;
    }

    static Vec3 pointAt(LivingEntity target, int i) {
        double height = target.getBbHeight();
        double y = switch (i) {
            case 0 -> height * 0.97;
            case 1 -> target.getEyeHeight();
            case 2 -> height * 0.80;
            case 3 -> height * 0.70;
            case 5 -> height * 0.42;
            case 6 -> height * 0.18;
            default -> height * 0.55;
        };
        return new Vec3(target.getX(), target.getBoundingBox().minY + y, target.getZ());
    }

    private static boolean visible(Minecraft client, Vec3 point) {
        if (!Setting.VISIBLE_ONLY.on()) return true;
        return client.level.clip(new ClipContext(client.player.getEyePosition(), point,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, client.player)).getType() == HitResult.Type.MISS;
    }

    /** Index of the point to aim at, or -1 if none is available. */
    private static int choosePoint(Minecraft client, LivingEntity target, int previous) {
        int mode = Setting.POINT.index();
        if (mode > 0) {
            int i = exists(target, mode - 1) ? mode - 1 : 4;
            return visible(client, pointAt(target, i)) ? i : -1;
        }
        int best = -1;
        double bestAngle = Double.MAX_VALUE;
        for (int i = 0; i < Setting.POINTS.length; i++) {
            if (!Setting.POINTS[i].on() || !exists(target, i) || !visible(client, pointAt(target, i))) continue;
            // The previous point gets a head start, so the choice does not flicker.
            double angle = angleTo(client.player, pointAt(target, i)) - (i == previous ? 4 : 0);
            if (angle < bestAngle) {
                bestAngle = angle;
                best = i;
            }
        }
        return best;
    }
}
