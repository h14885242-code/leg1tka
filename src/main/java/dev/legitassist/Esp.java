package dev.legitassist;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import org.joml.Matrix4fc;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

/** 2D overlay: name, held items and armor of other players, visible through walls. */
public final class Esp {
    private static final EquipmentSlot[] SLOTS = {
            EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND, EquipmentSlot.HEAD,
            EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };

    private Esp() {}

    public static void render(Minecraft client, GuiGraphicsExtractor g, float partialTick) {
        if (client.player == null || client.level == null) return;
        if (Setting.ITEM_ESP.on()) items(client, g, partialTick);
        if (!Setting.ESP.on()) return;

        for (AbstractClientPlayer player : client.level.players()) {
            if (player == client.player || !player.isAlive() || player.isSpectator()) continue;

            Vec3 feet = player.getPosition(partialTick);
            int[] bottom = project(client, g, feet);
            int[] top = project(client, g, feet.add(0, player.getBbHeight() + 0.2, 0));
            if (bottom == null || top == null) continue;

            int x = top[0];

            String name = Setting.NAMES.on() ? player.getScoreboardName() : "";
            if (!name.isBlank()) text(client, g, name.trim(), x, top[1] - 32,
                    Friends.is(player) ? Friends.COLOR : 0xFFFFFFFF);

            int lineY = bottom[1] + 3;
            if (Setting.INVIS.on() && player.isInvisible()) {
                text(client, g, "Невидимость", x, lineY, 0xFF7FE9FF);
                lineY += 13;
            }
            if (!Setting.ITEMS.on()) continue;

            int itemX = x - SLOTS.length * 17 / 2;
            for (EquipmentSlot slot : SLOTS) {
                ItemStack stack = player.getItemBySlot(slot);
                if (!stack.isEmpty()) {
                    g.item(stack, itemX, top[1] - 18);
                    g.itemDecorations(client.font, stack, itemX, top[1] - 18);
                }
                itemX += 17;
            }

            // Names of held items (talismans usually have custom names).
            for (ItemStack stack : new ItemStack[]{player.getMainHandItem(), player.getOffhandItem()}) {
                if (stack.isEmpty()) continue;
                text(client, g, stack.getHoverName().getString(), x, lineY, 0xFFD8C5FF);
                lineY += 13;
            }
        }
    }

    private static void items(Minecraft client, GuiGraphicsExtractor g, float partialTick) {
        double range = Setting.ITEM_RANGE.value;
        for (Entity entity : client.level.entitiesForRendering()) {
            if (!(entity instanceof ItemEntity item)) continue;
            double distance = client.player.distanceTo(item);
            ItemStack stack = item.getItem();
            if (distance > range || stack.isEmpty() || !WorldEsp.allowed(stack)) continue;

            StringBuilder label = new StringBuilder();
            if (Setting.ITEM_NAME.on()) label.append(stack.getHoverName().getString());
            if (Setting.ITEM_COUNT.on()) label.append(" x").append(stack.getCount());
            if (Setting.ITEM_DISTANCE.on()) label.append(" ").append(Math.round(distance)).append("м");
            if (label.isEmpty()) continue;
            int[] at = project(client, g, item.getPosition(partialTick).add(0, 0.8, 0));
            if (at == null) continue;

            // Icon and label share one rounded background.
            String value = label.toString().trim();
            int width = client.font.width(value) + 27;
            int left = at[0] - width / 2;
            int top = at[1] - 18;
            LegitAssistScreen.round(g, left, top, left + width, top + 18, 0x900A0A0A);
            g.item(stack, left + 2, top + 1);
            g.text(client.font, value, left + 22, top + 5, Setting.ITEM_COLOR.color());
        }
    }

    /** Centered label on a rounded translucent background. */
    private static void text(Minecraft client, GuiGraphicsExtractor g, String value, int centerX, int y, int color) {
        int half = client.font.width(value) / 2;
        LegitAssistScreen.round(g, centerX - half - 4, y - 2, centerX + half + 5, y + 10, 0x900A0A0A);
        g.text(client.font, value, centerX - half, y, color);
    }

    private static Field fovField;
    /** Vertical scale of the projection actually used to draw the world, 0 if unknown. */
    private static double projectionScale;

    /**
     * Reads the projection matrix of the current frame. Whatever a zoom mod changed is already in it.
     * The matrix is found by its type and shape, so no field name is assumed.
     */
    static void capture(Object cameraState) {
        double named = 0;
        double other = 0;
        for (Field field : cameraState.getClass().getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers())) continue;
            try {
                field.setAccessible(true);
                if (field.get(cameraState) instanceof Matrix4fc m
                        && Math.abs(m.m23() + 1) < 0.001 && Math.abs(m.m33()) < 0.001) {
                    double scale = Math.abs(m.m11());
                    if (field.getName().equals("projectionMatrix")) named = scale;
                    else other = Math.max(other, scale);
                }
            } catch (ReflectiveOperationException e) {
                // This field cannot be read; the others still can.
            }
        }
        projectionScale = named > 0 ? named : other;
    }

    /** The camera's real field of view, so zoom mods are respected. */
    static double fov(Minecraft client) {
        if (projectionScale > 0) return Math.toDegrees(2 * Math.atan(1 / projectionScale));
        try {
            if (fovField == null) {
                fovField = Camera.class.getDeclaredField("fov");
                fovField.setAccessible(true);
            }
            float value = fovField.getFloat(client.gameRenderer.mainCamera());
            if (value > 0) return value;
        } catch (ReflectiveOperationException | IllegalArgumentException e) {
            // Falls back to the value from the game options.
        }
        return client.options.fov().get();
    }

    /** World position to GUI coordinates, or null if it is behind the camera. */
    private static int[] project(Minecraft client, GuiGraphicsExtractor g, Vec3 point) {
        Camera camera = client.gameRenderer.mainCamera();
        Vec3 rel = point.subtract(camera.position());
        double yaw = Math.toRadians(camera.yRot());
        double pitch = Math.toRadians(camera.xRot());

        Vec3 forward = new Vec3(-Math.sin(yaw) * Math.cos(pitch), -Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch));
        Vec3 right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
        Vec3 up = right.cross(forward);

        double depth = rel.dot(forward);
        if (depth < 0.1) return null;

        double scale = g.guiHeight() / 2.0 / Math.tan(Math.toRadians(fov(client)) / 2.0);
        return new int[]{
                (int) (g.guiWidth() / 2.0 + rel.dot(right) / depth * scale),
                (int) (g.guiHeight() / 2.0 - rel.dot(up) / depth * scale)
        };
    }
}
