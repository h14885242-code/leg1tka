package dev.legitassist;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.ArrayList;
import java.util.List;

/** Hotkeys panel. While the menu is open it can be dragged, and resized with the mouse wheel. */
public final class Hud {
    public static final String[] NAMES = {"Меню", "Аим", "Триггер", "ESP", "Скрыть всё"};
    /** Size on screen at the last draw, used for dragging. */
    public static int width = 110, height = 20;

    private static int useWidth = 60, useHeight = 22;
    /** Panel being dragged: 0 none, 1 hotkeys, 2 FastUse. */
    private static int dragged;
    private static int grabX, grabY;
    private static final net.minecraft.world.item.ItemStack[] ICONS =
            new net.minecraft.world.item.ItemStack[Setting.FAST_ITEMS.length];

    private record Entry(String name, String key, boolean on) {}

    private Hud() {}

    public static KeyMapping[] keys() {
        return new KeyMapping[]{LegitAssistClient.openGuiKey, LegitAssistClient.toggleAimKey,
                LegitAssistClient.toggleTriggerKey, LegitAssistClient.toggleEspKey,
                LegitAssistClient.hideKey};
    }

    public static boolean contains(Minecraft client, double mouseX, double mouseY) {
        return Setting.HUD_KEYS.on() && mouseX >= LegitAssistConfig.hudX && mouseX <= LegitAssistConfig.hudX + width
                && mouseY >= LegitAssistConfig.hudY && mouseY <= LegitAssistConfig.hudY + height;
    }

    /** English key label built from the saved key name, so the keyboard layout does not change it. */
    static String keyName(String saved) {
        String id = saved.replaceFirst("^key\\.keyboard\\.", "").replaceFirst("^key\\.mouse\\.", "mouse.");
        // Keys without a name are saved as numbers: ask the game for those.
        if (id.matches("(scancode\\.)?\\d{3,}")) {
            return com.mojang.blaze3d.platform.InputConstants.getKey(saved).getDisplayName().getString();
        }
        id = id.replaceFirst("^left\\.(?=.)", "l").replaceFirst("^right\\.(?=.)", "r");
        return id.replace('.', ' ').toUpperCase(java.util.Locale.ROOT);
    }

    private static List<Entry> entries() {
        List<Entry> list = new ArrayList<>();
        Setting[] mapped = {Setting.AIM, Setting.TRIGGER, Setting.ESP};
        for (int i = 0; i < mapped.length; i++) {
            KeyMapping key = keys()[i + 1];
            if (!key.isUnbound()) {
                list.add(new Entry(NAMES[i + 1], keyName(key.saveString()), mapped[i].on()));
            }
        }
        for (Setting s : Setting.ALL) {
            if (!s.toggle || s.bind.isEmpty()) continue;
            String name = s.tab.equals("FastUse") && s != Setting.FAST ? s.label : LegitAssistScreen.TITLES.getOrDefault(s.tab, s.tab);
            String key = keyName(s.bind);
            list.add(new Entry(name, key, s.on()));
        }
        return list;
    }

    public static void render(Minecraft client, GuiGraphicsExtractor g) {
        if (client.player == null || LegitAssistConfig.hidden) return;
        if (client.gui.screen() == null) release();
        fastUse(client, g);
        hotkeys(client, g);
    }

    /** Picks a panel up on a click inside it. Returns true if the click was used. */
    public static boolean press(double mouseX, double mouseY) {
        Minecraft client = Minecraft.getInstance();
        if (dragged != 0) {
            release();
            return true;
        }
        if (contains(client, mouseX, mouseY)) {
            dragged = 1;
            grabX = (int) mouseX - LegitAssistConfig.hudX;
            grabY = (int) mouseY - LegitAssistConfig.hudY;
        } else if (containsUse(mouseX, mouseY)) {
            dragged = 2;
            grabX = (int) mouseX - LegitAssistConfig.useHudX;
            grabY = (int) mouseY - LegitAssistConfig.useHudY;
        }
        return dragged != 0;
    }

    public static void release() {
        if (dragged != 0) LegitAssistConfig.save();
        dragged = 0;
    }

    /** A held panel follows the cursor. Coordinates come from the open screen, in GUI units. */
    public static void move(int mouseX, int mouseY, GuiGraphicsExtractor g) {
        if (dragged == 1) {
            LegitAssistConfig.hudX = Math.max(0, Math.min(mouseX - grabX, g.guiWidth() - width));
            LegitAssistConfig.hudY = Math.max(0, Math.min(mouseY - grabY, g.guiHeight() - height));
        } else if (dragged == 2) {
            LegitAssistConfig.useHudX = Math.max(0, Math.min(mouseX - grabX, g.guiWidth() - useWidth));
            LegitAssistConfig.useHudY = Math.max(0, Math.min(mouseY - grabY, g.guiHeight() - useHeight));
        }
    }

    public static boolean containsUse(double mouseX, double mouseY) {
        return Setting.USE_HUD.on() && mouseX >= LegitAssistConfig.useHudX
                && mouseX <= LegitAssistConfig.useHudX + useWidth
                && mouseY >= LegitAssistConfig.useHudY && mouseY <= LegitAssistConfig.useHudY + useHeight;
    }

    /** Horizontal bar: the icon of each FastUse item and the key it is bound to. */
    private static void fastUse(Minecraft client, GuiGraphicsExtractor g) {
        if (!Setting.USE_HUD.on() || !Setting.FAST.on()) return;
        List<Integer> shown = new ArrayList<>();
        for (int i = 0; i < Setting.FAST_ITEMS.length; i++) {
            Setting.Item item = Setting.FAST_ITEMS[i];
            if (item.enabled().on() && !item.key().bind.isEmpty() && !item.rule().bind.isEmpty()) shown.add(i);
        }
        // With nothing to show, a placeholder appears only so the bar can be positioned.
        if (shown.isEmpty() && client.gui.screen() == null) return;

        int w = shown.isEmpty() ? 60 : 4;
        List<String> keys = new ArrayList<>();
        for (int i : shown) {
            String key = keyName(Setting.FAST_ITEMS[i].key().bind);
            keys.add(key);
            w += 18 + client.font.width(key) + 10;
        }
        // Count every item and remember whether it is on the hotbar.
        int[] counts = new int[Setting.FAST_ITEMS.length];
        boolean[] onHotbar = new boolean[Setting.FAST_ITEMS.length];
        boolean anyMissing = false;
        var inventory = client.player.getInventory();
        for (int i : shown) {
            String rule = Setting.FAST_ITEMS[i].rule().bind;
            // Slots 0-35 are the inventory, 40 is the offhand.
            for (int slot = 0; slot <= 40; slot++) {
                if (slot >= 36 && slot < 40) continue;
                var stack = inventory.getItem(slot);
                if (!FastUse.matches(Setting.FAST_ITEMS[i], stack)) continue;
                counts[i] += stack.getCount();
                if (!onHotbar[i]) ICONS[i] = stack.copy();
                if (slot < 9) onHotbar[i] = true;
            }
            if (ICONS[i] == null || !matchesType(ICONS[i], rule)) ICONS[i] = fallbackIcon(rule);
            anyMissing |= !onHotbar[i];
        }

        int h = anyMissing ? 32 : 22;
        float scale = (float) (Setting.USE_HUD_SIZE.value / 100.0);
        useWidth = Math.round(w * scale);
        useHeight = Math.round(h * scale);
        int x = Math.max(0, Math.min(LegitAssistConfig.useHudX, g.guiWidth() - useWidth));
        int y = Math.max(0, Math.min(LegitAssistConfig.useHudY, g.guiHeight() - useHeight));

        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);
        Fx.glow(g, 0, 0, w, h);
        LegitAssistScreen.round(g, 0, 0, w, h, (int) (Setting.HUD_ALPHA.value * 2.55) << 24 | 0x0A0A0A);
        Fx.line(g, 6, w - 6, 0);
        if (shown.isEmpty()) g.text(client.font, "FastUse", 12, 7, 0xFF8A8A8A);

        int at = 4;
        for (int n = 0; n < shown.size(); n++) {
            int i = shown.get(n);
            g.item(ICONS[i], at, 3);
            if (!onHotbar[i]) {
                // A new layer, so the square is drawn over the item and not under it.
                g.nextStratum();
                g.fill(at, 3, at + 16, 19, 0x90000000);
                String count = Integer.toString(counts[i]);
                g.text(client.font, count, at + 8 - client.font.width(count) / 2, 21,
                        counts[i] > 0 ? 0xFFFFFFFF : 0xFFFF5566);
            }
            g.text(client.font, keys.get(n), at + 19, 7, onHotbar[i] ? 0xFFFFFFFF : 0xFF707070);
            at += 18 + client.font.width(keys.get(n)) + 10;
        }
        g.pose().popMatrix();
    }

    /** A rule is "item id|name". */
    private static boolean matchesType(net.minecraft.world.item.ItemStack stack, String rule) {
        return rule.startsWith(stack.getItem().getDescriptionId() + "|");
    }

    /** Plain icon of the item type, for an item that has not been seen since the game started. */
    private static net.minecraft.world.item.ItemStack fallbackIcon(String rule) {
        for (var item : net.minecraft.core.registries.BuiltInRegistries.ITEM) {
            if (rule.startsWith(item.getDescriptionId() + "|")) return new net.minecraft.world.item.ItemStack(item);
        }
        return net.minecraft.world.item.ItemStack.EMPTY;
    }

    private static void hotkeys(Minecraft client, GuiGraphicsExtractor g) {
        if (!Setting.HUD_KEYS.on()) return;
        List<Entry> list = entries();

        int w = 110;
        for (Entry e : list) {
            w = Math.max(w, client.font.width(e.name) + client.font.width(e.key) + 52);
        }
        int h = 24 + (list.isEmpty() ? 0 : 9 + list.size() * 18);
        float scale = (float) (Setting.HUD_SIZE.value / 100.0);
        width = Math.round(w * scale);
        height = Math.round(h * scale);

        // Stays on screen after a resolution or GUI scale change.
        int x = Math.max(0, Math.min(LegitAssistConfig.hudX, g.guiWidth() - width));
        int y = Math.max(0, Math.min(LegitAssistConfig.hudY, g.guiHeight() - height));
        int alpha = (int) (Setting.HUD_ALPHA.value * 2.55) << 24;
        int accent = Setting.HUD_COLOR.color();

        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);

        // Header pill centred above the list.
        int title = client.font.width("Keybinds") + 36;
        int tx = (w - title) / 2;
        Fx.glow(g, tx, 0, tx + title, 24);
        LegitAssistScreen.round(g, tx, 0, tx + title, 24, alpha | 0x0E0F11);
        Fx.line(g, tx + 6, tx + title - 6, 22);
        LegitAssistScreen.round(g, tx + 5, 4, tx + 22, 20, alpha | 0x222326);
        g.text(client.font, "⌨", tx + 9, 8, accent);
        g.text(client.font, "Keybinds", tx + 28, 8, 0xFFFFFFFF);

        if (!list.isEmpty()) {
            Fx.glow(g, 0, 28, w, h);
            LegitAssistScreen.round(g, 0, 28, w, h, alpha | 0x0E0F11);
            Fx.line(g, 6, w - 6, 28);
            for (int i = 0; i < list.size(); i++) {
                Entry e = list.get(i);
                int lineY = 31 + i * 18;
                LegitAssistScreen.round(g, 4, lineY, 19, lineY + 15, alpha | 0x222326);
                g.text(client.font, "⚔", 8, lineY + 4, e.on ? accent : 0xFF77787C);
                g.text(client.font, e.name, 24, lineY + 4, e.on ? 0xFFFFFFFF : 0xFF8A8B90);
                int keyWidth = Math.max(15, client.font.width(e.key) + 9);
                LegitAssistScreen.round(g, w - 4 - keyWidth, lineY, w - 4, lineY + 15, alpha | 0x222326);
                g.text(client.font, e.key, w - 4 - keyWidth / 2 - client.font.width(e.key) / 2, lineY + 4,
                        e.on ? 0xFFFFFFFF : 0xFF8A8B90);
            }
        }
        g.pose().popMatrix();
    }
}
