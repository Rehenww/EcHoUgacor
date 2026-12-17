package com.echoui.audio;

import com.echoui.gui.Anim;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundSource;

/** Akses tipis ke volume per kategori milik Minecraft (tidak menyimpan state sendiri). */
public final class Mixer {
    private Mixer() {}

    public static final SoundSource[] CATS = SoundSource.values();

    public static float get(SoundSource s) {
        return Minecraft.getInstance().options.getSoundSourceVolume(s);
    }

    public static void set(SoundSource s, float v) {
        Minecraft.getInstance().options.getSoundSourceOptionInstance(s).set((double) Anim.clamp01(v));
    }

    public static float[] snapshot() {
        float[] a = new float[CATS.length];
        for (int i = 0; i < a.length; i++) a[i] = get(CATS[i]);
        return a;
    }

    public static void restore(float[] a) {
        for (int i = 0; i < a.length && i < CATS.length; i++) set(CATS[i], a[i]);
    }

    public static void save() {
        Minecraft.getInstance().options.save();
    }
}
