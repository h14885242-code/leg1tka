package dev.legitassist;

import net.minecraft.client.Minecraft;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Animated marker around the player the aim assist is locked on. */
public final class TargetEsp {
    private TargetEsp() {}

    public static void render(Minecraft client) {
        Entity target = AimAssist.target();
        if (!Setting.TARGET.on() || target == null || target.isRemoved()) return;

        Vec3 feet = target.getPosition(client.getDeltaTracker().getGameTimeDeltaPartialTick(true));
        double height = target.getBbHeight();
        double time = System.nanoTime() / 1.0e9 * Setting.TARGET_SPEED.value;
        double radius = target.getBbWidth() * 0.5 + 0.35;
        double size = 0.08 * Setting.TARGET_SIZE.value;
        int rgb = Setting.TARGET_COLOR.color() & 0xFFFFFF;

        switch (Setting.TARGET_MODE.index()) {
            case 0 -> { // Ghosts: three orbs with fading tails.
                for (int ghost = 0; ghost < 3; ghost++) {
                    for (int tail = 0; tail < 14; tail++) {
                        double a = time * 2.5 + ghost * Math.PI * 2 / 3 - tail * 0.11;
                        double y = height * (0.5 + 0.35 * Math.sin(a * 0.7 + ghost * 2));
                        double fade = 1 - tail / 14.0;
                        Vec3 pos = feet.add(Math.cos(a) * radius, y, Math.sin(a) * radius);
                        cube(pos, size * (0.3 + 0.7 * fade), (int) (220 * fade) << 24 | rgb);
                    }
                }
            }
            case 1 -> { // Ring moving up and down, with a short trail.
                for (int trail = 0; trail < 5; trail++) {
                    double y = height * (0.5 + 0.5 * Math.sin(time * 2 - trail * 0.12));
                    int color = (255 - trail * 50) << 24 | rgb;
                    for (int i = 0; i < 40; i++) {
                        double a = Math.PI * 2 * i / 40;
                        double b = Math.PI * 2 * (i + 1) / 40;
                        Gizmos.line(feet.add(Math.cos(a) * radius, y, Math.sin(a) * radius),
                                feet.add(Math.cos(b) * radius, y, Math.sin(b) * radius), color, 3.0F)
                                .setAlwaysOnTop();
                    }
                }
            }
            case 2 -> { // Cubes orbiting the body.
                for (int i = 0; i < 6; i++) {
                    double a = time * 1.5 + i * Math.PI / 3;
                    double y = height * (i % 2 == 0 ? 0.35 : 0.75) + 0.1 * Math.sin(time * 3 + i);
                    Vec3 pos = feet.add(Math.cos(a) * radius, y, Math.sin(a) * radius);
                    cube(pos, size * 1.4, 0x60000000 | rgb);
                    Gizmos.cuboid(box(pos, size * 1.4), GizmoStyle.stroke(0xFF000000 | rgb, 2.0F)).setAlwaysOnTop();
                }
            }
            case 3 -> { // Two crossed chains wrapped around the body.
                chain(feet, height, radius, time, 1, size, 0xFF000000 | rgb);
                chain(feet, height, radius, time, -1, size, 0xFF000000 | rgb);
            }
            default -> lightning(feet, height, radius, time, size, rgb);
        }
    }

    /** Short sparks crackling all over the model; each one lives for a moment and jumps elsewhere. */
    private static void lightning(Vec3 feet, double height, double radius, double time, double size, int rgb) {
        double body = radius - 0.3;
        for (int spark = 0; spark < 18; spark++) {
            // Every spark has its own rhythm, so they do not all blink together.
            double clock = time * 9 + spark * 0.37;
            long frame = (long) clock;
            java.util.Random random = new java.util.Random(frame * 1000 + spark);
            if (random.nextInt(4) == 0) continue;
            double a = random.nextDouble() * Math.PI * 2;
            double y = random.nextDouble() * height;
            int alpha = (int) (255 * (1 - (clock - frame) * 0.6));
            Vec3 previous = null;
            for (int i = 0; i < 4; i++) {
                Vec3 point = feet.add(Math.cos(a) * body, y, Math.sin(a) * body);
                if (previous != null) {
                    Gizmos.line(previous, point, alpha / 3 << 24 | rgb, (float) (size * 60)).setAlwaysOnTop();
                    Gizmos.line(previous, point, alpha << 24 | 0xFFFFFF, 1.5F).setAlwaysOnTop();
                }
                previous = point;
                a += (random.nextDouble() - 0.5) * 1.2;
                y += (random.nextDouble() - 0.5) * height * 0.25;
                body = radius - 0.3 + (random.nextDouble() - 0.3) * 0.2;
            }
        }
    }

    /** A tilted loop of oval links; every second link is turned by 90 degrees. */
    private static void chain(Vec3 feet, double height, double radius, double time, int side, double size, int color) {
        int links = 20;
        double tilt = height * 0.3 * side;
        for (int i = 0; i < links; i++) {
            double a = Math.PI * 2 * i / links + time * 1.2 * side;
            // The tilt turns slowly, so the chains seem to slide over the body.
            double phase = a - time * 0.6 * side;
            Vec3 center = feet.add(Math.cos(a) * radius, height * 0.5 + Math.sin(phase) * tilt, Math.sin(a) * radius);
            Vec3 along = new Vec3(-Math.sin(a) * radius, Math.cos(phase) * tilt, Math.cos(a) * radius).normalize();
            Vec3 out = new Vec3(Math.cos(a), 0, Math.sin(a));
            Vec3 across = i % 2 == 0 ? out : along.cross(out).normalize();
            // Slightly longer than the spacing, so neighbouring links overlap.
            double length = Math.PI * radius / links * 1.35;
            Vec3 previous = null;
            for (int j = 0; j <= 8; j++) {
                double b = Math.PI * 2 * j / 8;
                Vec3 point = center.add(along.scale(Math.cos(b) * length)).add(across.scale(Math.sin(b) * size * 0.8));
                if (previous != null) Gizmos.line(previous, point, color, 2.5F).setAlwaysOnTop();
                previous = point;
            }
        }
    }

    private static AABB box(Vec3 p, double half) {
        return new AABB(p.x - half, p.y - half, p.z - half, p.x + half, p.y + half, p.z + half);
    }

    private static void cube(Vec3 pos, double half, int color) {
        Gizmos.cuboid(box(pos, half), GizmoStyle.fill(color)).setAlwaysOnTop();
    }
}
