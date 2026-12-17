package com.echoui.audio;

import com.echoui.config.EchoConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;

/**
 * Suara UI EchoUI. Client-only: SoundEvent TIDAK didaftarkan ke registry
 * (tidak perlu untuk suara UI), jadi tidak ada masalah sinkronisasi registry di server.
 * Suara didefinisikan lewat assets/echoui/sounds.json.
 */
public final class EchoSounds {
    private EchoSounds() {}

    public static final SoundEvent OPEN = event("ui_open");
    public static final SoundEvent CLOSE = event("ui_close");
    public static final SoundEvent CLICK = event("ui_click");

    private static long lastMs;

    private static SoundEvent event(String name) {
        return SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath("echoui", name));
    }

    private static void play(SoundEvent e, float pitch, float vol) {
        EchoConfig c = EchoConfig.get();
        if (!c.uiSounds || c.uiVolume <= 0f) return;
        long now = System.currentTimeMillis();
        if (now - lastMs < 40) return; // anti-spam saat slider digeser
        lastMs = now;
        Minecraft.getInstance().getSoundManager()
                .play(SimpleSoundInstance.forUI(e, pitch, Math.min(1f, vol * c.uiVolume)));
    }

    public static void open() { play(OPEN, 1f, 1f); }
    public static void close() { play(CLOSE, 1f, 1f); }
    public static void click() { play(CLICK, 1f, 0.8f); }

    /** Nada naik-turun mengikuti nilai slider (0..1). */
    public static void tick(float value) { play(CLICK, 0.75f + 0.6f * value, 0.5f); }

    public static void test() { play(OPEN, 1.1f, 1f); }
}
