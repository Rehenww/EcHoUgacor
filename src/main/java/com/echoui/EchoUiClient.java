package com.echoui;

import com.echoui.config.EchoConfig;
import com.echoui.gui.EchoScreen;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.lwjgl.glfw.GLFW;

/**
 * EchoUI V1.3 - client-only. Tidak ada mixin, tidak ada registry, tidak ada entrypoint server.
 * Dibuka lewat tombol (default: O) atau tombol "EchoUI" di Options > Music & Sounds.
 */
public final class EchoUiClient implements ClientModInitializer {
    public static final String MOD_ID = "echoui";
    public static KeyMapping OPEN_KEY;

    @Override
    public void onInitializeClient() {
        EchoConfig.load();

        OPEN_KEY = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.echoui.open", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_O, "key.categories.echoui"));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (OPEN_KEY.consumeClick()) {
                if (client.screen == null) client.setScreen(new EchoScreen(null));
            }
        });

        // Tombol pintasan di layar Sound Options (dikenali dari judulnya, bukan nama kelas,
        // supaya aman dari perbedaan nama package antar versi).
        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (isSoundOptions(screen)) {
                Button b = Button.builder(Component.translatable("echoui.button.open"),
                        btn -> client.setScreen(new EchoScreen(screen)))
                        .bounds(w - 70, 6, 64, 20).build();
                Screens.getButtons(screen).add(b);
            }
        });
    }

    private static boolean isSoundOptions(Screen screen) {
        return screen.getTitle().getContents() instanceof TranslatableContents tc
                && "options.sounds.title".equals(tc.getKey());
    }
}
