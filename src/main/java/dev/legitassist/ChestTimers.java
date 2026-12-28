package dev.legitassist;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Shows chest countdown holograms through walls, on the warden and copper dungeons only. */
public final class ChestTimers {
    private static final Pattern TIME = Pattern.compile("(?:\\d{1,2}:)?\\d{1,2}:\\d{2}");

    /** When each chest opens, in wall clock time. */
    private static final Map<BlockPos, Long> ENDS = new HashMap<>();
    private static Object memoryLevel;

    private ChestTimers() {}

    static void render(Minecraft client) {
        if (client.level != memoryLevel) {
            ENDS.clear();
            memoryLevel = client.level;
        }
        if (!Setting.TIMERS.on()) return;
        for (Entity entity : client.level.entitiesForRendering()) {
            String text = null;
            if (entity instanceof ArmorStand stand && stand.getCustomName() != null) {
                text = stand.getCustomName().getString();
            } else if (entity instanceof Display.TextDisplay display && display.textRenderState() != null) {
                text = display.textRenderState().text().getString();
            }
            if (text == null) continue;
            Matcher time = TIME.matcher(text);
            if (!time.find()) continue;
            BlockPos chest = chestBelow(client, entity.blockPosition());
            if (chest == null || !inDungeon(client, chest)) continue;
            long seconds = 0;
            for (String part : time.group().split(":")) seconds = seconds * 60 + Integer.parseInt(part);
            ENDS.put(chest.immutable(), System.currentTimeMillis() + seconds * 1000);
        }

        // Drawn from memory: the countdown goes on after the hologram is out of range.
        long now = System.currentTimeMillis();
        ENDS.values().removeIf(end -> now - end > 30_000);
        int color = Setting.TIMERS_COLOR.color();
        for (Map.Entry<BlockPos, Long> entry : ENDS.entrySet()) {
            long left = Math.max(0, (entry.getValue() - now + 999) / 1000);
            BlockPos chest = entry.getKey();
            Gizmos.cuboid(new AABB(chest), GizmoStyle.stroke(color, 2.0F)).setAlwaysOnTop();
            Gizmos.billboardText(String.format("%02d:%02d", left / 60, left % 60),
                    Vec3.atCenterOf(chest).add(0, 1.3, 0),
                    TextGizmo.Style.forColorAndCentered(color).withScale((float) Setting.TIMERS_SIZE.value))
                    .setAlwaysOnTop();
        }
    }

    private static BlockPos chestBelow(Minecraft client, BlockPos from) {
        for (int down = 0; down <= 3; down++) {
            BlockPos pos = from.below(down);
            if (client.level.getBlockEntity(pos) instanceof ChestBlockEntity) return pos;
        }
        return null;
    }

    /** Recognized by the blocks around the chest, so no coordinates are needed. */
    private static boolean inDungeon(Minecraft client, BlockPos chest) {
        for (BlockPos pos : BlockPos.betweenClosed(chest.offset(-4, -1, -4), chest.offset(4, 2, 4))) {
            String id = client.level.getBlockState(pos).getBlock().getDescriptionId();
            if (id.contains("copper") || id.contains("sculk") || id.contains("deepslate_brick")
                    || id.contains("deepslate_tile")) return true;
        }
        return false;
    }
}
