package com.example.mymod;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

public class MyModClient implements ClientModInitializer {
    private boolean wasDown = false;

    @Override
    public void onInitializeClient() {
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            client.execute(() -> {
                if (client.player != null) {
                    client.player.sendMessage(Text.literal("Mod calisiyor!"), false);
                }
            });
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            boolean down = GLFW.glfwGetKey(client.getWindow().getHandle(),
                    GLFW.GLFW_KEY_RIGHT_SHIFT) == GLFW.GLFW_PRESS;
            if (down && !wasDown && client.player != null && client.currentScreen == null) {
                client.setScreen(new MyMenuScreen());
            }
            wasDown = down;
        });

        // Test: WorldRenderEvents.END_MAIN olayı derleniyor mu?
        // Bu aşamada çizim yapılmıyor.
        WorldRenderEvents.END_MAIN.register(context -> {
        });
    }

    // Menüden seçilen RGB değerini ARGB int'e çevirir (ileride çizimde kullanılacak)
    public static int outlineColor() {
        return 0xFF000000
                | (MyMenuScreen.outlineR << 16)
                | (MyMenuScreen.outlineG << 8)
                | MyMenuScreen.outlineB;
    }
}
