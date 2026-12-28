package dev.legitassist;

import net.fabricmc.loader.api.FabricLoader;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public final class LegitAssistConfig {
    private static final Path FILE = FabricLoader.getInstance()
            .getConfigDir().resolve("optimalaim.properties");

    public static int hudX = 6;
    public static int hudY = 6;
    public static int useHudX = 6;
    public static int useHudY = 120;
    public static boolean hidden;
    /** Damage tilt value to restore when NoHurtCam is turned off, -1 if unchanged. */
    public static double hurtBefore = -1;
    /** Item names used by the ItemESP filter. */
    public static final java.util.Set<String> itemFilter = new java.util.LinkedHashSet<>();
    public static String unlock = ".1337";

    public static String current = "default";
    private static final java.util.TreeMap<String, Properties> profiles = new java.util.TreeMap<>();
    private static boolean readFailed;

    private LegitAssistConfig() {}

    public static void load() {
        // Carries settings over from the file names used by earlier versions.
        for (String name : new String[]{"leg1tka.properties", "legitassist.properties"}) {
            Path old = FILE.resolveSibling(name);
            if (!Files.exists(FILE) && Files.exists(old)) {
                try {
                    Files.move(old, FILE);
                } catch (Exception ignored) {
                    // The old file stays; defaults are used.
                }
            }
        }
        if (!Files.exists(FILE)) return;
        Properties file = new Properties();
        try (InputStream in = Files.newInputStream(FILE)) {
            file.load(in);
        } catch (Exception e) {
            // An unreadable file must not be overwritten: it holds every config.
            readFailed = true;
            return;
        }
        hidden = Boolean.parseBoolean(file.getProperty("hidden", "false"));
        unlock = file.getProperty("unlock", ".1337");
        hurtBefore = number(file, "hurtBefore", -1);
        for (net.minecraft.client.KeyMapping key : keys()) {
            String bound = file.getProperty("key." + key.getName());
            if (bound != null) key.setKey(com.mojang.blaze3d.platform.InputConstants.getKey(bound));
        }
        net.minecraft.client.KeyMapping.resetMapping();
        Friends.NAMES.clear();
        for (String name : file.getProperty("friends", "").split("\n")) {
            if (!name.isBlank()) Friends.NAMES.add(name);
        }

        profiles.clear();
        for (String key : file.stringPropertyNames()) {
            if (!key.startsWith("profile.")) continue;
            // profile.<name>.<setting>; names cannot contain dots.
            int dot = key.indexOf('.', 8);
            if (dot < 0) continue;
            profiles.computeIfAbsent(key.substring(8, dot), name -> new Properties())
                    .setProperty(key.substring(dot + 1), file.getProperty(key));
        }
        current = file.getProperty("current", "default");
        // A file from an earlier version has the settings without a prefix.
        if (profiles.isEmpty()) profiles.put(current, file);
        if (!profiles.containsKey(current)) current = profiles.firstKey();
        apply(profiles.get(current));
    }

    private static double number(Properties p, String key, double fallback) {
        try {
            return Double.parseDouble(p.getProperty(key, ""));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    /** Settings missing from the config get their default values. */
    private static void apply(Properties p) {
        for (Setting s : Setting.ALL) {
            s.reset();
            s.set(number(p, s.key, s.value));
            s.bind = p.getProperty("bind." + s.key, s.isKey || s.isButton ? s.bind : "");
        }
        itemFilter.clear();
        for (String name : p.getProperty("itemList", "").split("\n")) {
            if (!name.isBlank()) itemFilter.add(name);
        }
        useHudX = (int) number(p, "useHudX", 6);
        useHudY = (int) number(p, "useHudY", 120);
        hudX = (int) number(p, "hudX", 6);
        hudY = (int) number(p, "hudY", 6);
    }

    private static Properties snapshot() {
        Properties p = new Properties();
        for (Setting s : Setting.ALL) {
            p.setProperty(s.key, Double.toString(s.value));
            p.setProperty("bind." + s.key, s.bind);
        }
        p.setProperty("useHudX", Integer.toString(useHudX));
        p.setProperty("useHudY", Integer.toString(useHudY));
        p.setProperty("hudX", Integer.toString(hudX));
        p.setProperty("hudY", Integer.toString(hudY));
        p.setProperty("itemList", String.join("\n", itemFilter));
        return p;
    }

    public static java.util.List<String> names() {
        java.util.Set<String> names = new java.util.TreeSet<>(profiles.keySet());
        names.add(current);
        return java.util.List.copyOf(names);
    }

    /** Saves the current settings under a new name and switches to it. */
    public static boolean create(String input) {
        String name = input.trim();
        if (!name.matches("[\\p{L}\\p{N}_-]{1,24}") || names().contains(name)) return false;
        save();
        current = name;
        save();
        return true;
    }

    public static void select(String name) {
        Properties p = profiles.get(name);
        if (p == null || name.equals(current)) return;
        save();
        current = name;
        apply(p);
        save();
    }

    /** The active config cannot be deleted. */
    public static void delete(String name) {
        if (name.equals(current)) return;
        profiles.remove(name);
        save();
    }

    /** Stores the settings into the current config and writes all configs to the file. */
    public static void save() {
        if (readFailed) return;
        profiles.put(current, snapshot());
        Properties file = new Properties();
        file.setProperty("current", current);
        file.setProperty("hidden", Boolean.toString(hidden));
        file.setProperty("unlock", unlock);
        file.setProperty("hurtBefore", Double.toString(hurtBefore));
        file.setProperty("friends", String.join("\n", Friends.NAMES));
        for (net.minecraft.client.KeyMapping key : keys()) {
            file.setProperty("key." + key.getName(), key.saveString());
        }
        profiles.forEach((name, p) -> {
            for (String key : p.stringPropertyNames()) {
                file.setProperty("profile." + name + "." + key, p.getProperty(key));
            }
        });
        try {
            Files.createDirectories(FILE.getParent());
            try (OutputStream out = Files.newOutputStream(FILE)) {
                file.store(out, "leg1tka configs");
            }
        } catch (Exception ignored) {
            // Config saving must not crash the client.
        }
    }

    /** The client's own keys: not listed in the game's controls menu, so they are stored here. */
    private static net.minecraft.client.KeyMapping[] keys() {
        return new net.minecraft.client.KeyMapping[]{LegitAssistClient.openGuiKey, LegitAssistClient.toggleAimKey,
                LegitAssistClient.toggleTriggerKey, LegitAssistClient.toggleEspKey, LegitAssistClient.hideKey};
    }

    public static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    public static boolean holdsWeapon(net.minecraft.world.entity.player.Player player) {
        return player.getMainHandItem().is(net.minecraft.tags.ItemTags.SWORDS)
                || player.getMainHandItem().is(net.minecraft.tags.ItemTags.AXES)
                || player.getMainHandItem().is(net.minecraft.world.item.Items.MACE);
    }
}
