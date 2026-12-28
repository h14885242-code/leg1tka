package dev.legitassist;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Animated colors, glow and particles for the menu and the HUD. */
public final class Fx {
    /** Pairs of colors the accent flows between. */
    private static final int[][] THEMES = {{0x8A5CFF, 0x35D6FF}, {0xFF4F9A, 0xFFB14A}, {0x3CFFA0, 0x2AA8FF},
            {0xFF3B3B, 0xA24BFF}, {0xFFFFFF, 0x8A8A8A}};

    private Fx() {}

    /** Accent color at a horizontal position, so lines and switches shimmer. */
    public static int accent(int offset) {
        int[] theme = THEMES[Setting.UI_THEME.index()];
        double t = 0.5 + 0.5 * Math.sin(System.currentTimeMillis() / 600.0 + offset / 60.0);
        int color = 0xFF000000;
        for (int shift = 16; shift >= 0; shift -= 8) {
            int a = theme[0] >> shift & 0xFF, b = theme[1] >> shift & 0xFF;
            color |= (int) (a + (b - a) * t) << shift;
        }
        return color;
    }

    public static void line(GuiGraphicsExtractor g, int x1, int x2, int y) {
        for (int x = x1; x < x2; x += 2) g.fill(x, y, Math.min(x + 2, x2), y + 1, accent(x));
    }

    /** Soft halo: several faint layers, each a little larger than the one above. */
    public static void glow(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2) {
        if (!Setting.UI_FX.on()) return;
        for (int i = 6; i > 0; i--) {
            LegitAssistScreen.round(g, x1 - i, y1 - i, x2 + i, y2 + i, 0x0E000000 | accent(i * 25) & 0xFFFFFF);
        }
    }

    /** Faint accent light rising from the bottom of the screen. */
    public static void wash(GuiGraphicsExtractor g, int width, int height) {
        if (!Setting.UI_FX.on()) return;
        for (int i = 0; i < 12; i++) {
            int y = height - (12 - i) * height / 30;
            g.fill(0, y, width, height, 0x07000000 | accent(i * 12) & 0xFFFFFF);
        }
    }

    /** Slowly falling dots. Positions come from the clock, so nothing is stored. */
    public static void particles(GuiGraphicsExtractor g, int width, int height) {
        if (!Setting.UI_FX.on() || width <= 0 || height <= 0) return;
        double time = System.currentTimeMillis() / 1000.0;
        for (int i = 0; i < 70; i++) {
            int x = (int) ((i * 137 + Math.sin(time + i) * 8) % width);
            int y = (int) ((i * 71 + time * (8 + i % 7 * 3)) % height);
            int size = 1 + i % 2;
            g.fill(x, y, x + size, y + size, 0x90000000 | accent(i * 9) & 0xFFFFFF);
        }
    }
}
