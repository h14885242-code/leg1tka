package dev.legitassist;

import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.List;

/** Players that aim assist and trigger bot ignore. Names are compared without case. */
public final class Friends {
    public static final int COLOR = 0xFF4CE06A;
    public static final List<String> NAMES = new ArrayList<>();

    private Friends() {}

    public static boolean is(Player player) {
        String name = player.getScoreboardName();
        return NAMES.stream().anyMatch(name::equalsIgnoreCase);
    }

    /** Returns false for an empty, malformed or already added name. */
    public static boolean add(String input) {
        String name = input.trim();
        // Offline servers may allow unusual names, so only spaces are rejected.
        if (name.isEmpty() || name.contains(" ") || NAMES.stream().anyMatch(name::equalsIgnoreCase)) return false;
        NAMES.add(name);
        LegitAssistConfig.save();
        return true;
    }

    public static void remove(int index) {
        if (index < 0 || index >= NAMES.size()) return;
        NAMES.remove(index);
        LegitAssistConfig.save();
    }
}
