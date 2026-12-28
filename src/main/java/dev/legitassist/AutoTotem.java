package dev.legitassist;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Items;

/** Opens the inventory, moves a totem to the offhand and closes the inventory. */
public final class AutoTotem {
    private enum State { IDLE, OPEN, TAKE, CLOSE }

    private static State state = State.IDLE;
    private static long nextAt;
    /** The inventory opened by this module, or the one the player already had open. */
    private static InventoryScreen screen;
    private static boolean openedByUs;

    private AutoTotem() {}

    public static void tick(Minecraft client) {
        LocalPlayer player = client.player;
        if (!Setting.TOTEM.on() || player == null || client.gameMode == null
                || !player.isAlive() || player.isSpectator()) {
            // Do not leave our own inventory open when the module is switched off.
            if (player != null && openedByUs && client.gui.screen() == screen) player.closeContainer();
            reset();
            return;
        }
        long now = System.currentTimeMillis();
        boolean needed = !player.getOffhandItem().is(Items.TOTEM_OF_UNDYING) && findTotem(player) != -1;

        switch (state) {
            case IDLE -> {
                // Chat, chests and menus are left alone: wait until they are closed.
                if (FastUse.busy() || !needed || (client.gui.screen() != null && !(client.gui.screen() instanceof InventoryScreen))) return;
                state = State.OPEN;
                nextAt = now + (long) Setting.TOTEM_OPEN.value;
            }
            case OPEN -> {
                if (!needed) { reset(); return; }
                if (now < nextAt) return;
                if (client.gui.screen() instanceof InventoryScreen current) {
                    screen = current;
                    openedByUs = false;
                } else if (client.gui.screen() == null) {
                    screen = new InventoryScreen(player);
                    openedByUs = true;
                    client.gui.setScreen(screen);
                } else {
                    reset();
                    return;
                }
                state = State.TAKE;
                nextAt = now + (long) Setting.TOTEM_TAKE.value;
            }
            case TAKE -> {
                // The player closed the inventory: start over.
                if (client.gui.screen() != screen) { reset(); return; }
                if (now < nextAt) return;
                int slot = findTotem(player);
                if (needed && slot != -1 && player.containerMenu.getCarried().isEmpty()) {
                    // Menu slots: hotbar is 36-44, main inventory 9-35. Button 40 is the offhand.
                    client.gameMode.handleContainerInput(player.inventoryMenu.containerId,
                            slot < 9 ? 36 + slot : slot, 40, ContainerInput.SWAP, player);
                }
                state = State.CLOSE;
                nextAt = now + (long) Setting.TOTEM_CLOSE.value;
            }
            case CLOSE -> {
                if (client.gui.screen() != screen) { reset(); return; }
                if (now < nextAt) return;
                if (openedByUs) player.closeContainer();
                reset();
            }
        }
    }

    public static boolean busy() {
        return state != State.IDLE;
    }

    private static int findTotem(LocalPlayer player) {
        for (int slot = 0; slot < 36; slot++) {
            if (player.getInventory().getItem(slot).is(Items.TOTEM_OF_UNDYING)) return slot;
        }
        return -1;
    }

    private static void reset() {
        state = State.IDLE;
        screen = null;
        openedByUs = false;
    }
}
