package de.cleanclient;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.platform.InputConstants;
import org.lwjgl.glfw.GLFW;

public final class CleanClient implements ClientModInitializer {
    public static final String MOD_ID = "cleanclient";
    private static KeyMapping openMenu;

    @Override
    public void onInitializeClient() {
        openMenu = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.cleanclient.open_menu", InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_RIGHT_SHIFT, KeyMapping.Category.MISC));
        // Ansage und Kill-Effekte sind beim ersten Start an; die Konfiguration überschreibt das
        ModuleRegistry.MODULES.stream()
                .filter(m -> m.name.equals("Menu Voice") || m.name.startsWith("Kill "))
                .forEach(m -> m.enabled = true);
        ConfigStore.load();
        Cosmetics.register();
        ClientTickEvents.END_CLIENT_TICK.register(Cosmetics::tick);
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openMenu.consumeClick()) {
                if (client.screen == null) client.setScreen(new ClientMenuScreen());
            }
            ModuleRegistry.tick(client);
        });
    }
}
