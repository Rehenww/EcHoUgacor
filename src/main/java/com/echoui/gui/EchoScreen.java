package com.echoui.gui;

import com.echoui.EchoUiClient;
import com.echoui.audio.EchoSounds;
import com.echoui.audio.Mixer;
import com.echoui.audio.SoundActivity;
import com.echoui.config.EchoConfig;
import com.echoui.config.Preset;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/**
 * Layar EchoUI V1.3 - Premium GUI Experience.
 *
 * Desain ringan untuk HP / RAM kecil:
 *  - 100% gambar dengan fill() (tanpa tekstur, tanpa blur background vanilla, tanpa shader).
 *  - UI "immediate mode" sendiri: tidak ada widget vanilla, tidak ada alokasi di loop render.
 *  - Semua animasi berbasis waktu (dt) pada float primitif; mati/ringan/penuh + Auto-Lite.
 *  - Konten digambar hanya jika terlihat (culling) dan di-scissor ke viewport.
 *  - Sentuhan: tap = klik, geser area kosong = scroll, geser slider = ubah nilai.
 */
public final class EchoScreen extends Screen {

    private static final int T_SOUND = 0, T_THEMES = 1, T_PRESETS = 2, T_SETTINGS = 3;
    private static final String[] TAB_KEYS = {
        "echoui.tab.sound", "echoui.tab.themes", "echoui.tab.presets", "echoui.tab.settings"
    };
    private static final String[] PCT = new String[101];

    static {
        for (int i = 0; i <= 100; i++) PCT[i] = i + "%";
    }

    // ------------------------------------------------------------------ item UI

    private static final class Item {
        static final int SLIDER = 0, TOGGLE = 1, SEGMENT = 2, CARD = 3, BUTTON = 4,
                HEADER = 5, TAB = 6, THEME = 7, NOTE = 8;

        final int kind;
        int x, y, w, h;
        boolean scrolls = true, small, primary;
        String label = "", sub = "";
        int labelW;
        String[] opts;
        int[] optW;
        int segX, segW;
        DoubleSupplier getV;
        DoubleConsumer setV;
        BooleanSupplier getB;
        IntSupplier getI;
        IntConsumer setI;
        Runnable act, rel;
        int meter = -1, arg;
        float hov, flash, shown;

        Item(int kind) { this.kind = kind; }

        boolean contains(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    // ------------------------------------------------------------------ state

    private final Screen parent;
    private final EchoConfig cfg = EchoConfig.get();
    private final SoundActivity act = SoundActivity.INSTANCE;

    private final Palette pal = new Palette();
    private final Palette palFrom = new Palette();
    private Palette palTo;
    private float themeT = 1f;

    private int px, py, pw, ph;
    private final int headerH = 26, tabH = 18, footerH = 20;
    private int vpX, vpY, vpW, vpH;

    private int tab, tabDir = 1;
    private float tabT = 1f, tabInd;
    private float openT, closeT;
    private boolean closing, inited, listening, volDirty;

    private long lastNs;
    private float slow;
    private boolean autoLite;
    private float alphaMul = 1f;

    private float scroll, scrollTarget, contentH;

    private final List<Item> chrome = new ArrayList<>();
    private final List<Item> items = new ArrayList<>();
    private Item hovered;

    // input
    private Item dragSlider, pressItem;
    private boolean panning, dragThumb, pressInView;
    private double pressX, pressY;
    private float pressScroll;
    private boolean sliderPending;
    private int lastTickBucket = -1;

    // undo preset
    private boolean hasUndo;
    private float[] undoVol;
    private String undoTheme, undoPreset;
    private int undoAnim;

    private String status = "";
    private String statusShown = "";
    private float statusT;
    private int statusMaxW = 100;

    public EchoScreen(Screen parent) {
        super(Component.translatable("echoui.title"));
        this.parent = parent;
    }

    // ------------------------------------------------------------------ lifecycle

    @Override
    protected void init() {
        pw = Math.min(width - 8, 372);
        ph = Math.min(height - 8, 252);
        px = (width - pw) / 2;
        py = (height - ph) / 2;
        vpX = px + 8;
        vpY = py + headerH + 2 + tabH + 4;
        vpW = pw - 16 - 6;               // 6px disisihkan untuk scrollbar
        vpH = Math.max(40, ph - (headerH + 2 + tabH + 4) - footerH - 4);

        if (!inited) {
            inited = true;
            pal.set(Palette.byId(cfg.theme));
            openT = anim() == 0 ? 1f : 0f;
            EchoSounds.open();
        }
        if (!listening && minecraft != null) {
            minecraft.getSoundManager().addListener(act);
            listening = true;
        }
        buildChrome();
        buildContent();
        tabInd = tabX(tab);
    }

    @Override
    public void removed() {
        if (listening && minecraft != null) {
            minecraft.getSoundManager().removeListener(act);
            listening = false;
        }
        act.clear();
        if (volDirty) {
            Mixer.save();
            volDirty = false;
        }
        cfg.save();
    }

    @Override
    public boolean isPauseScreen() {
        return false; // game lanjut jalan supaya perubahan suara bisa langsung didengar
    }

    @Override
    public void onClose() {
        if (closing) {
            finishClose();
            return;
        }
        EchoSounds.close();
        if (anim() == 0) {
            finishClose();
        } else {
            closing = true;
            closeT = 0f;
        }
    }

    private void finishClose() {
        if (minecraft != null && minecraft.screen == this) minecraft.setScreen(parent);
    }

    /** Level animasi efektif (dipengaruhi Auto-Lite). */
    private int anim() {
        return autoLite ? Math.min(cfg.animation, 1) : cfg.animation;
    }

    // ------------------------------------------------------------------ build

    private int tabX(int i) {
        return px + 8 + i * ((pw - 16) / 4);
    }

    private void buildChrome() {
        chrome.clear();
        int tw = (pw - 16) / 4;
        int ty = py + headerH + 2;
        for (int i = 0; i < 4; i++) {
            Item t = new Item(Item.TAB);
            t.scrolls = false;
            t.arg = i;
            t.label = I18n.get(TAB_KEYS[i]);
            t.labelW = font.width(t.label);
            place(t, tabX(i), ty, tw, tabH);
            chrome.add(t);
        }
        Item close = new Item(Item.BUTTON);
        close.scrolls = false;
        close.small = true;
        close.label = "x";
        close.labelW = font.width("x");
        close.act = this::onClose;
        place(close, px + pw - 22, py + 5, 16, 16);
        chrome.add(close);

        Item done = new Item(Item.BUTTON);
        done.scrolls = false;
        done.primary = true;
        done.label = I18n.get("echoui.done");
        done.labelW = font.width(done.label);
        done.act = this::onClose;
        int dw = Math.max(48, done.labelW + 16);
        place(done, px + pw - 8 - dw, py + ph - footerH + 1, dw, 16);
        chrome.add(done);

        int leftEdge = done.x - 6;
        if (hasUndo) {
            Item undo = new Item(Item.BUTTON);
            undo.scrolls = false;
            undo.label = I18n.get("echoui.undo");
            undo.labelW = font.width(undo.label);
            undo.act = this::undo;
            int uw = Math.max(44, undo.labelW + 14);
            place(undo, done.x - 4 - uw, done.y, uw, 16);
            chrome.add(undo);
            leftEdge = undo.x - 6;
        }
        statusMaxW = Math.max(30, leftEdge - (px + 10));
        statusShown = font.plainSubstrByWidth(status.isEmpty() ? I18n.get("echoui.hint") : status, statusMaxW);
    }

    private static void place(Item it, int x, int y, int w, int h) {
        it.x = x; it.y = y; it.w = w; it.h = h;
    }

    private void buildContent() {
        items.clear();
        int bottom;
        switch (tab) {
            case T_THEMES -> bottom = buildThemes();
            case T_PRESETS -> bottom = buildPresets();
            case T_SETTINGS -> bottom = buildSettings();
            default -> bottom = buildSound();
        }
        contentH = bottom - vpY;
        scrollTarget = Anim.clamp(scrollTarget, 0f, maxScroll());
        scroll = Anim.clamp(scroll, 0f, maxScroll());
    }

    private float maxScroll() {
        return Math.max(0f, contentH - vpH);
    }

    private int buildSound() {
        int cols = vpW >= 270 ? 2 : 1;
        int gap = 10;
        int colW = (vpW - gap * (cols - 1)) / cols;
        SoundSource[] cats = Mixer.CATS;
        int n = cats.length;
        int per = (n + cols - 1) / cols;
        int rowH = (int) Anim.clamp((vpH - 26f) / per, 22f, 28f);
        boolean animIn = anim() >= 2;
        for (int i = 0; i < n; i++) {
            final SoundSource s = cats[i];
            int col = i / per, row = i % per;
            Item it = new Item(Item.SLIDER);
            it.label = I18n.get("soundCategory." + s.getName());
            it.meter = s.ordinal();
            it.getV = () -> Mixer.get(s);
            it.setV = v -> {
                Mixer.set(s, (float) v);
                volDirty = true;
            };
            it.rel = () -> {
                Mixer.save();
                volDirty = false;
            };
            it.shown = animIn ? 0f : Mixer.get(s);
            place(it, vpX + col * (colW + gap), vpY + row * rowH, colW, rowH);
            items.add(it);
        }
        int y = vpY + per * rowH + 4;
        Item test = new Item(Item.BUTTON);
        test.primary = true;
        test.label = I18n.get("echoui.test");
        test.labelW = font.width(test.label);
        test.act = EchoSounds::test;
        place(test, vpX, y, vpW, 20);
        items.add(test);
        return y + 20;
    }

    private int buildThemes() {
        int y = vpY;
        y = header(I18n.get("echoui.hdr.themes"), y);
        int cols = vpW >= 270 ? 3 : 2;
        int gap = 6;
        int cw = (vpW - gap * (cols - 1)) / cols;
        int chh = 38;
        for (int i = 0; i < Palette.ALL.length; i++) {
            final Palette p = Palette.ALL[i];
            Item it = new Item(Item.THEME);
            it.arg = i;
            it.label = font.plainSubstrByWidth(I18n.get(p.nameKey), cw - 20);
            it.shown = p.id.equals(cfg.theme) ? 1f : 0f;
            it.act = () -> setTheme(p.id);
            place(it, vpX + (i % cols) * (cw + gap), y + (i / cols) * (chh + gap), cw, chh);
            items.add(it);
        }
        int rows = (Palette.ALL.length + cols - 1) / cols;
        return y + rows * (chh + gap);
    }

    private int buildPresets() {
        int y = vpY;
        y = header(I18n.get("echoui.hdr.presets"), y);
        List<Preset> list = Preset.builtIns();
        int cols = vpW >= 270 ? 2 : 1;
        int gap = 6;
        int cw = (vpW - gap * (cols - 1)) / cols;
        int ch = 30;
        for (int i = 0; i < list.size(); i++) {
            final Preset p = list.get(i);
            Item it = new Item(Item.CARD);
            it.label = I18n.get("echoui.preset." + p.id);
            it.sub = font.plainSubstrByWidth(I18n.get("echoui.preset." + p.id + ".desc"), cw - 14);
            it.getB = () -> p.id.equals(cfg.lastPreset);
            it.act = () -> applyPreset(p, it.label);
            place(it, vpX + (i % cols) * (cw + gap), y + (i / cols) * (ch + gap), cw, ch);
            items.add(it);
        }
        y += ((list.size() + cols - 1) / cols) * (ch + gap);
        y = header(I18n.get("echoui.hdr.custom"), y + 2);
        for (int s = 0; s < 3; s++) {
            final int slot = s;
            final Preset p = cfg.custom[s];
            final String id = "custom" + (s + 1);
            final String name = I18n.get("echoui.preset.slot", s + 1);
            Item it = new Item(Item.CARD);
            if (p != null) {
                it.label = name;
                it.sub = font.plainSubstrByWidth(describe(p), vpW - 70);
                it.act = () -> applyPreset(p, name);
            } else {
                it.label = I18n.get("echoui.preset.empty", s + 1);
                it.sub = font.plainSubstrByWidth(I18n.get("echoui.preset.slot.hint"), vpW - 70);
                it.act = () -> saveSlot(slot, name);
            }
            it.getB = () -> id.equals(cfg.lastPreset);
            place(it, vpX, y, vpW, ch);
            items.add(it);

            Item save = new Item(Item.BUTTON);
            save.small = true;
            save.label = I18n.get("echoui.preset.save");
            save.labelW = font.width(save.label);
            save.act = () -> saveSlot(slot, name);
            int bw = Math.max(40, save.labelW + 12);
            place(save, vpX + vpW - bw - 6, y + 6, bw, 18);
            items.add(save);
            y += ch + gap;
        }
        return y;
    }

    private String describe(Preset p) {
        Float m = p.vol.get("master");
        Float mu = p.vol.get("music");
        StringBuilder sb = new StringBuilder();
        if (m != null) sb.append(I18n.get("soundCategory.master")).append(' ').append(Math.round(m * 100)).append("%  ");
        if (mu != null) sb.append(I18n.get("soundCategory.music")).append(' ').append(Math.round(mu * 100)).append('%');
        return sb.toString().trim();
    }

    private int buildSettings() {
        int y = vpY;
        y = header(I18n.get("echoui.hdr.interface"), y);

        Item seg = new Item(Item.SEGMENT);
        seg.label = I18n.get("echoui.set.anim");
        seg.opts = new String[] {
            I18n.get("echoui.set.anim.off"), I18n.get("echoui.set.anim.lite"), I18n.get("echoui.set.anim.full")
        };
        seg.optW = new int[3];
        int maxOpt = 0;
        for (int i = 0; i < 3; i++) {
            seg.optW[i] = font.width(seg.opts[i]);
            maxOpt = Math.max(maxOpt, seg.optW[i]);
        }
        seg.segW = Math.min(vpW - 10, Math.max(3 * (maxOpt + 12), 90));
        seg.segX = vpX + vpW - seg.segW;
        seg.getI = () -> cfg.animation;
        seg.setI = v -> {
            cfg.animation = v;
            cfg.save();
        };
        seg.shown = cfg.animation;
        place(seg, vpX, y, vpW, 22);
        items.add(seg);
        y += 24;

        y = toggle(y, "echoui.set.auto_lite", () -> cfg.autoLite, () -> cfg.autoLite = !cfg.autoLite);
        y = toggle(y, "echoui.set.ui_sounds", () -> cfg.uiSounds, () -> cfg.uiSounds = !cfg.uiSounds);

        Item vol = new Item(Item.SLIDER);
        vol.label = I18n.get("echoui.set.ui_volume");
        vol.getV = () -> cfg.uiVolume;
        vol.setV = v -> cfg.uiVolume = (float) v;
        vol.rel = () -> {
            cfg.save();
            EchoSounds.test();
        };
        vol.shown = cfg.uiVolume;
        place(vol, vpX, y, vpW, 22);
        items.add(vol);
        y += 26;

        y = toggle(y, "echoui.set.meters", () -> cfg.meters, () -> cfg.meters = !cfg.meters);

        Item reset = new Item(Item.BUTTON);
        reset.label = I18n.get("echoui.set.reset");
        reset.labelW = font.width(reset.label);
        reset.act = () -> {
            cfg.resetVisuals();
            cfg.save();
            setTheme(cfg.theme);
            setStatus(I18n.get("echoui.status.reset"));
            buildContent();
        };
        place(reset, vpX, y + 2, vpW, 20);
        items.add(reset);
        y += 28;

        for (String line : wrap(I18n.get("echoui.note.perf"), vpW)) {
            Item n = new Item(Item.NOTE);
            n.label = line;
            place(n, vpX, y, vpW, 10);
            items.add(n);
            y += 10;
        }
        return y + 2;
    }

    private int toggle(int y, String key, BooleanSupplier get, Runnable flip) {
        Item t = new Item(Item.TOGGLE);
        t.label = I18n.get(key);
        t.getB = get;
        t.shown = get.getAsBoolean() ? 1f : 0f;
        t.act = () -> {
            flip.run();
            cfg.save();
        };
        place(t, vpX, y, vpW, 20);
        items.add(t);
        return y + 22;
    }

    private int header(String text, int y) {
        Item h = new Item(Item.HEADER);
        h.label = text;
        h.labelW = font.width(text);
        place(h, vpX, y, vpW, 12);
        items.add(h);
        return y + 14;
    }

    private List<String> wrap(String s, int maxW) {
        List<String> out = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : s.split(" ")) {
            String t = line.length() == 0 ? word : line + " " + word;
            if (line.length() > 0 && font.width(t) > maxW) {
                out.add(line.toString());
                line.setLength(0);
                line.append(word);
            } else {
                line.setLength(0);
                line.append(t);
            }
        }
        if (line.length() > 0) out.add(line.toString());
        return out;
    }

    // ------------------------------------------------------------------ actions

    private void setTheme(String id) {
        Palette to = Palette.byId(id);
        cfg.theme = to.id;
        if (anim() == 0) {
            pal.set(to);
            themeT = 1f;
        } else {
            palFrom.set(pal);
            palTo = to;
            themeT = 0f;
        }
        cfg.save();
    }

    private void setStatus(String s) {
        status = s;
        statusT = 3.5f;
        statusShown = font.plainSubstrByWidth(s, statusMaxW);
    }

    private void pushUndo() {
        undoVol = Mixer.snapshot();
        undoTheme = cfg.theme;
        undoAnim = cfg.animation;
        undoPreset = cfg.lastPreset;
        hasUndo = true;
        buildChrome();
    }

    private void applyPreset(Preset p, String name) {
        pushUndo();
        for (SoundSource s : Mixer.CATS) {
            Float v = p.vol.get(s.getName());
            if (v != null) Mixer.set(s, v);
        }
        if (p.theme != null) setTheme(p.theme);
        if (p.anim >= 0) cfg.animation = p.anim;
        cfg.lastPreset = p.id;
        Mixer.save();
        volDirty = false;
        cfg.save();
        setStatus(I18n.get("echoui.status.applied", name));
        EchoSounds.test();
        buildContent();
    }

    private void saveSlot(int slot, String name) {
        cfg.custom[slot] = Preset.capture("custom" + (slot + 1), cfg.theme, cfg.animation);
        cfg.lastPreset = "custom" + (slot + 1);
        cfg.save();
        setStatus(I18n.get("echoui.status.saved", slot + 1));
        buildContent();
    }

    private void undo() {
        if (!hasUndo) return;
        Mixer.restore(undoVol);
        Mixer.save();
        volDirty = false;
        setTheme(undoTheme);
        cfg.animation = undoAnim;
        cfg.lastPreset = undoPreset;
        cfg.save();
        hasUndo = false;
        buildChrome();
        buildContent();
        setStatus(I18n.get("echoui.status.undone"));
    }

    private void switchTab(int t) {
        if (t == tab || t < 0 || t > 3) return;
        tabDir = t > tab ? 1 : -1;
        tab = t;
        tabT = anim() == 0 ? 1f : 0f;
        scroll = 0f;
        scrollTarget = 0f;
        buildContent();
    }

    // ------------------------------------------------------------------ update

    private void update(float dt) {
        // Auto-Lite: kalau frame time terus tinggi (FPS < ~22), turunkan animasi sementara
        if (cfg.autoLite) {
            if (dt > 0.045f) slow += dt; else slow = Math.max(0f, slow - dt * 0.5f);
            if (slow > 1.0f) autoLite = true; else if (slow < 0.2f) autoLite = false;
        } else {
            autoLite = false;
            slow = 0f;
        }
        boolean fast = anim() == 0;

        if (closing) {
            closeT += dt / 0.16f;
        } else if (openT < 1f) {
            openT = fast ? 1f : Math.min(1f, openT + dt / 0.24f);
        }
        if (tabT < 1f) tabT = fast ? 1f : Math.min(1f, tabT + dt / 0.18f);
        if (themeT < 1f) {
            themeT = Math.min(1f, themeT + dt / 0.25f);
            pal.blend(palFrom, palTo, Anim.easeOutCubic(themeT));
        }
        float ms = maxScroll();
        scrollTarget = Anim.clamp(scrollTarget, 0f, ms);
        if (panning || dragThumb || fast) scroll = scrollTarget;
        else scroll = Anim.approach(scroll, scrollTarget, dt, 18f);
        tabInd = fast ? tabX(tab) : Anim.approach(tabInd, tabX(tab), dt, 20f);

        if (statusT > 0f) {
            statusT -= dt;
            if (statusT <= 0f) {
                status = "";
                statusShown = font.plainSubstrByWidth(I18n.get("echoui.hint"), statusMaxW);
            }
        }
        if (cfg.meters && tab == T_SOUND) act.decay(dt);
    }

    // ------------------------------------------------------------------ render

    @Override
    public void render(GuiGraphics g, int mx, int my, float partialTick) {
        long now = System.nanoTime();
        float dt = lastNs == 0 ? 0.016f : Math.min(0.1f, (now - lastNs) / 1_000_000_000f);
        lastNs = now;
        update(dt);

        int an = anim();
        boolean full = an >= 2;
        boolean fast = an == 0;
        float shownT = closing ? 1f - Anim.easeInCubic(closeT) : Anim.easeOutCubic(openT);

        hovered = closing ? null : hit(mx, my);

        alphaMul = 1f;
        g.fill(0, 0, width, height, Anim.mulAlpha(Anim.setAlpha(pal.overlay, 0.55f), shownT));

        boolean posed = full && shownT < 1f;
        if (posed) {
            float s = 0.94f + 0.06f * shownT;
            float cx = px + pw / 2f, cy = py + ph / 2f;
            g.pose().pushPose();
            g.pose().translate(cx, cy + (1f - shownT) * 10f, 0f);
            g.pose().scale(s, s, 1f);
            g.pose().translate(-cx, -cy, 0f);
        }

        alphaMul = shownT;
        drawChrome(g, dt, fast);
        drawContent(g, dt, fast, full, shownT);

        if (posed) g.pose().popPose();

        if (closing && closeT >= 1f) finishClose();
    }

    private int a(int argb) {
        return Anim.mulAlpha(argb, alphaMul);
    }

    private void rr(GuiGraphics g, int x1, int y1, int x2, int y2, int r, int c) {
        Draw.rrect(g, x1, y1, x2, y2, r, a(c));
    }

    private void txt(GuiGraphics g, String s, int x, int y, int c) {
        int col = a(c);
        if ((col >>> 24) < 16) return; // alpha sangat kecil dianggap opaque oleh Font
        g.drawString(font, s, x, y, col, false);
    }

    private void drawChrome(GuiGraphics g, float dt, boolean fast) {
        rr(g, px + 2, py + 3, px + pw + 2, py + ph + 3, 4, 0x55000000);
        rr(g, px, py, px + pw, py + ph, 4, pal.border);
        rr(g, px + 1, py + 1, px + pw - 1, py + ph - 1, 3, pal.panel);
        g.fillGradient(px + 3, py + 1, px + pw - 3, py + headerH,
                a(Anim.setAlpha(pal.accent, 0.20f)), a(Anim.setAlpha(pal.accent, 0f)));

        int col = a(pal.accent);
        if ((col >>> 24) >= 16) g.drawString(font, "EchoUI", px + 10, py + 9, col, true);
        int tw = font.width("EchoUI");
        int bx = px + 10 + tw + 6;
        String ver = "V1.3";
        int bw = font.width(ver) + 8;
        rr(g, bx, py + 7, bx + bw, py + 19, 2, pal.accentDim);
        txt(g, ver, bx + 4, py + 9, pal.text);
        g.fill(px + 8, py + headerH, px + pw - 8, py + headerH + 1, a(pal.border));

        // indikator tab yang meluncur
        int itw = (pw - 16) / 4;
        int ty = py + headerH + 2;
        rr(g, Math.round(tabInd), ty, Math.round(tabInd) + itw, ty + tabH, 3, Anim.setAlpha(pal.accent, 0.16f));
        g.fill(Math.round(tabInd) + 5, ty + tabH - 2, Math.round(tabInd) + itw - 5, ty + tabH, a(pal.accent));

        for (int i = 0; i < chrome.size(); i++) {
            Item it = chrome.get(i);
            boolean hv = it == hovered;
            it.hov = fast ? (hv ? 1f : 0f) : Anim.approach(it.hov, hv ? 1f : 0f, dt, 16f);
            if (it.flash > 0f) it.flash = Math.max(0f, it.flash - dt * 4f);
            if (it.kind == Item.TAB) {
                int c = Anim.lerpColor(pal.textDim, pal.text, it.arg == tab ? 1f : it.hov);
                txt(g, it.label, it.x + (it.w - it.labelW) / 2, it.y + 5, c);
            } else {
                drawItem(g, it, dt, fast);
            }
        }

        // footer
        float fade = statusT > 0f ? Anim.clamp01(statusT / 0.5f) : 1f;
        int sc = status.isEmpty() ? pal.textDim : Anim.mulAlpha(pal.accent, fade);
        txt(g, statusShown, px + 10, py + ph - footerH + 5, sc);
    }

    private void drawContent(GuiGraphics g, float dt, boolean fast, boolean full, float shownT) {
        float te = fast ? 1f : Anim.easeOutCubic(tabT);
        alphaMul = shownT * te;
        float slide = full && te < 1f ? (1f - te) * tabDir * 14f : 0f;

        g.enableScissor(vpX - 2, vpY, vpX + vpW + 2, vpY + vpH);
        g.pose().pushPose();
        g.pose().translate(slide, -scroll, 0f);
        for (int i = 0; i < items.size(); i++) {
            Item it = items.get(i);
            if (it.y + it.h < vpY + scroll - 2f || it.y > vpY + vpH + scroll + 2f) {
                continue; // di luar layar: tidak digambar
            }
            boolean hv = it == hovered;
            it.hov = fast ? (hv ? 1f : 0f) : Anim.approach(it.hov, hv ? 1f : 0f, dt, 16f);
            if (it.flash > 0f) it.flash = Math.max(0f, it.flash - dt * 4f);
            drawItem(g, it, dt, fast);
        }
        g.pose().popPose();
        g.disableScissor();

        // fade di tepi + scrollbar
        alphaMul = shownT;
        float ms = maxScroll();
        if (ms > 0f) {
            if (scroll > 1f) {
                g.fillGradient(vpX - 2, vpY, vpX + vpW + 2, vpY + 7, a(pal.panel), a(Anim.setAlpha(pal.panel, 0f)));
            }
            if (scroll < ms - 1f) {
                g.fillGradient(vpX - 2, vpY + vpH - 7, vpX + vpW + 2, vpY + vpH,
                        a(Anim.setAlpha(pal.panel, 0f)), a(pal.panel));
            }
            int sx = px + pw - 9;
            rr(g, sx, vpY, sx + 3, vpY + vpH, 1, pal.panelAlt);
            int th = Math.max(16, (int) (vpH * (float) vpH / contentH));
            int tyy = vpY + (int) ((vpH - th) * (scroll / ms));
            rr(g, sx, tyy, sx + 3, tyy + th, 1, dragThumb ? pal.accent : pal.accentDim);
        }
    }

    private void drawItem(GuiGraphics g, Item it, float dt, boolean fast) {
        int x = it.x, y = it.y, w = it.w, h = it.h;
        switch (it.kind) {
            case Item.SLIDER -> {
                float target = (float) it.getV.getAsDouble();
                boolean dragging = it == dragSlider;
                it.shown = fast ? target : Anim.approach(it.shown, target, dt, dragging ? 45f : 14f);
                if (it.hov > 0.01f) rr(g, x - 3, y - 2, x + w + 3, y + h - 1, 3, Anim.setAlpha(pal.panelAlt, 0.55f * it.hov));
                txt(g, it.label, x, y + 1, Anim.lerpColor(pal.textDim, pal.text, it.hov));
                String pc = PCT[Math.max(0, Math.min(100, Math.round(target * 100f)))];
                txt(g, pc, x + w - font.width(pc), y + 1, pal.text);
                int ty = y + 11;
                rr(g, x, ty, x + w, ty + 6, 2, pal.panelAlt);
                int fw = Math.round(w * Anim.clamp01(it.shown));
                if (fw > 0) {
                    rr(g, x, ty, x + Math.max(fw, 3), ty + 6, 2,
                            Anim.lerpColor(pal.accentDim, pal.accent, 0.55f + 0.45f * Math.max(it.hov, dragging ? 1f : 0f)));
                }
                int kx = Math.min(x + w - 2, x + fw);
                g.fill(kx, ty - 2, kx + 2, ty + 8, a(pal.text));
                if (cfg.meters && it.meter >= 0) {
                    float l = act.level[it.meter], p = act.peak[it.meter];
                    int my = ty + 9;
                    g.fill(x, my, x + w, my + 2, a(Anim.setAlpha(pal.panelAlt, 0.6f)));
                    int mw = Math.round(w * l);
                    if (mw > 0) g.fill(x, my, x + mw, my + 2, a(l < 0.6f ? pal.accent : (l < 0.85f ? pal.warn : pal.bad)));
                    if (p > 0.02f) {
                        int pk = Math.min(x + w - 2, x + Math.round(w * p));
                        g.fill(pk, my, pk + 2, my + 2, a(pal.text));
                    }
                }
            }
            case Item.TOGGLE -> {
                boolean on = it.getB.getAsBoolean();
                it.shown = fast ? (on ? 1f : 0f) : Anim.approach(it.shown, on ? 1f : 0f, dt, 18f);
                if (it.hov > 0.01f) rr(g, x - 3, y, x + w + 3, y + h, 3, Anim.setAlpha(pal.panelAlt, 0.55f * it.hov));
                txt(g, it.label, x + 2, y + (h - 8) / 2, Anim.lerpColor(pal.textDim, pal.text, 0.5f + 0.5f * it.hov));
                int sw = 24, sh = 12, sx = x + w - sw - 2, sy = y + (h - sh) / 2;
                rr(g, sx, sy, sx + sw, sy + sh, 3, Anim.lerpColor(pal.panelAlt, pal.accent, it.shown));
                int kx = sx + 2 + Math.round(it.shown * 12f);
                rr(g, kx, sy + 2, kx + 8, sy + sh - 2, 2, pal.text);
            }
            case Item.SEGMENT -> {
                int sel = it.getI.getAsInt();
                it.shown = fast ? sel : Anim.approach(it.shown, sel, dt, 16f);
                txt(g, it.label, x + 2, y + (h - 8) / 2, pal.text);
                int sy = y + (h - 16) / 2;
                rr(g, it.segX, sy, it.segX + it.segW, sy + 16, 3, pal.panelAlt);
                int n = it.opts.length, cw = it.segW / n;
                int p0 = it.segX + Math.round(it.shown * cw);
                rr(g, p0 + 1, sy + 1, p0 + cw - 1, sy + 15, 2, pal.accent);
                for (int i = 0; i < n; i++) {
                    int c = i == sel ? pal.bg : pal.textDim;
                    txt(g, it.opts[i], it.segX + i * cw + (cw - it.optW[i]) / 2, sy + 4, c);
                }
            }
            case Item.CARD -> {
                boolean sel = it.getB != null && it.getB.getAsBoolean();
                rr(g, x, y, x + w, y + h, 3, Anim.lerpColor(pal.panelAlt, pal.border, it.hov * 0.7f));
                if (sel) g.fill(x, y + 4, x + 2, y + h - 4, a(pal.accent));
                if (it.flash > 0.02f) rr(g, x, y, x + w, y + h, 3, Anim.setAlpha(pal.accent, it.flash * 0.35f));
                txt(g, it.label, x + 8, y + 6, sel ? pal.accent : pal.text);
                txt(g, it.sub, x + 8, y + 17, pal.textDim);
            }
            case Item.BUTTON -> {
                int base = it.primary ? pal.accentDim : pal.panelAlt;
                int hot = it.primary ? pal.accent : pal.accentDim;
                rr(g, x, y, x + w, y + h, it.small ? 2 : 3, Anim.lerpColor(base, hot, it.hov));
                if (it.flash > 0.02f) rr(g, x, y, x + w, y + h, 3, Anim.setAlpha(pal.text, it.flash * 0.3f));
                int tc = it.primary && it.hov > 0.5f ? pal.bg : pal.text;
                txt(g, it.label, x + (w - it.labelW) / 2, y + (h - 8) / 2, tc);
            }
            case Item.HEADER -> {
                txt(g, it.label, x, y + 2, pal.accent);
                g.fill(x + it.labelW + 6, y + 6, x + w, y + 7, a(pal.border));
            }
            case Item.NOTE -> txt(g, it.label, x, y, pal.textDim);
            case Item.THEME -> {
                Palette p = Palette.ALL[it.arg];
                boolean sel = p.id.equals(cfg.theme);
                it.shown = fast ? (sel ? 1f : 0f) : Anim.approach(it.shown, sel ? 1f : 0f, dt, 14f);
                rr(g, x, y, x + w, y + h, 3, Anim.lerpColor(p.border, p.accent, Math.max(it.shown, it.hov * 0.6f)));
                rr(g, x + 1, y + 1, x + w - 1, y + h - 1, 2, p.bg);
                rr(g, x + 5, y + 5, x + w - 5, y + 17, 2, p.panel);
                g.fill(x + 8, y + 8, x + 24, y + 10, a(p.accent));
                g.fill(x + 8, y + 12, x + 30, y + 13, a(p.textDim));
                int bxx = x + w - 20;
                g.fill(bxx, y + 12, bxx + 2, y + 15, a(p.accent));
                g.fill(bxx + 4, y + 10, bxx + 6, y + 15, a(p.warn));
                g.fill(bxx + 8, y + 8, bxx + 10, y + 15, a(p.bad));
                txt(g, it.label, x + 6, y + h - 13, p.text);
                if (it.shown > 0.01f) rr(g, x + w - 13, y + h - 12, x + w - 6, y + h - 5, 2, Anim.setAlpha(p.accent, it.shown));
                if (it.flash > 0.02f) rr(g, x, y, x + w, y + h, 3, Anim.setAlpha(p.accent, it.flash * 0.3f));
            }
            default -> { }
        }
    }

    // ------------------------------------------------------------------ input

    private Item hit(double mx, double my) {
        for (int i = chrome.size() - 1; i >= 0; i--) {
            Item it = chrome.get(i);
            if (it.contains(mx, my)) return it;
        }
        if (my >= vpY && my < vpY + vpH && mx >= vpX - 4 && mx < vpX + vpW + 4) {
            double cy = my + scroll;
            for (int i = items.size() - 1; i >= 0; i--) {
                Item it = items.get(i);
                if (it.kind == Item.HEADER || it.kind == Item.NOTE) continue;
                // baris label slider = zona geser-scroll untuk sentuhan
                if (it.kind == Item.SLIDER && cy < it.y + 9) continue;
                if (it.contains(mx, cy)) return it;
            }
        }
        return null;
    }

    private boolean insidePanel(double mx, double my) {
        return mx >= px && mx < px + pw && my >= py && my < py + ph;
    }

    private void sliderTo(Item it, double mx) {
        float v = Anim.clamp01((float) ((mx - it.x) / it.w));
        v = Math.round(v * 100f) / 100f;
        if (Math.abs((float) it.getV.getAsDouble() - v) < 0.0001f) return;
        it.setV.accept(v);
        int bucket = Math.round(v * 20f);
        if (bucket != lastTickBucket) {
            lastTickBucket = bucket;
            EchoSounds.tick(v);
        }
    }

    private void setThumb(double my) {
        float ms = maxScroll();
        if (ms <= 0f) return;
        int th = Math.max(16, (int) (vpH * (float) vpH / contentH));
        float f = Anim.clamp01((float) ((my - vpY - th / 2.0) / Math.max(1, vpH - th)));
        scrollTarget = f * ms;
        scroll = scrollTarget;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button != 0 || closing) return true;
        if (!insidePanel(mx, my)) {
            onClose();
            return true;
        }
        Item hit = hit(mx, my);
        pressItem = hit;
        panning = false;
        dragThumb = false;
        dragSlider = null;
        pressX = mx;
        pressY = my;
        pressScroll = scrollTarget;
        pressInView = my >= vpY && my < vpY + vpH;

        if (maxScroll() > 0f && mx >= px + pw - 14 && mx <= px + pw - 3 && pressInView) {
            dragThumb = true;
            setThumb(my);
            return true;
        }
        if (hit != null && hit.kind == Item.SLIDER) {
            // Nilai baru diterapkan saat geser horizontal / lepas jari (tap).
            // Jadi geser vertikal dari atas slider tetap bisa dipakai untuk scroll di HP.
            dragSlider = hit;
            sliderPending = true;
            lastTickBucket = Math.round((float) hit.getV.getAsDouble() * 20f);
        }
        return true;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (button != 0) return false;
        if (dragSlider != null) {
            if (sliderPending) {
                double adx = Math.abs(mx - pressX), ady = Math.abs(my - pressY);
                if (maxScroll() > 0f && ady > 6 && ady > adx * 1.5) {
                    dragSlider = null;      // gestur vertikal -> jadi scroll
                    sliderPending = false;
                    pressItem = null;
                    panning = true;
                } else if (adx > 2) {
                    sliderPending = false;
                    sliderTo(dragSlider, mx);
                    return true;
                } else {
                    return true;
                }
            } else {
                sliderTo(dragSlider, mx);
                return true;
            }
        }
        if (dragThumb) {
            setThumb(my);
            return true;
        }
        if (pressInView) {
            if (Math.abs(my - pressY) > 4) panning = true;
            if (panning) {
                scrollTarget = Anim.clamp(pressScroll - (float) (my - pressY), 0f, maxScroll());
            }
        }
        return true;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (button == 0) {
            if (dragSlider != null) {
                Item s = dragSlider;
                dragSlider = null;
                if (sliderPending) sliderTo(s, mx); // tap tanpa geser
                sliderPending = false;
                if (s.rel != null) s.rel.run();
            } else if (pressItem != null && !panning && !dragThumb && hit(mx, my) == pressItem) {
                activate(pressItem, mx);
            }
        }
        pressItem = null;
        panning = false;
        dragThumb = false;
        return true;
    }

    private void activate(Item it, double mx) {
        it.flash = 1f;
        switch (it.kind) {
            case Item.TAB -> {
                if (it.arg != tab) {
                    EchoSounds.click();
                    switchTab(it.arg);
                }
            }
            case Item.SEGMENT -> {
                if (mx < it.segX || mx >= it.segX + it.segW) return; // tap di label = abaikan
                int n = it.opts.length;
                int idx = (int) Anim.clamp((float) ((mx - it.segX) / (it.segW / (float) n)), 0f, n - 1f);
                if (idx != it.getI.getAsInt()) {
                    it.setI.accept(idx);
                    EchoSounds.click();
                }
            }
            case Item.TOGGLE, Item.BUTTON, Item.CARD, Item.THEME -> {
                EchoSounds.click();
                if (it.act != null) it.act.run();
            }
            default -> { }
        }
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
        scrollTarget = Anim.clamp(scrollTarget - (float) scrollY * 22f, 0f, maxScroll());
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int mods) {
        if (EchoUiClient.OPEN_KEY != null && EchoUiClient.OPEN_KEY.matches(key, scanCode)) {
            onClose();
            return true;
        }
        switch (key) {
            case GLFW.GLFW_KEY_LEFT -> { switchTab(tab - 1); return true; }
            case GLFW.GLFW_KEY_RIGHT -> { switchTab(tab + 1); return true; }
            case GLFW.GLFW_KEY_DOWN -> { scrollTarget = Anim.clamp(scrollTarget + 24f, 0f, maxScroll()); return true; }
            case GLFW.GLFW_KEY_UP -> { scrollTarget = Anim.clamp(scrollTarget - 24f, 0f, maxScroll()); return true; }
            default -> { }
        }
        return super.keyPressed(key, scanCode, mods);
    }
}
