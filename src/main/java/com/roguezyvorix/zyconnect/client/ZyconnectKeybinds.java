package com.roguezyvorix.zyconnect.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.roguezyvorix.zyconnect.Zyconnect;
import com.roguezyvorix.zyconnect.ui.screen.ZyconnectScreen;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import org.lwjgl.glfw.GLFW;

//? if >=1.21.9 {
import net.minecraft.resources.Identifier;
//?}

public final class ZyconnectKeybinds {
    //? if >=1.21.9 {
    private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(Zyconnect.MOD_ID, "main"));
    //?}

    public static final KeyMapping OPEN = KeyBindingHelper.registerKeyBinding(new KeyMapping(
            "key.zyconnect.open",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_Z,
            //? if >=1.21.9 {
            CATEGORY
            //?} else {
            /*"category.zyconnect"*/
            //?}
    ));

    private ZyconnectKeybinds() {
    }

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (OPEN.consumeClick()) {
                if (client.player == null) {
                    return;
                }
                if (client.screen instanceof ZyconnectScreen screen) {
                    screen.onClose();
                } else {
                    client.setScreen(new ZyconnectScreen(client.screen));
                }
            }
        });
    }
}
