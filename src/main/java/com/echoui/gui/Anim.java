package com.echoui.gui;

/** Helper animasi & warna. Semua primitif, tanpa alokasi per frame. */
public final class Anim {
    private Anim() {}

    public static float clamp(float v, float lo, float hi) {
        return v < lo ? lo : Math.min(v, hi);
    }

    public static float clamp01(float v) {
        return clamp(v, 0f, 1f);
    }

    public static float easeOutCubic(float t) {
        float u = 1f - clamp01(t);
        return 1f - u * u * u;
    }

    public static float easeInCubic(float t) {
        t = clamp01(t);
        return t * t * t;
    }

    /** Menuju target secara halus (frame-rate independent enough untuk UI). */
    public static float approach(float cur, float target, float dt, float rate) {
        float k = rate * dt;
        if (k >= 1f) return target;
        float n = cur + (target - cur) * k;
        return Math.abs(target - n) < 0.002f ? target : n;
    }

    /** Kalikan alpha warna ARGB dengan f (0..1). */
    public static int mulAlpha(int argb, float f) {
        int a = (int) ((argb >>> 24) * clamp01(f));
        return (a << 24) | (argb & 0xFFFFFF);
    }

    /** Set alpha absolut (0..1) pada warna RGB/ARGB. */
    public static int setAlpha(int argb, float a) {
        return ((int) (clamp01(a) * 255f) << 24) | (argb & 0xFFFFFF);
    }

    public static int lerpColor(int a, int b, float t) {
        if (t <= 0f) return a;
        if (t >= 1f) return b;
        int aa = a >>> 24, ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255;
        int ba = b >>> 24, br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255;
        return ((int) (aa + (ba - aa) * t) << 24)
                | ((int) (ar + (br - ar) * t) << 16)
                | ((int) (ag + (bg - ag) * t) << 8)
                | (int) (ab + (bb - ab) * t);
    }
}
