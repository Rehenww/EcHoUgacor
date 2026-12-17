package com.echoui.config;

import com.echoui.gui.Anim;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Pengaturan EchoUI -> config/echoui.json. Disimpan hanya saat ada perubahan, bukan per frame. */
public final class EchoConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static EchoConfig instance;

    public int version = 3;
    public String theme = "echo_night";
    /** 0 = mati, 1 = ringan, 2 = penuh */
    public int animation = 2;
    public boolean autoLite = true;
    public boolean uiSounds = true;
    public float uiVolume = 0.6f;
    public boolean meters = true;
    public String lastPreset = "";
    public Preset[] custom = new Preset[3];

    public static EchoConfig get() {
        if (instance == null) load();
        return instance;
    }

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve("echoui.json");
    }

    public static void load() {
        EchoConfig c = null;
        Path p = path();
        if (Files.isRegularFile(p)) {
            try (Reader r = Files.newBufferedReader(p, StandardCharsets.UTF_8)) {
                c = GSON.fromJson(r, EchoConfig.class);
            } catch (Exception ignored) {
                // file rusak -> pakai default
            }
        }
        instance = c != null ? c : new EchoConfig();
        instance.sanitize();
    }

    private void sanitize() {
        animation = Math.max(0, Math.min(2, animation));
        uiVolume = Anim.clamp01(uiVolume);
        if (theme == null) theme = "echo_night";
        if (lastPreset == null) lastPreset = "";
        if (custom == null || custom.length != 3) {
            Preset[] n = new Preset[3];
            if (custom != null) System.arraycopy(custom, 0, n, 0, Math.min(3, custom.length));
            custom = n;
        }
    }

    public void save() {
        Path p = path();
        try {
            Files.createDirectories(p.getParent());
            Path tmp = p.resolveSibling("echoui.json.tmp");
            Files.writeString(tmp, GSON.toJson(this), StandardCharsets.UTF_8);
            try {
                Files.move(tmp, p, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException moveFail) {
                Files.writeString(p, GSON.toJson(this), StandardCharsets.UTF_8);
            }
        } catch (IOException ignored) {
            // gagal simpan tidak boleh membuat game crash
        }
    }

    public void resetVisuals() {
        theme = "echo_night";
        animation = 2;
        autoLite = true;
        uiSounds = true;
        uiVolume = 0.6f;
        meters = true;
    }
}
