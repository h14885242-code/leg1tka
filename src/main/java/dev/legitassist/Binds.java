package dev.legitassist;

import com.mojang.blaze3d.platform.InputConstants;

import java.util.HashSet;
import java.util.Set;

/** One "is this bind held" check for keys and mouse buttons. */
public final class Binds {
    /** Held mouse buttons, filled by KeyMappingMixin. */
    public static final Set<String> MOUSE = new HashSet<>();

    private Binds() {}

    public static boolean down(String name) {
        if (name.isEmpty()) return false;
        if (name.startsWith("key.mouse.")) return MOUSE.contains(name);
        return InputConstants.isKeyDown(InputConstants.getKey(name).getValue());
    }
}
