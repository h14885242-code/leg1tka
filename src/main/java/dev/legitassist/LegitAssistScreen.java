package dev.legitassist;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class LegitAssistScreen extends Screen {
    private static final int W = 440, H = 266, ROW = 17, CARD_H = 29, SIDE = 108, VISIBLE = 11, CARDS = 7;
    private static final int BG = 0xFA08090A, CARD = 0xFF111214, HOVER = 0xFF1C1D20;
    private static final int BORDER = 0xFF26272B;
    private static final int[] ORDER = {0, 1, 2, 3, 4, 5, 6, 10, 9, 7, 8};
    private static final String[] ICONS = {"⚔", "➜", "☺", "◉", "▲", "⚡", "▣", "⌨", "⚙", "☻", "☁"};
    private static final int ACCENT = 0xFFEDEDED, OFF = 0xFF333333, WHITE = 0xFFFFFFFF, GREY = 0xFF8A8A8A;
    private static final String[] TABS = {"Бой", "Движение", "Игрок", "Визуалы", "Мир", "Эксплойты",
            "HUD", "Бинды", "Настройки", "Друзья", "Конфиги"};
    private static final String[][] MODULES = {{"Aim", "Trigger", "Mace", "Totem"}, {},
            {"Freecam", "FastUse", "Fish"},
            {"ESP", "TargetESP", "Items", "NoHurtCam", "Timers"}, {"Chest", "Trapped", "Shulker", "Ender", "Barrel"}, {},
            {"Hotkeys HUD", "FastUse HUD", "Interface"}, {}, {"Sounds", "Screenshot"}, {}, {}};
    private static final int BINDS = 7, FRIENDS = 9, CONFIGS = 10;

    private record Bind(String label, KeyMapping key, Setting setting) {}

    static final Map<String, String> TITLES = Map.ofEntries(
            Map.entry("Aim", "Аим"), Map.entry("Trigger", "Триггер"), Map.entry("Totem", "Авто-тотем"), Map.entry("Timers", "Таймеры сундуков"), Map.entry("Interface", "Эффекты меню"), Map.entry("Mace", "Помощник с булавой"), Map.entry("Freecam", "Свободная камера"),
            Map.entry("ESP", "ESP игроков"), Map.entry("Items", "ESP предметов"), Map.entry("NoHurtCam", "Без тряски"),
            Map.entry("Chest", "Сундуки"), Map.entry("Trapped", "Ловушки"), Map.entry("Shulker", "Шалкеры"),
            Map.entry("Ender", "Эндер-сундуки"), Map.entry("Barrel", "Бочки"), Map.entry("Hotkeys HUD", "Панель клавиш"),
            Map.entry("FastUse", "FastUse"),
            Map.entry("Fish", "Авторыбалка"),
            Map.entry("TargetESP", "Таргет ESP"),
            Map.entry("Sounds", "Звуки"), Map.entry("Screenshot", "Чистый скриншот"),
            Map.entry("FastUse HUD", "Панель FastUse"));

    private static final Map<String, String> HINTS = Map.ofEntries(
            Map.entry("Aim", "Плавная доводка прицела"), Map.entry("Trigger", "Удар по цели под прицелом"),
            Map.entry("Totem", "Тотем в левую руку"), Map.entry("Timers", "Варден и медный данж"), Map.entry("Interface", "Свечение, частицы и тема"), Map.entry("Mace", "Булава при падении на цель"), Map.entry("Freecam", "Камера отдельно от игрока"),
            Map.entry("Fish", "Подсечка и заброс"), Map.entry("FastUse", "Быстрое использование предметов"), Map.entry("ESP", "Игроки сквозь стены"),
            Map.entry("TargetESP", "Эффект на цели аима"), Map.entry("Items", "Подсветка лежащих предметов"),
            Map.entry("NoHurtCam", "Камера не дёргается от урона"), Map.entry("Hotkeys HUD", "Список биндов на экране"),
            Map.entry("FastUse HUD", "Предметы и клавиши"), Map.entry("Sounds", "Звуки включения"),
            Map.entry("Screenshot", "F2 без визуалов клиента"));
    private static int tab;
    private int scroll;
    /** Module whose settings are shown, or null for the card grid. */
    private String open;
    private final Map<Setting, Float> knobs = new HashMap<>();
    private long openedAt;
    private Setting dragging;
    private KeyMapping binding;
    private Setting binding2;
    private int left, top;
    private EditBox nameBox;

    public LegitAssistScreen() {
        super(Component.literal("leg1tka"));
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;
        if (openedAt == 0) openedAt = System.currentTimeMillis();
        String typed = nameBox == null ? "" : nameBox.getValue();
        nameBox = new EditBox(font, contentX(), top + 28, 200, 16, Component.literal("Название"));
        nameBox.setMaxLength(32);
        nameBox.setValue(typed);
        nameBox.setVisible(listTab());
        addRenderableWidget(nameBox);
    }

    private static Setting enabled(String module) {
        return Setting.ALL.stream().filter(s -> s.tab.equals(module)).findFirst().orElseThrow();
    }

    private List<Setting> rows() {
        return Setting.ALL.stream().filter(s -> s.tab.equals(open)).skip(1)
                .filter(s -> !s.key.equals("fireworkrule")).toList();
    }

    private int rowY(int i) {
        return top + 30 + i * ROW;
    }

    private int contentX() {
        return left + SIDE + 4;
    }

    private int cardY(int i) {
        return top + 30 + i * (CARD_H + 3);
    }

    private static int tabY(int i) {
        int at = 0;
        while (ORDER[at] != i) at++;
        return at < 7 ? 36 + at * 16 : 162 + (at - 7) * 16;
    }

    /** Every bindable action: menu keys, all modules and the extra keys. */
    private static List<Bind> binds() {
        List<Bind> list = new ArrayList<>();
        for (int i = 0; i < Hud.NAMES.length; i++) list.add(new Bind(Hud.NAMES[i], Hud.keys()[i], null));
        for (String[] group : MODULES) {
            for (String module : group) {
                Setting s = enabled(module);
                // Aim, Trigger and ESP already have a game key above.
                if ((s == Setting.AIM || s == Setting.TRIGGER || s == Setting.ESP) && s.bind.isEmpty()) continue;
                list.add(new Bind(TITLES.get(module), null, s));
            }
        }
        for (Setting s : Setting.ALL) {
            if (!s.isKey) continue;
            String owner = s.tab.equals("Freecam") ? "Камера: " + s.label
                    : s.tab.equals("Items") ? "Фильтр предметов" : s.label;
            list.add(new Bind(owner, null, s));
        }
        return list;
    }

    /** True if two client functions share this key name. */
    private static boolean conflict(String key) {
        if (key.isEmpty() || key.equals("key.keyboard.unknown")) return false;
        long uses = Setting.ALL.stream().filter(s -> (s.toggle || s.isKey) && s.bind.equals(key)).count();
        for (KeyMapping mapping : Hud.keys()) {
            if (mapping.saveString().equals(key)) uses++;
        }
        return uses > 1;
    }

    /** Rectangle with rounded corners. */
    static void round(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2, int color) {
        int[] inset = {4, 2, 1, 1};
        for (int i = 0; i < inset.length; i++) {
            g.fill(x1 + inset[i], y1 + i, x2 - inset[i], y1 + i + 1, color);
            g.fill(x1 + inset[i], y2 - i - 1, x2 - inset[i], y2 - i, color);
        }
        g.fill(x1, y1 + 4, x2, y2 - 4, color);
    }

    /** Rounded card with a thin border. */
    static void panel(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2, int color) {
        round(g, x1, y1, x2, y2, BORDER);
        round(g, x1 + 1, y1 + 1, x2 - 1, y2 - 1, color);
    }

    private static boolean inside(double x, double y, int x1, int y1, int x2, int y2) {
        return x >= x1 && x < x2 && y >= y1 && y < y2;
    }

    private void toggleSwitch(GuiGraphicsExtractor g, Setting s, int x, int y) {
        float target = s.on() ? 1 : 0;
        float now = knobs.getOrDefault(s, target);
        now += (target - now) * 0.3F;
        knobs.put(s, now);
        round(g, x, y, x + 20, y + 10, s.on() ? Fx.accent(x) : OFF);
        int knob = x + 1 + Math.round(now * 10);
        round(g, knob, y + 1, knob + 8, y + 9, s.on() ? 0xFF0A0A0A : WHITE);
    }

    private String bindName(Setting s) {
        if (s == binding2) return "нажми...";
        return s.bind.isEmpty() ? "" : "[" + Hud.keyName(s.bind) + "]";
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        // Short slide-in when the menu opens.
        float t = Math.min(1, (System.currentTimeMillis() - openedAt) / 180.0F);
        top = (height - H) / 2 + Math.round((1 - t) * (1 - t) * 14);

        // The menu is left out of a clean screenshot.
        if (CleanShot.hiding()) return;
        Hud.move(mouseX, mouseY, g);
        Hud.render(minecraft, g);
        g.nextStratum();
        g.fill(0, 0, width, height, 0x70000000);
        Fx.wash(g, width, height);
        Fx.particles(g, width, height);
        Fx.glow(g, left, top, left + W, top + H);
        panel(g, left, top, left + W, top + H, BG);
        Fx.line(g, left + 6, left + W - 6, top + 1);
        panel(g, left + 4, top + 4, left + SIDE - 4, top + H - 4, CARD);
        g.text(font, "✦ leg1tka", left + 12, top + 12, Fx.accent(0));
        g.text(font, "Категории", left + 12, top + 26, GREY);
        g.text(font, "Настройки", left + 12, top + 152, GREY);
        for (int i = 0; i < TABS.length; i++) {
            int y = top + tabY(i);
            boolean hover = inside(mouseX, mouseY, left + 8, y, left + SIDE - 8, y + 15);
            if (tab == i || hover) round(g, left + 8, y, left + SIDE - 8, y + 15, tab == i ? 0xFF26272B : HOVER);
            if (tab == i) g.fill(left + 8, y + 3, left + 10, y + 12, Fx.accent(y));
            g.text(font, ICONS[i], left + 13, y + 4, tab == i ? WHITE : GREY);
            g.text(font, TABS[i], left + 26, y + 4, tab == i ? WHITE : GREY);
            int count = i == CONFIGS ? LegitAssistConfig.names().size() : i == FRIENDS ? Friends.NAMES.size() : 0;
            if (count > 0) {
                String badge = Integer.toString(count);
                int bx = left + SIDE - 14 - font.width(badge);
                round(g, bx - 4, y + 2, bx + font.width(badge) + 4, y + 13, WHITE);
                g.text(font, badge, bx, y + 4, 0xFF08090A, false);
            }
        }
        panel(g, left + 8, top + H - 34, left + SIDE - 8, top + H - 8, HOVER);
        g.text(font, "leg1tka", left + 15, top + H - 29, WHITE);
        g.text(font, "by JustVibe", left + 15, top + H - 19, GREY);

        nameBox.setVisible(listTab());
        nameBox.setY(top + 28);
        if (open != null) {
            drawSettings(g, mouseX, mouseY);
        } else if (listTab()) {
            drawList(g, mouseX, mouseY);
        } else if (tab == BINDS) {
            g.text(font, "Бинды", contentX() + 2, top + 12, WHITE);
            List<Bind> list = binds();
            scroll = Math.max(0, Math.min(scroll, list.size() - VISIBLE));
            for (int i = 0; i < VISIBLE && i + scroll < list.size(); i++) {
                Bind b = list.get(i + scroll);
                int y = rowY(i), x2 = left + W - 6;
                round(g, contentX(), y, x2, y + ROW - 2, CARD);
                g.text(font, b.label, contentX() + 7, y + 4, WHITE);
                String code = b.key != null ? b.key.saveString() : b.setting.bind;
                String value;
                if (b.key == null) value = b.setting == binding2 ? "нажми..." : code.isEmpty() ? "-" : bindName(b.setting);
                else value = b.key == binding ? "нажми..." : b.key.isUnbound() ? "-" : Hud.keyName(code);
                boolean clash = conflict(code);
                if (clash) value = "! " + value;
                g.text(font, value, x2 - 7 - font.width(value), y + 4, clash ? 0xFFFF5566 : ACCENT);
            }
            g.text(font, "Колесо: листать, ПКМ: убрать", contentX() + 2, top + H - 13, GREY);
        } else {
            g.text(font, TABS[tab], contentX() + 2, top + 12, WHITE);
            Fx.line(g, contentX() + 2, contentX() + 60, top + 23);
            String[] modules = MODULES[tab];
            if (modules.length == 0) g.text(font, "Пока пусто", contentX() + 5, top + 36, GREY);
            scroll = Math.max(0, Math.min(scroll, modules.length - CARDS));
            for (int i = 0; i < CARDS && i + scroll < modules.length; i++) {
                String module = modules[i + scroll];
                Setting s = enabled(module);
                int x = contentX(), x2 = left + W - 6, y = cardY(i);
                boolean over = inside(mouseX, mouseY, x, y, x2, y + CARD_H);
                if (over) Fx.glow(g, x, y, x2, y + CARD_H);
                if (s.on()) round(g, x - 1, y - 1, x2 + 1, y + CARD_H + 1, Fx.accent(y) & 0x80FFFFFF);
                panel(g, x, y, x2, y + CARD_H, over ? HOVER : CARD);
                panel(g, x + 4, y + 4, x + 25, y + CARD_H - 4, s.on() ? 0xFF4A4B50 : HOVER);
                g.centeredText(font, Component.literal(ICONS[tab]), x + 15, y + 11, WHITE);
                g.text(font, TITLES.get(module), x + 31, y + 5, s.on() ? WHITE : 0xFFC8C8C8);
                g.text(font, HINTS.getOrDefault(module, "Быстрое использование предмета"), x + 31, y + 17, GREY);
                panel(g, x2 - 25, y + 5, x2 - 6, y + CARD_H - 5, HOVER);
                g.centeredText(font, Component.literal("⚙"), x2 - 15, y + 11, WHITE);
                toggleSwitch(g, s, x2 - 50, y + 10);
                if (s.on()) Fx.line(g, x + 8, x2 - 8, y + CARD_H - 2);
                String bind = bindName(s);
                g.text(font, bind, x2 - 56 - font.width(bind), y + 11, GREY);
            }
        }
        if (open != null) scrollBar(g, rows().size(), VISIBLE, rowY(0), rowY(VISIBLE) - 2);
        else if (tab == BINDS) scrollBar(g, binds().size(), VISIBLE, rowY(0), rowY(VISIBLE) - 2);
        else if (!listTab()) scrollBar(g, MODULES[tab].length, CARDS, cardY(0), cardY(CARDS) - 3);
        super.extractRenderState(g, mouseX, mouseY, delta);
    }

    private void scrollBar(GuiGraphicsExtractor g, int total, int shown, int y1, int y2) {
        if (total <= shown) return;
        int length = Math.max(12, (y2 - y1) * shown / total);
        int y = y1 + (y2 - y1 - length) * Math.min(scroll, total - shown) / (total - shown);
        int x = left + W - 4;
        g.fill(x, y1, x + 2, y2, OFF);
        g.fill(x, y, x + 2, y + length, Fx.accent(y));
    }

    /** Friends and configs share one layout: a name field and a list of rows. */
    private boolean listTab() {
        return tab == FRIENDS || tab == CONFIGS;
    }

    private List<String> listItems() {
        return tab == FRIENDS ? Friends.NAMES : LegitAssistConfig.names();
    }

    private void drawList(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        boolean friends = tab == FRIENDS;
        g.text(font, TABS[tab], contentX() + 2, top + 12, WHITE);
        int x1 = contentX() + 206, x2 = left + W - 6;
        round(g, x1, top + 28, x2, top + 44, inside(mouseX, mouseY, x1, top + 28, x2, top + 44) ? HOVER : CARD);
        g.centeredText(font, Component.literal(friends ? "Добавить" : "Создать"), (x1 + x2) / 2, top + 32, WHITE);
        List<String> items = listItems();
        scroll = Math.max(0, Math.min(scroll, items.size() - (VISIBLE - 2)));
        if (items.isEmpty()) g.text(font, "Список пуст", contentX() + 5, top + 56, GREY);
        for (int i = 0; i < VISIBLE - 2 && i + scroll < items.size(); i++) {
            String name = items.get(i + scroll);
            int y = rowY(i + 1) + 5;
            boolean active = !friends && name.equals(LegitAssistConfig.current);
            round(g, contentX(), y, x2, y + ROW - 2, active ? OFF : CARD);
            g.text(font, name, contentX() + 7, y + 4, friends ? Friends.COLOR : WHITE);
            if (active) g.text(font, "активен", x2 - 7 - font.width("активен"), y + 4, ACCENT);
            else g.text(font, "X", x2 - 13, y + 4, 0xFFFF5566);
        }
    }

    private void addEntry() {
        boolean added = tab == FRIENDS ? Friends.add(nameBox.getValue())
                : LegitAssistConfig.create(nameBox.getValue());
        if (added) nameBox.setValue("");
    }

    private void drawSettings(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        g.text(font, "< " + TITLES.get(open), contentX() + 2, top + 12, Fx.accent(0));
        Fx.line(g, contentX() + 2, contentX() + 120, top + 23);
        List<Setting> rows = rows();
        if (rows.isEmpty()) g.centeredText(font, Component.literal("Дополнительных настроек нет"),
                (contentX() + left + W - 6) / 2, top + H / 2 - 4, GREY);
        int x1 = contentX(), x2 = left + W - 6;
        scroll = Math.max(0, Math.min(scroll, rows.size() - VISIBLE));
        for (int i = 0; i < VISIBLE && i + scroll < rows.size(); i++) {
            Setting s = rows.get(i + scroll);
            int y = rowY(i);
            round(g, x1, y, x2, y + ROW - 2, inside(mouseX, mouseY, x1, y, x2, y + ROW) ? HOVER : CARD);
            g.text(font, s.label, x1 + 7, y + 4, WHITE);
            if (s.toggle) {
                String bind = bindName(s);
                g.text(font, bind, x2 - 34 - font.width(bind), y + 4, GREY);
                toggleSwitch(g, s, x2 - 28, y + 3);
            } else if (s.isButton) {
                String v = s.bind.isEmpty() ? "не задан" : s.bind.substring(s.bind.indexOf('|') + 1);
                v = font.plainSubstrByWidth(v, 180);
                g.text(font, v, x2 - 6 - font.width(v), y + 4, ACCENT);
            } else if (s.isKey) {
                String v = bindName(s);
                g.text(font, v, x2 - 6 - font.width(v), y + 4, ACCENT);
            } else if (s.options != null) {
                String v = "< " + s.options[s.index()] + " >";
                g.text(font, v, x2 - 6 - font.width(v), y + 4, ACCENT);
            } else {
                String v = s.step < 1 ? String.format("%.1f", s.value) : Integer.toString((int) Math.round(s.value));
                g.text(font, v, x2 - 108 - font.width(v), y + 4, GREY);
                int fill = (int) ((s.value - s.min) / (s.max - s.min) * 90);
                g.fill(x2 - 100, y + 6, x2 - 10, y + 8, OFF);
                g.fill(x2 - 100, y + 6, x2 - 100 + fill, y + 8, Fx.accent(y));
                round(g, x2 - 105 + fill, y + 2, x2 - 95 + fill, y + 12, Fx.accent(y) & 0x80FFFFFF);
                round(g, x2 - 104 + fill, y + 3, x2 - 96 + fill, y + 11, WHITE);
            }
        }
    }

    private void drag(double mouseX) {
        double t = LegitAssistConfig.clamp((mouseX - (left + W - 106)) / 90.0, 0, 1);
        dragging.set(dragging.min + t * (dragging.max - dragging.min));
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double x = event.x(), y = event.y();
        boolean leftButton = event.button() == InputConstants.MOUSE_BUTTON_LEFT;
        boolean middle = event.button() == InputConstants.MOUSE_BUTTON_MIDDLE;
        if (binding2 != null) {
            binding2.bind = InputConstants.Type.MOUSE.getOrCreate(event.button()).getName();
            binding2.held = true;
            binding2 = null;
            LegitAssistConfig.save();
            return true;
        }
        if (binding != null) {
            binding.setKey(InputConstants.Type.MOUSE.getOrCreate(event.button()));
            binding = null;
            KeyMapping.resetMapping();
            LegitAssistConfig.save();
            return true;
        }
        // The menu is on top: a HUD panel gets the click only outside of it.
        if (leftButton && !inside(x, y, left, top, left + W, top + H) && Hud.press(x, y)) return true;
        for (int i = 0; i < TABS.length; i++) {
            if (inside(x, y, left + 8, top + tabY(i), left + SIDE - 8, top + tabY(i) + 15)) {
                if (tab != i) nameBox.setValue("");
                tab = i;
                open = null;
                binding = null;
                scroll = 0;
                return true;
            }
        }
        int x2 = left + W - 6;
        if (open != null) {
            if (inside(x, y, contentX(), top + 6, contentX() + 140, top + 24)) {
                open = null;
                scroll = 0;
                return true;
            }
            List<Setting> rows = rows();
            for (int i = 0; i < VISIBLE && i + scroll < rows.size(); i++) {
                Setting s = rows.get(i + scroll);
                if (!inside(x, y, contentX(), rowY(i), x2, rowY(i) + ROW)) continue;
                if (middle) {
                    if (s.toggle) binding2 = s;
                } else if (!leftButton) {
                    s.reset();
                } else if (s.toggle) {
                    s.toggle();
                } else if (s.isButton) {
                    FastUse.learn(minecraft, s);
                } else if (s.isKey) {
                    binding2 = s;
                } else if (s.options != null) {
                    s.value = (s.index() + 1) % s.options.length;
                } else if (x >= x2 - 106) {
                    dragging = s;
                    drag(x);
                }
                LegitAssistConfig.save();
                return true;
            }
        } else if (listTab()) {
            int bx = contentX() + 206;
            if (leftButton && inside(x, y, bx, top + 28, x2, top + 44)) {
                addEntry();
                return true;
            }
            List<String> items = listItems();
            for (int i = 0; i < VISIBLE - 2 && i + scroll < items.size(); i++) {
                int rowTop = rowY(i + 1) + 5;
                if (!leftButton || !inside(x, y, contentX(), rowTop, x2, rowTop + ROW - 2)) continue;
                if (x >= x2 - 20) {
                    if (tab == FRIENDS) Friends.remove(i + scroll);
                    else LegitAssistConfig.delete(items.get(i + scroll));
                } else if (tab == CONFIGS) {
                    LegitAssistConfig.select(items.get(i + scroll));
                }
                return true;
            }
        } else if (tab == BINDS) {
            List<Bind> list = binds();
            for (int i = 0; i < VISIBLE && i + scroll < list.size(); i++) {
                if (!inside(x, y, contentX(), rowY(i), x2, rowY(i) + ROW)) continue;
                Bind b = list.get(i + scroll);
                binding = null;
                if (leftButton) {
                    if (b.key != null) binding = b.key;
                    else binding2 = b.setting;
                } else if (b.key == null) {
                    b.setting.bind = "";
                    LegitAssistConfig.save();
                } else if (b.key != LegitAssistClient.openGuiKey) {
                    b.key.setKey(InputConstants.UNKNOWN);
                    KeyMapping.resetMapping();
                    LegitAssistConfig.save();
                }
                return true;
            }
        } else {
            String[] modules = MODULES[tab];
            for (int i = 0; i < CARDS && i + scroll < modules.length; i++) {
                int cy = cardY(i);
                if (!inside(x, y, contentX(), cy, x2, cy + CARD_H)) continue;
                String module = modules[i + scroll];
                if (middle) {
                    binding2 = enabled(module);
                } else if (!leftButton || x >= x2 - 25) {
                    open = module;
                    scroll = 0;
                } else {
                    enabled(module).toggle();
                    LegitAssistConfig.save();
                }
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        Setting size = inside(x, y, left, top, left + W, top + H) ? null
                : Hud.contains(minecraft, x, y) ? Setting.HUD_SIZE
                : Hud.containsUse(x, y) ? Setting.USE_HUD_SIZE : null;
        if (size != null) {
            size.set(size.value + Math.signum(scrollY) * 5);
            LegitAssistConfig.save();
            return true;
        }
        scroll -= (int) Math.signum(scrollY);
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (dragging != null) {
            drag(event.x());
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        dragging = null;
        Hud.release();
        LegitAssistConfig.save();
        return super.mouseReleased(event);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (binding2 != null) {
            if (!event.isEscape()) {
                binding2.bind = InputConstants.getKey(event).getName();
                binding2.held = true;
            }
            binding2 = null;
            LegitAssistConfig.save();
            return true;
        }
        if (binding != null) {
            // Esc cancels. Right click on the row clears the binding.
            if (!event.isEscape()) binding.setKey(InputConstants.getKey(event));
            binding = null;
            KeyMapping.resetMapping();
            LegitAssistConfig.save();
            return true;
        }
        if (listTab() && nameBox.isFocused() && event.isConfirmation()) {
            addEntry();
            return true;
        }
        if (LegitAssistClient.openGuiKey.matches(event)) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void removed() {
        LegitAssistConfig.save();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
