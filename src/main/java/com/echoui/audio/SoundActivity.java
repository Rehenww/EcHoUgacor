package com.echoui.audio;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.sounds.SoundSource;

/**
 * Pengukur aktivitas suara untuk visualisasi.
 *
 * Tidak memproses sampel audio sama sekali (itu mahal di HP). Cukup mendengarkan event
 * "sound dimulai" dari SoundManager (sama seperti Subtitles) lalu menghitung perkiraan
 * kekerasan dari volume x slider kategori x jarak. Biaya: beberapa operasi float per suara.
 * Listener hanya terpasang selama layar EchoUI terbuka.
 */
public final class SoundActivity implements SoundEventListener {
    // Urutan penting: N dan MASTER harus ada SEBELUM INSTANCE dibuat (static init berurutan).
    private static final int N = SoundSource.values().length;
    private static final int MASTER = SoundSource.MASTER.ordinal();

    public static final SoundActivity INSTANCE = new SoundActivity();

    public final float[] level = new float[N];
    public final float[] peak = new float[N];
    private final float[] hold = new float[N];

    private SoundActivity() {}

    @Override
    public void onPlaySound(SoundInstance sound, WeighedSoundEvents accessor, float range) {
        float vol = sound.getVolume();
        if (vol <= 0f) return;
        SoundSource src = sound.getSource();
        float atten = 1f;
        Minecraft mc = Minecraft.getInstance();
        if (!sound.isRelative() && range > 0f && mc.player != null) {
            double dx = sound.getX() - mc.player.getX();
            double dy = sound.getY() - mc.player.getY();
            double dz = sound.getZ() - mc.player.getZ();
            double d2 = dx * dx + dy * dy + dz * dz;
            if (d2 >= (double) range * range) return; // di luar jangkauan dengar
            atten = 1f - (float) (Math.sqrt(d2) / range);
        }
        float v = vol * atten * Mixer.get(src);
        if (src != SoundSource.MASTER) v *= Mixer.get(SoundSource.MASTER);
        float l = (float) Math.sqrt(Math.max(0f, v)); // kurva persepsi: suara pelan tetap terlihat
        if (l > 1f) l = 1f;
        bump(src.ordinal(), l);
        if (src != SoundSource.MASTER) bump(MASTER, l);
    }

    private void bump(int i, float l) {
        if (l > level[i]) level[i] = l;
    }

    /** Dipanggil sekali per frame dari layar. */
    public void decay(float dt) {
        for (int i = 0; i < N; i++) {
            float l = level[i] - dt * 1.4f;
            level[i] = l > 0f ? l : 0f;
            if (level[i] >= peak[i]) {
                peak[i] = level[i];
                hold[i] = 0.5f;
            } else {
                hold[i] -= dt;
                if (hold[i] < 0f) peak[i] = Math.max(level[i], peak[i] - dt * 0.9f);
            }
        }
    }

    public void clear() {
        for (int i = 0; i < N; i++) { level[i] = 0f; peak[i] = 0f; hold[i] = 0f; }
    }
}
