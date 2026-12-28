package dev.legitassist;

import java.util.ArrayList;
import java.util.List;

/** One row of the menu. Toggles use 0/1, choices use the option index. */
public final class Setting {
    public static final List<Setting> ALL = new ArrayList<>();

    public final String tab, key, label;
    public final double min, max, step;
    public final String[] options;
    public final boolean toggle;
    private final double def;
    public double value;
    /** Bound key name for toggles, empty if none. */
    public String bind = "";
    private String defBind = "";
    public boolean isKey;
    /** A clickable row; bind holds the remembered item. */
    public boolean isButton;
    public boolean held;

    private Setting(String tab, String key, String label, double def, double min, double max, double step,
                    boolean toggle, String[] options) {
        this.tab = tab; this.key = key; this.label = label; this.def = def; this.value = def;
        this.min = min; this.max = max; this.step = step; this.toggle = toggle; this.options = options;
        ALL.add(this);
    }

    private static Setting flag(String tab, String key, String label, boolean def) {
        return new Setting(tab, key, label, def ? 1 : 0, 0, 1, 1, true, null);
    }

    private static Setting slider(String tab, String key, String label, double def, double min, double max, double step) {
        return new Setting(tab, key, label, def, min, max, step, false, null);
    }

    private static Setting choice(String tab, String key, String label, int def, String... options) {
        return new Setting(tab, key, label, def, 0, options.length - 1, 1, false, options);
    }

    private static Setting key(String tab, String key, String label, String def) {
        Setting s = new Setting(tab, key, label, 0, 0, 0, 1, false, null);
        s.isKey = true;
        s.bind = s.defBind = def;
        return s;
    }

    public boolean on() {
        return !LegitAssistConfig.hidden && !(CleanShot.hiding() && visual()) && value > 0.5;
    }

    /** Settings that draw something on screen. */
    private boolean visual() {
        return key.equals("showfov") || java.util.Set.of("ESP", "TargetESP", "Items", "Chest", "Trapped",
                "Shulker", "Ender", "Barrel", "Hotkeys HUD", "FastUse HUD", "Interface", "Timers").contains(tab);
    }
    public int index() { return (int) value; }
    public void toggle() {
        value = on() ? 0 : 1;
        // Only whole modules make a sound, not the options inside them.
        if (label.equals("Включено")) Sounds.toggled(on());
    }
    public void reset() {
        value = def;
        if (isKey || isButton) bind = defBind;
    }

    public void set(double v) {
        if (!Double.isFinite(v)) return;
        value = Math.max(min, Math.min(max, Math.round(v / step) * step));
    }

    public static final Setting AIM = flag("Aim", "aim", "Включено", false);
    public static final Setting FOV = slider("Aim", "fov", "Угол захвата (FOV)", 90, 10, 360, 5);
    // Declaration order is the order in the menu: movement, point, targets, range, other.
    public static final Setting SPEED = slider("Aim", "speed", "Движение: скорость", 4, 0.5, 15, 0.5);
    public static final Setting V_SPEED = slider("Aim", "vspeed", "Движение: по вертикали %", 70, 0, 100, 5);
    public static final Setting SMOOTH = slider("Aim", "smooth", "Движение: плавность", 5, 1, 10, 0.5);
    public static final Setting SENS = slider("Aim", "sens", "Движение: чувствительность %", 100, 25, 200, 5);
    public static final Setting DEADZONE = slider("Aim", "deadzone", "Движение: мёртвая зона, °", 0.3, 0, 3, 0.1);
    public static final Setting REACTION = slider("Aim", "reaction", "Движение: реакция, мс", 150, 0, 500, 10);
    public static final Setting DRIFT = slider("Aim", "drift2", "Движение: покачивание", 0, 0, 3, 0.1);

    public static final Setting POINT = choice("Aim", "point", "Точка", 0, "Авто", "Макушка", "Голова", "Шея",
            "Верх корпуса", "Центр", "Низ корпуса", "Ноги");
    /** Points the automatic mode may pick, in the order of the POINT options after "auto". */
    public static final Setting[] POINTS = {
            flag("Aim", "pttop", "Авто: макушка", false), flag("Aim", "pthead", "Авто: голова", true),
            flag("Aim", "ptneck", "Авто: шея", true), flag("Aim", "ptupper", "Авто: верх корпуса", true),
            flag("Aim", "ptcenter", "Авто: центр", true), flag("Aim", "ptlower", "Авто: низ корпуса", true),
            flag("Aim", "ptlegs", "Авто: ноги", false)
    };

    public static final Setting T_PLAYERS = flag("Aim", "tplayers", "Цель: игроки", true);
    public static final Setting T_BOTS = flag("Aim", "tbots", "Цель: боты (нет в табе)", false);
    public static final Setting T_MOBS = flag("Aim", "tmobs", "Цель: мобы", false);
    public static final Setting T_ANIMALS = flag("Aim", "tanimals", "Цель: животные", false);
    public static final Setting T_OTHER = flag("Aim", "tother", "Цель: другие существа", false);
    public static final Setting T_INVIS = flag("Aim", "tinvis", "Цель: невидимые", true);

    public static final Setting DISTANCE = slider("Aim", "distance", "Дистанция", 6, 2, 12, 0.5);
    public static final Setting VISIBLE_ONLY = flag("Aim", "visible", "Проверка видимости", true);
    public static final Setting SHOW_FOV = flag("Aim", "showfov", "Показывать круг FOV", false);
    public static final Setting AIM_CLICK = flag("Aim", "aimclick", "Только при атаке", false);
    public static final Setting AIM_WEAPON = flag("Aim", "aimweapon", "Только меч / топор", false);

    public static final Setting MACE = flag("Mace", "mace", "Включено", false);
    public static final Setting MACE_PLAYERS = flag("Mace", "maceplayers", "Цель: игроки", true);
    public static final Setting MACE_FRIENDS = flag("Mace", "macefriends", "Цель: друзья и союзники", false);
    public static final Setting MACE_BOTS = flag("Mace", "macebots", "Цель: боты (нет в табе)", false);
    public static final Setting MACE_INVIS = flag("Mace", "maceinvis", "Цель: невидимые", true);
    public static final Setting MACE_POINT = choice("Mace", "macepoint", "Точка", 4,
            "Голова", "Шея", "Верх корпуса", "Корпус", "Авто");
    public static final Setting MACE_FOV = slider("Mace", "macefov", "Угол захвата", 60, 0, 360, 5);
    public static final Setting MACE_RANGE = slider("Mace", "macerange", "Дистанция", 6, 2, 12, 0.5);
    public static final Setting MACE_VISIBLE = flag("Mace", "macevisible", "Проверка видимости", true);
    public static final Setting MACE_FALL = slider("Mace", "macefall", "Мин. высота падения", 1.5, 0, 20, 0.5);
    public static final Setting MACE_SWITCH = flag("Mace", "maceswitch", "Переключать на булаву", true);
    public static final Setting MACE_RESTORE = flag("Mace", "macerestore", "Вернуть прошлый слот", true);

    public static final Setting UI_FX = flag("Interface", "uifx", "Включено", true);
    public static final Setting UI_THEME = choice("Interface", "uitheme", "Тема", 0,
            "Неон", "Закат", "Мята", "Кровь", "Монохром");

    public static final Setting TOTEM = flag("Totem", "totem", "Включено", false);
    public static final Setting TOTEM_OPEN = slider("Totem", "totemopen", "Открыть инвентарь через, мс", 100, 0, 2000, 50);
    public static final Setting TOTEM_TAKE = slider("Totem", "totemtake", "Взять тотем через, мс", 150, 0, 2000, 50);
    public static final Setting TOTEM_CLOSE = slider("Totem", "totemclose", "Закрыть через, мс", 100, 0, 2000, 50);

    public static final Setting TRIGGER = flag("Trigger", "trigger", "Включено", false);
    public static final Setting MODE = choice("Trigger", "mode", "Режим", 1, "Только криты", "Умный", "Всегда");
    public static final Setting CHARGE = slider("Trigger", "charge", "Зарядка удара %", 95, 50, 100, 1);
    public static final Setting DELAY_MIN = slider("Trigger", "delaymin", "Мин. задержка, мс", 0, 0, 500, 10);
    public static final Setting DELAY_MAX = slider("Trigger", "delaymax", "Макс. задержка, мс", 50, 0, 500, 10);
    public static final Setting RANGE = slider("Trigger", "range", "Дальность", 3, 1.5, 3, 0.1);
    public static final Setting SPRINT_RESET = flag("Trigger", "sprintreset", "Сброс спринта для крита", true);
    public static final Setting TRIG_WEAPON = flag("Trigger", "trigweapon", "Только меч / топор", true);
    public static final Setting TRIG_INVIS = flag("Trigger", "triginvis", "Бить невидимых", true);

    public static final Setting TRIG_MOBS = flag("Trigger", "trigmobs", "Бить мобов", false);
    public static final Setting TRIG_DEBUG = flag("Trigger", "trigdebug", "Показывать причину", false);

    public static final Setting ESP = flag("ESP", "esp", "Включено", false);
    public static final Setting OUTLINE = flag("ESP", "outline", "Выделять тело", true);
    public static final Setting ESP_TYPE = choice("ESP", "esptype", "Вид", 0, "Обводка", "3D боксы");
    public static final Setting NAMES = flag("ESP", "names", "Ники", true);
    public static final Setting ITEMS = flag("ESP", "items", "Предметы и броня", true);
    public static final Setting INVIS = flag("ESP", "invis", "Надпись «Невидимость»", true);

    public static final Setting NO_HURT = flag("NoHurtCam", "nohurt", "Включено", false);
    public static final Setting FREECAM = flag("Freecam", "freecam", "Включено", false);
    public static final Setting CAM_SPEED = slider("Freecam", "camspeed", "Скорость полёта", 10, 1, 40, 1);
    public static final Setting CAM_FAST = slider("Freecam", "camfast", "Быстрый подъём", 25, 5, 80, 1);
    public static final Setting CAM_FORWARD = key("Freecam", "camforward", "Вперёд", "key.keyboard.w");
    public static final Setting CAM_BACK = key("Freecam", "camback", "Назад", "key.keyboard.s");
    public static final Setting CAM_LEFT = key("Freecam", "camleft", "Влево", "key.keyboard.a");
    public static final Setting CAM_RIGHT = key("Freecam", "camright", "Вправо", "key.keyboard.d");
    public static final Setting CAM_UP = key("Freecam", "camup", "Вверх", "key.keyboard.space");
    public static final Setting CAM_DOWN = key("Freecam", "camdown", "Вниз", "key.keyboard.left.shift");
    public static final Setting CAM_FAST_UP = key("Freecam", "camfastup", "Вверх быстро", "key.keyboard.left.control");

    private static final String[] COLORS = {"Жёлтый", "Фиолетовый", "Розовый", "Коричневый",
            "Красный", "Зелёный", "Голубой", "Синий", "Белый"};
    private static final int[] RGB = {0xFFFFD83D, 0xFFA24BFF, 0xFFFF62C0, 0xFFA5703B,
            0xFFFF4444, 0xFF4CE06A, 0xFF4FE3FF, 0xFF4C6BFF, 0xFFFFFFFF};

    /** ARGB value of a color choice. */
    public int color() {
        return RGB[index()];
    }

    /** Settings of one BlockESP type. */
    public record Block(Setting enabled, Setting color, Setting range, Setting width, Setting box, Setting outline) {}

    private static Block block(String tab, String id, int color) {
        return new Block(flag(tab, id, "Включено", false),
                choice(tab, id + "color", "Цвет", color, COLORS),
                slider(tab, id + "range", "Дальность", 256, 8, 512, 8),
                slider(tab, id + "width", "Толщина контура", 2, 1, 8, 0.5),
                flag(tab, id + "box", "Box ESP (заливка)", true),
                flag(tab, id + "outline", "Outline ESP (контур)", true));
    }

    public static final Block CHEST = block("Chest", "chest", 0);
    public static final Block TRAPPED = block("Trapped", "trapped", 4);
    public static final Block SHULKER = block("Shulker", "shulker", 1);
    public static final Block ENDER = block("Ender", "ender", 2);
    public static final Block BARREL = block("Barrel", "barrel", 3);

    public static final Setting ITEM_ESP = flag("Items", "itemesp", "Включено", false);
    public static final Setting ITEM_BOX = flag("Items", "itembox", "Бокс", true);
    public static final Setting ITEM_NAME = flag("Items", "itemname", "Название", true);
    public static final Setting ITEM_COUNT = flag("Items", "itemcount", "Количество", true);
    public static final Setting ITEM_DISTANCE = flag("Items", "itemdist", "Расстояние", true);
    public static final Setting TIMERS = flag("Timers", "timers", "Включено", false);
    public static final Setting TIMERS_SIZE = slider("Timers", "timerssize", "Размер текста", 1, 0.5, 3, 0.1);
    public static final Setting TIMERS_COLOR = choice("Timers", "timerscolor", "Цвет", 0, COLORS);

    public static final Setting ITEM_COLOR = choice("Items", "itemcolor", "Цвет", 6, COLORS);
    public static final Setting ITEM_RANGE = slider("Items", "itemrange", "Дальность", 48, 8, 128, 8);
    public static final Setting ITEM_WIDTH = slider("Items", "itemwidth", "Толщина контура", 2, 1, 8, 0.5);
    public static final Setting ITEM_FILTER = choice("Items", "itemfilter", "Фильтр", 0,
            "Все предметы", "Только из списка", "Скрывать список");
    public static final Setting ITEM_FILTER_KEY = key("Items", "itemfilterkey", "В список / из списка", "");

    public static final Setting FAST = flag("FastUse", "fastuse", "Включено", true);
    public static final Setting FAST_DELAY = slider("FastUse", "fastdelay", "Скорость: задержка, мс", 100, 0, 1000, 50);
    public static final Setting FAST_BACK = flag("FastUse", "fastback", "Вернуть предмет обратно", true);

    public record Item(String name, Setting enabled, Setting key, Setting rule) {}

    private static Item item(String id, String name) {
        Setting enabled = flag("FastUse", id, name, false);
        Setting key = key("FastUse", id + "key", name + ": клавиша", "");
        Setting rule = new Setting("FastUse", id + "rule", name + ": взять из руки", 0, 0, 0, 1, false, null);
        rule.isButton = true;
        return new Item(name, enabled, key, rule);
    }

    private static Item firework() {
        Item item = item("firework", "Фейерверк");
        // Any firework rocket matches, so there is nothing to learn.
        item.rule().bind = item.rule().defBind = "item.minecraft.firework_rocket|";
        return item;
    }

    public static final Item[] FAST_ITEMS = {
            item("disorient", "Дезориентация"), item("dust", "Явная пыль"), item("trap", "Трапка"),
            item("pearl", "Эндер-жемчуг"), item("snowball", "Снежок"), item("aura", "Божья аура"),
            firework(), item("custom1", "Свой предмет 1"), item("custom2", "Свой предмет 2"),
            item("custom3", "Свой предмет 3")
    };

    public static final Setting FISH = flag("Fish", "fish", "Включено", false);
    public static final Setting FISH_REEL = slider("Fish", "fishreel", "Задержка подсечки, мс", 250, 0, 1000, 50);
    public static final Setting FISH_CAST = slider("Fish", "fishcast", "Задержка заброса, мс", 800, 300, 3000, 100);
    public static final Setting FISH_NOTIFY = flag("Fish", "fishnotify", "Уведомления", true);

    public static final Setting OUTLINE_COLOR = choice("ESP", "outlinecolor", "Цвет обводки", 8, COLORS);

    public static final Setting TARGET = flag("TargetESP", "target", "Включено", true);
    public static final Setting TARGET_MODE = choice("TargetESP", "targetmode", "Режим", 0, "Призраки", "Кольцо", "Кубы", "Цепи", "Молнии");
    public static final Setting TARGET_COLOR = choice("TargetESP", "targetcolor2", "Цвет", 8, COLORS);
    public static final Setting TARGET_SPEED = slider("TargetESP", "targetspeed", "Скорость", 1, 0.2, 3, 0.1);
    public static final Setting TARGET_SIZE = slider("TargetESP", "targetsize", "Размер", 1, 0.5, 2, 0.1);

    public static final Setting USE_HUD = flag("FastUse HUD", "usehud", "Включено", true);
    public static final Setting USE_HUD_SIZE = slider("FastUse HUD", "usehudsize", "Размер %", 100, 60, 200, 5);

    public static final Setting CLEAN_SHOT = flag("Screenshot", "cleanshot", "Включено", true);
    public static final Setting SOUND = flag("Sounds", "sound", "Включено", true);
    public static final Setting SOUND_VOLUME = slider("Sounds", "soundvolume", "Громкость %", 25, 5, 100, 5);

    public static final Setting HUD_KEYS = flag("Hotkeys HUD", "hudkeys", "Включено", true);
    public static final Setting HUD_SIZE = slider("Hotkeys HUD", "hudsize", "Размер %", 100, 60, 200, 5);
    public static final Setting HUD_ALPHA = slider("Hotkeys HUD", "hudalpha", "Непрозрачность %", 80, 20, 100, 5);
    public static final Setting HUD_COLOR = choice("Hotkeys HUD", "hudcolor2", "Цвет акцента", 8, COLORS);
}
