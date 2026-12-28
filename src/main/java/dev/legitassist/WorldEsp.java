package dev.legitassist;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientBlockEntityEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** BlockESP and ItemESP, drawn in world space so they follow the real camera and any zoom. */
public final class WorldEsp {
    /** Filled by load events, so the world is never scanned. */
    private static final Set<BlockEntity> CONTAINERS = new HashSet<>();

    private record Seen(Setting.Block type, AABB box) {}
    private static final Map<BlockPos, Seen> SEEN = new HashMap<>();
    private static Object memoryLevel;

    private WorldEsp() {}

    public static void init() {
        ClientBlockEntityEvents.BLOCK_ENTITY_LOAD.register((blockEntity, level) -> {
            if (type(blockEntity) != null) CONTAINERS.add(blockEntity);
        });
        ClientBlockEntityEvents.BLOCK_ENTITY_UNLOAD.register((blockEntity, level) -> CONTAINERS.remove(blockEntity));
        LevelRenderEvents.BEFORE_GIZMOS.register(context -> {
            Esp.capture(context.levelState().cameraRenderState);
            render(Minecraft.getInstance());
        });
    }

    private static Setting.Block type(BlockEntity be) {
        if (be instanceof TrappedChestBlockEntity) return Setting.TRAPPED;
        if (be instanceof ChestBlockEntity) return Setting.CHEST;
        if (be instanceof ShulkerBoxBlockEntity) return Setting.SHULKER;
        if (be instanceof EnderChestBlockEntity) return Setting.ENDER;
        if (be instanceof BarrelBlockEntity) return Setting.BARREL;
        return null;
    }

    private static void render(Minecraft client) {
        if (client.player == null || client.level == null) {
            CONTAINERS.clear();
            return;
        }
        Vec3 from = client.player.position();

        // Positions are remembered, so a chest stays marked after its chunk is out of range.
        if (client.level != memoryLevel) {
            SEEN.clear();
            memoryLevel = client.level;
        }
        for (BlockEntity be : CONTAINERS) {
            if (be.isRemoved() || be.getLevel() != client.level) continue;
            VoxelShape shape = be.getBlockState().getShape(client.level, be.getBlockPos());
            if (!shape.isEmpty()) {
                SEEN.put(be.getBlockPos().immutable(), new Seen(type(be), shape.bounds().move(be.getBlockPos())));
            }
        }
        for (var iterator = SEEN.entrySet().iterator(); iterator.hasNext(); ) {
            var entry = iterator.next();
            BlockPos pos = entry.getKey();
            Setting.Block block = entry.getValue().type();
            // A loaded chunk without the container means it is gone.
            if (client.level.getChunkSource().hasChunk(pos.getX() >> 4, pos.getZ() >> 4)) {
                BlockEntity be = client.level.getBlockEntity(pos);
                if (be == null || type(be) != block) {
                    iterator.remove();
                    continue;
                }
            }
            double range = block.range().value;
            if (!block.enabled().on() || from.distanceToSqr(Vec3.atCenterOf(pos)) > range * range) continue;
            box(entry.getValue().box(), block.color().color(), block.width().value,
                    block.box().on(), block.outline().on());
        }

        TargetEsp.render(client);
        ChestTimers.render(client);
        players(client);

        if (!Setting.ITEM_ESP.on()) return;
        float partialTick = client.getDeltaTracker().getGameTimeDeltaPartialTick(true);
        double range = Setting.ITEM_RANGE.value;
        for (Entity entity : client.level.entitiesForRendering()) {
            if (!(entity instanceof ItemEntity item)) continue;
            double distance = client.player.distanceTo(item);
            ItemStack stack = item.getItem();
            if (distance > range || stack.isEmpty() || !allowed(stack)) continue;

            Vec3 pos = item.getPosition(partialTick);
            int color = Setting.ITEM_COLOR.color();
            box(new AABB(pos.x - 0.2, pos.y + 0.1, pos.z - 0.2, pos.x + 0.2, pos.y + 0.55, pos.z + 0.2),
                    color, Setting.ITEM_WIDTH.value, false, Setting.ITEM_BOX.on());

        }
    }

    private static void players(Minecraft client) {
        if (!Setting.ESP.on() || !Setting.OUTLINE.on() || Setting.ESP_TYPE.index() != 1) return;
        float partialTick = client.getDeltaTracker().getGameTimeDeltaPartialTick(true);
        for (var player : client.level.players()) {
            if (player == client.player || !player.isAlive() || player.isSpectator()) continue;
            // The hitbox moved to the position between ticks, so the box does not jitter.
            AABB bounds = player.getBoundingBox().move(player.getPosition(partialTick).subtract(player.position()));
            int color = Friends.is(player) ? Friends.COLOR : Setting.OUTLINE_COLOR.color();
            box(bounds, color, 2.0, false, true);
        }
    }

    private static void box(AABB box, int color, double width, boolean fill, boolean outline) {
        if (fill) Gizmos.cuboid(box, GizmoStyle.fill((color & 0xFFFFFF) | 0x40000000)).setAlwaysOnTop();
        if (outline) Gizmos.cuboid(box, GizmoStyle.stroke(color, (float) width)).setAlwaysOnTop();
    }

    static boolean allowed(ItemStack stack) {
        int mode = Setting.ITEM_FILTER.index();
        if (mode == 0) return true;
        boolean listed = LegitAssistConfig.itemFilter.contains(stack.getHoverName().getString());
        return mode == 1 ? listed : !listed;
    }

    /** Adds the held item to the filter list, or removes it. */
    public static void toggleFilter(Minecraft client) {
        ItemStack stack = client.player.getMainHandItem();
        if (stack.isEmpty()) return;
        String name = stack.getHoverName().getString();
        boolean added = LegitAssistConfig.itemFilter.add(name);
        if (!added) LegitAssistConfig.itemFilter.remove(name);
        LegitAssistConfig.save();
        client.player.sendOverlayMessage(net.minecraft.network.chat.Component.literal(
                (added ? "Добавлено в фильтр: " : "Убрано из фильтра: ") + name));
    }
}
