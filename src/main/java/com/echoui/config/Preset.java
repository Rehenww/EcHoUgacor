package com.echoui.config;

import com.echoui.audio.Mixer;
import net.minecraft.sounds.SoundSource;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Preset = paket pengaturan: volume per kategori suara (opsional), tema, dan level animasi.
 * Kategori yang tidak disebut tidak diubah.
 */
public final class Preset {
    public String id = "";
    public Map<String, Float> vol = new LinkedHashMap<>();
    public String theme;   // null = tema tidak diubah
    public int anim = -1;  // -1 = animasi tidak diubah

    public Preset() {}

    private Preset(String id, String theme, int anim) {
        this.id = id;
        this.theme = theme;
        this.anim = anim;
    }

    private Preset v(String category, float value) {
        vol.put(category, value);
        return this;
    }

    /** Ambil kondisi sekarang sebagai preset kustom. */
    public static Preset capture(String id, String theme, int anim) {
        Preset p = new Preset(id, theme, anim);
        for (SoundSource s : Mixer.CATS) p.vol.put(s.getName(), Mixer.get(s));
        return p;
    }

    public static List<Preset> builtIns() {
        List<Preset> l = new ArrayList<>(5);
        l.add(new Preset("balanced", null, -1)
                .v("master", 1f).v("music", 0.5f).v("record", 1f).v("weather", 1f).v("block", 1f)
                .v("hostile", 1f).v("neutral", 1f).v("player", 1f).v("ambient", 1f).v("voice", 1f));
        l.add(new Preset("night", "midnight", -1)
                .v("master", 0.55f).v("music", 0.3f).v("record", 0.6f).v("weather", 0.5f).v("block", 0.7f)
                .v("hostile", 0.6f).v("neutral", 0.6f).v("player", 0.8f).v("ambient", 0.5f).v("voice", 1f));
        l.add(new Preset("focus", null, -1)
                .v("master", 1f).v("music", 0f).v("record", 0.5f).v("weather", 0.3f).v("block", 1f)
                .v("hostile", 1f).v("neutral", 0.7f).v("player", 1f).v("ambient", 0.25f).v("voice", 1f));
        l.add(new Preset("cinematic", "amethyst", 2)
                .v("master", 1f).v("music", 0.75f).v("record", 1f).v("weather", 1f).v("block", 0.8f)
                .v("hostile", 0.9f).v("neutral", 0.8f).v("player", 0.8f).v("ambient", 1f).v("voice", 1f));
        // Hemat HP: AMOLED + animasi ringan + lebih sedikit suara latar
        l.add(new Preset("lite", "amoled", 1)
                .v("master", 0.9f).v("music", 0.25f).v("record", 0.5f).v("weather", 0.4f).v("block", 0.8f)
                .v("hostile", 0.8f).v("neutral", 0.6f).v("player", 0.8f).v("ambient", 0.4f).v("voice", 1f));
        return l;
    }
}
