package com.echoui.gui;

/**
 * Tema warna. Hanya angka ARGB: tanpa tekstur, tanpa shader, jadi nol beban memori.
 * Instance mutable dipakai juga untuk transisi halus antar tema.
 */
public final class Palette {
    public String id = "";
    public String nameKey = "";
    public int bg, panel, panelAlt, border, accent, accentDim, text, textDim, warn, bad, overlay;

    public Palette() {}

    private Palette(String id, int bg, int panel, int panelAlt, int border, int accent, int accentDim,
                    int text, int textDim, int warn, int bad, int overlay) {
        this.id = id;
        this.nameKey = "echoui.theme." + id;
        this.bg = bg; this.panel = panel; this.panelAlt = panelAlt; this.border = border;
        this.accent = accent; this.accentDim = accentDim; this.text = text; this.textDim = textDim;
        this.warn = warn; this.bad = bad; this.overlay = overlay;
    }

    public Palette set(Palette o) {
        id = o.id; nameKey = o.nameKey;
        bg = o.bg; panel = o.panel; panelAlt = o.panelAlt; border = o.border;
        accent = o.accent; accentDim = o.accentDim; text = o.text; textDim = o.textDim;
        warn = o.warn; bad = o.bad; overlay = o.overlay;
        return this;
    }

    /** Campur dua tema (t 0..1) tanpa alokasi. */
    public Palette blend(Palette a, Palette b, float t) {
        id = b.id; nameKey = b.nameKey;
        bg = Anim.lerpColor(a.bg, b.bg, t);
        panel = Anim.lerpColor(a.panel, b.panel, t);
        panelAlt = Anim.lerpColor(a.panelAlt, b.panelAlt, t);
        border = Anim.lerpColor(a.border, b.border, t);
        accent = Anim.lerpColor(a.accent, b.accent, t);
        accentDim = Anim.lerpColor(a.accentDim, b.accentDim, t);
        text = Anim.lerpColor(a.text, b.text, t);
        textDim = Anim.lerpColor(a.textDim, b.textDim, t);
        warn = Anim.lerpColor(a.warn, b.warn, t);
        bad = Anim.lerpColor(a.bad, b.bad, t);
        overlay = Anim.lerpColor(a.overlay, b.overlay, t);
        return this;
    }

    public static final Palette[] ALL = {
        new Palette("echo_night", 0xFF0A0F1A, 0xFF111A2B, 0xFF1B2740, 0xFF2C3E63, 0xFF37D6E8, 0xFF1F7C88,
                0xFFE8F1FF, 0xFF8FA3C4, 0xFFFFC857, 0xFFFF5D6C, 0xFF000000),
        new Palette("midnight", 0xFF0D0B1F, 0xFF15122E, 0xFF221E48, 0xFF3A3470, 0xFF8B7CFF, 0xFF4F46A8,
                0xFFEFEBFF, 0xFF9A93C9, 0xFFFFD479, 0xFFFF6B8B, 0xFF000000),
        new Palette("emerald", 0xFF08130F, 0xFF0E1F18, 0xFF173226, 0xFF25503C, 0xFF3DDC97, 0xFF1F8F5F,
                0xFFE6FFF3, 0xFF86B8A0, 0xFFFFD166, 0xFFFF6B6B, 0xFF000000),
        new Palette("amethyst", 0xFF160B1A, 0xFF22112B, 0xFF361B45, 0xFF5B2F73, 0xFFE56BFF, 0xFF9440B0,
                0xFFFFEBFF, 0xFFC29BD0, 0xFFFFD166, 0xFFFF6B8B, 0xFF000000),
        new Palette("sunset", 0xFF1A0E0B, 0xFF2A1812, 0xFF40261C, 0xFF6B3F2D, 0xFFFF8A4C, 0xFFB35727,
                0xFFFFF1E8, 0xFFC9A08A, 0xFFFFD166, 0xFFFF5D5D, 0xFF000000),
        new Palette("paper", 0xFFE9EDF3, 0xFFF7F9FC, 0xFFDDE3EC, 0xFFB7C2D3, 0xFF2563EB, 0xFF93B4F5,
                0xFF16202F, 0xFF5A6A82, 0xFFD97706, 0xFFDC2626, 0xFF1A2233),
        // Hitam murni: hemat baterai di layar AMOLED
        new Palette("amoled", 0xFF000000, 0xFF000000, 0xFF14161B, 0xFF262A33, 0xFF00E5A8, 0xFF008F6B,
                0xFFF2F4F8, 0xFF7C8494, 0xFFFFC857, 0xFFFF5D6C, 0xFF000000),
    };

    public static Palette byId(String id) {
        for (Palette p : ALL) if (p.id.equals(id)) return p;
        return ALL[0];
    }
}
