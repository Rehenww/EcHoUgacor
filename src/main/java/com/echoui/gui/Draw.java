package com.echoui.gui;

import net.minecraft.client.gui.GuiGraphics;

/** Gambar primitif murah: hanya fill() — tanpa tekstur/shader. */
public final class Draw {
    private Draw() {}

    // inset per baris dari tepi atas, untuk radius 1..4
    private static final int[][] INSETS = { {}, {1}, {2, 1}, {3, 1, 1}, {4, 2, 1, 1} };

    /** Persegi sudut membulat tanpa overlap (aman untuk warna transparan). */
    public static void rrect(GuiGraphics g, int x1, int y1, int x2, int y2, int r, int c) {
        if ((c >>> 24) == 0) return;
        int w = x2 - x1, h = y2 - y1;
        if (w <= 0 || h <= 0) return;
        if (r <= 0 || w < 2 * r + 1 || h < 2 * r + 1) {
            g.fill(x1, y1, x2, y2, c);
            return;
        }
        r = Math.min(r, 4);
        int[] ins = INSETS[r];
        g.fill(x1, y1 + r, x2, y2 - r, c);
        for (int i = 0; i < r; i++) {
            int in = ins[i];
            g.fill(x1 + in, y1 + i, x2 - in, y1 + i + 1, c);
            g.fill(x1 + in, y2 - i - 1, x2 - in, y2 - i, c);
        }
    }
}
