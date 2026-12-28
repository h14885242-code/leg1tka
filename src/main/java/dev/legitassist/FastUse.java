package dev.legitassist;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Uses a remembered item once. An item outside the hotbar is first swapped into the hand through the inventory. */
public final class FastUse {
    private enum State { OPEN, TAKE, CLOSE, USE, AFTER }

    private static Setting.Item current;
    private static State state;
    private static int previousSlot, targetSlot, ticks;
    private static long nextAt;
    /** Inventory slot swapped with the hand, -1 if the item was already on the hotbar. */
    private static int inventorySlot;
    /** What was in the hand before the swap, empty for an empty hand. */
    private static String swappedOut;
    private static boolean returning;
    private static InventoryScreen screen;

    private FastUse() {}

    /** What identifies an item: its type and its displayed name. */
    static String rule(ItemStack stack) {
        return stack.getItem().getDescriptionId() + "|" + stack.getHoverName().getString();
    }

    static boolean matches(Setting.Item item, ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (item.rule().key.equals("fireworkrule")) return stack.is(Items.FIREWORK_ROCKET);
        return rule(stack).equals(item.rule().bind);
    }

    public static void learn(Minecraft client, Setting button) {
        if (client.player == null) return;
        ItemStack stack = client.player.getMainHandItem();
        button.bind = stack.isEmpty() ? "" : rule(stack);
    }

    public static boolean busy() {
        return current != null;
    }

    public static void tick(Minecraft client) {
        LocalPlayer player = client.player;
        boolean alive = player != null && client.gameMode != null && player.isAlive() && !Freecam.active();

        for (Setting.Item item : Setting.FAST_ITEMS) {
            Setting key = item.key();
            // While an item is in progress the key state is still tracked, so a held key does not repeat.
            boolean down = alive && (current != null || client.gui.screen() == null) && !key.bind.isEmpty()
                    && Binds.down(key.bind);
            if (down && !key.held && current == null && client.gui.screen() == null && !AutoTotem.busy() && !MaceHelper.busy()
                    && Setting.FAST.on() && item.enabled().on()) start(player, item);
            key.held = down;
        }

        if (current == null) return;
        if (!alive || LegitAssistConfig.hidden) {
            if (player != null && screen != null && client.gui.screen() == screen) player.closeContainer();
            reset();
            return;
        }
        long now = System.currentTimeMillis();

        switch (state) {
            case OPEN -> {
                if (client.gui.screen() != null) {
                    // The way back can wait until the other screen is closed.
                    if (!returning) reset();
                    return;
                }
                if (now < nextAt) return;
                screen = new InventoryScreen(player);
                client.gui.setScreen(screen);
                state = State.TAKE;
                nextAt = now + (long) Setting.FAST_DELAY.value;
            }
            case TAKE -> {
                if (client.gui.screen() != screen) { reset(); return; }
                if (now < nextAt) return;
                // Swap only if the slot still holds what is expected.
                ItemStack stack = player.getInventory().getItem(inventorySlot);
                String found = stack.isEmpty() ? "" : rule(stack);
                if ((returning ? found.equals(swappedOut) : matches(current, stack)) && player.containerMenu.getCarried().isEmpty()) {
                    // Menu slots 9-35 match the inventory; the button is the hotbar slot.
                    client.gameMode.handleContainerInput(player.inventoryMenu.containerId,
                            inventorySlot, targetSlot, ContainerInput.SWAP, player);
                }
                state = State.CLOSE;
                nextAt = now + (long) Setting.FAST_DELAY.value;
            }
            case CLOSE -> {
                if (client.gui.screen() != screen) { reset(); return; }
                if (now < nextAt) return;
                player.closeContainer();
                if (returning) { reset(); return; }
                state = State.USE;
                nextAt = now + (long) Setting.FAST_DELAY.value;
            }
            case USE -> {
                if (client.gui.screen() != null) { reset(); return; }
                if (now < nextAt) return;
                // Use only if the right item is still in hand.
                if (player.getInventory().getSelectedSlot() == targetSlot
                        && matches(current, player.getMainHandItem())) {
                    KeyMapping.click(KeyMappingHelper.getBoundKeyOf(client.options.keyUse));
                    state = State.AFTER;
                    ticks = 0;
                } else {
                    reset();
                }
            }
            case AFTER -> {
                if (++ticks <= 2) return;
                if (inventorySlot == -1) {
                    // Go back only if the player has not picked another slot meanwhile.
                    if (player.getInventory().getSelectedSlot() == targetSlot) {
                        player.getInventory().setSelectedSlot(previousSlot);
                    }
                    reset();
                } else if (Setting.FAST_BACK.on() && !player.isUsingItem()) {
                    returning = true;
                    state = State.OPEN;
                    nextAt = now + (long) Setting.FAST_DELAY.value;
                } else if (!Setting.FAST_BACK.on()) {
                    reset();
                }
            }
        }
    }

    private static void start(LocalPlayer player, Setting.Item item) {
        if (item.rule().bind.isEmpty()) {
            player.sendOverlayMessage(Component.literal("Сначала запомните предмет в меню"));
            return;
        }
        // Hotbar slots come first, so the inventory is opened only when needed.
        for (int slot = 0; slot < 36; slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (!matches(item, stack)) continue;
            current = item;
            previousSlot = player.getInventory().getSelectedSlot();
            returning = false;
            if (slot < 9) {
                inventorySlot = -1;
                targetSlot = slot;
                state = State.USE;
                nextAt = System.currentTimeMillis() + (long) Setting.FAST_DELAY.value;
                player.getInventory().setSelectedSlot(slot);
            } else {
                inventorySlot = slot;
                targetSlot = previousSlot;
                ItemStack held = player.getMainHandItem();
                swappedOut = held.isEmpty() ? "" : rule(held);
                state = State.OPEN;
                nextAt = System.currentTimeMillis() + (long) Setting.FAST_DELAY.value;
            }
            return;
        }
        player.sendOverlayMessage(Component.literal("Нет в инвентаре: " + item.name()));
    }

    private static void reset() {
        current = null;
        screen = null;
        returning = false;
    }
}
