package dev.legitassist;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.LocalPlayer;

import java.util.UUID;

/** Detached camera. The real player gets an empty input and stays where it is. */
public final class Freecam {
    private static Camera camera;
    private static LocalPlayer owner;
    private static ClientInput savedInput;
    private static long lastFrame;

    private Freecam() {}

    /** An entity that is never added to the world; the game only looks through it. */
    private static final class Camera extends AbstractClientPlayer {
        Camera(ClientLevel level) {
            super(level, new GameProfile(UUID.randomUUID(), "FreeCamera"));
        }

        @Override
        public float getViewXRot(float partialTick) {
            return getXRot();
        }

        @Override
        public float getViewYRot(float partialTick) {
            return getYRot();
        }
    }

    public static boolean active() {
        return camera != null;
    }

    public static void turn(double yaw, double pitch) {
        camera.turn(yaw, pitch);
    }

    /** Starts or stops the camera to match the setting. Called every tick. */
    public static void tick(Minecraft client) {
        // A new world, a respawn or a disconnect always turns Freecam off.
        if (camera != null && (client.player != owner || client.level != camera.level()
                || !owner.isAlive())) {
            Setting.FREECAM.value = 0;
            stop(client);
        }
        if (client.player == null || client.level == null) {
            Setting.FREECAM.value = 0;
            return;
        }
        if (Setting.FREECAM.on() && camera == null) start(client);
        else if (!Setting.FREECAM.on() && camera != null) stop(client);
    }

    private static void start(Minecraft client) {
        owner = client.player;
        camera = new Camera(client.level);
        camera.snapTo(owner.getX(), owner.getY(), owner.getZ(), owner.getYRot(), owner.getXRot());
        camera.setOldPosAndRot();
        savedInput = owner.input;
        owner.input = new ClientInput();
        client.smartCull = false;
        client.setCameraEntity(camera);
    }

    private static void stop(Minecraft client) {
        if (owner != null) owner.input = savedInput;
        client.smartCull = true;
        if (client.player != null) client.setCameraEntity(client.player);
        camera = null;
        owner = null;
        savedInput = null;
    }

    private static boolean down(Setting key) {
        return !key.bind.isEmpty() && Binds.down(key.bind);
    }

    /** Moves the camera every frame, so flight is smooth. */
    public static void frame(Minecraft client) {
        long now = System.nanoTime();
        double dt = Math.min((now - lastFrame) / 1.0e9, 0.05);
        lastFrame = now;
        if (camera == null || client.gui.screen() != null) return;

        double forward = (down(Setting.CAM_FORWARD) ? 1 : 0) - (down(Setting.CAM_BACK) ? 1 : 0);
        double side = (down(Setting.CAM_LEFT) ? 1 : 0) - (down(Setting.CAM_RIGHT) ? 1 : 0);
        double length = Math.max(1, Math.hypot(forward, side));
        double yaw = Math.toRadians(camera.getYRot());
        double speed = Setting.CAM_SPEED.value;

        double vertical = (down(Setting.CAM_UP) ? speed : 0) - (down(Setting.CAM_DOWN) ? speed : 0);
        if (down(Setting.CAM_FAST_UP)) vertical = Setting.CAM_FAST.value;

        double x = (-Math.sin(yaw) * forward + Math.cos(yaw) * side) / length * speed;
        double z = (Math.cos(yaw) * forward + Math.sin(yaw) * side) / length * speed;
        camera.setPos(camera.getX() + x * dt, camera.getY() + vertical * dt, camera.getZ() + z * dt);
        camera.setOldPosAndRot();
    }
}
