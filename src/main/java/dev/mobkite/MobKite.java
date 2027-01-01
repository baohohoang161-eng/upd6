package dev.mobkite;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

public class MobKite implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        KeyMapping.Category cat = KeyMapping.Category.register(
                Identifier.fromNamespaceAndPath("mobkite", "main"));
        KeyMapping menu = key("menu", GLFW.GLFW_KEY_K, cat);
        KeyMapping center = key("center", GLFW.GLFW_KEY_J, cat);
        KeyMapping toggle = key("toggle", GLFW.GLFW_KEY_H, cat);

        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay) Dodger.onMessage(message.getString());
        });

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (menu.consumeClick()) mc.setScreen(new KiteScreen());
            while (center.consumeClick()) setCenter(mc);
            while (toggle.consumeClick()) Kiter.toggle(mc);
            if (!Dodger.tick(mc)) Kiter.tick(mc);
            CircleView.tick(mc);
        });
    }

    private static KeyMapping key(String name, int code, KeyMapping.Category cat) {
        return KeyBindingHelper.registerKeyBinding(
                new KeyMapping("key.mobkite." + name, InputConstants.Type.KEYSYM, code, cat));
    }

    static void setCenter(Minecraft mc) {
        if (mc.player == null) return;
        Kiter.centerX = mc.player.getX();
        Kiter.centerZ = mc.player.getZ();
        Kiter.centerSet = true;
        Kiter.say(mc, String.format("Tâm: %.1f, %.1f", Kiter.centerX, Kiter.centerZ));
    }
}
