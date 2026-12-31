package com.roguezyvorix.joinify.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.roguezyvorix.joinify.Joinify;
import com.roguezyvorix.joinify.ui.screen.JoinifyScreen;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import org.lwjgl.glfw.GLFW;

//? if >=1.21.9 {
import net.minecraft.resources.Identifier;
//?}

public final class JoinifyKeybinds {
    //? if >=1.21.9 {
    private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(Joinify.MOD_ID, "main"));
    //?}

    public static final KeyMapping OPEN = KeyBindingHelper.registerKeyBinding(new KeyMapping(
            "key.joinify.open",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_Z,
            //? if >=1.21.9 {
            CATEGORY
            //?} else {
            /*"category.joinify"*/
            //?}
    ));

    private JoinifyKeybinds() {
    }

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (OPEN.consumeClick()) {
                if (client.player == null) {
                    return;
                }
                if (client.screen instanceof JoinifyScreen screen) {
                    screen.onClose();
                } else {
                    client.setScreen(new JoinifyScreen(client.screen));
                }
            }
        });
    }
}
