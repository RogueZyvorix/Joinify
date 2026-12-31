package com.roguezyvorix.joinify;

import com.roguezyvorix.joinify.auth.AuthManager;
import com.roguezyvorix.joinify.client.JoinifyKeybinds;
import com.roguezyvorix.joinify.net.WsTunnelManager;
import com.roguezyvorix.joinify.net.JoinifyAutoHost;
import com.roguezyvorix.joinify.net.JoinifySocketClient;
import com.roguezyvorix.joinify.ui.screen.JoinifyScreen;
import com.roguezyvorix.joinify.ui.toast.JoinifyToastManager;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import org.lwjgl.glfw.GLFW;

public class JoinifyClient implements ClientModInitializer {
    private static boolean inviteKeyWasDown = false;

    @Override
    public void onInitializeClient() {
        JoinifyKeybinds.register();
        JoinifySocketClient.init();
        WsTunnelManager.init();
        AuthManager.init();

        HudRenderCallback.EVENT.register((guiGraphics, tickDelta) -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.options != null && mc.options.hideGui) {
                return;
            }
            if (mc.screen != null) {
                return;
            }
            int w = mc.getWindow().getGuiScaledWidth();
            int h = mc.getWindow().getGuiScaledHeight();
            JoinifyToastManager.render(guiGraphics, w, h);
        });

        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            ScreenEvents.afterRender(screen).register((scr, guiGraphics, mouseX, mouseY, tickDelta) -> {
                JoinifyToastManager.render(guiGraphics, scr.width, scr.height);
            });

            //? if >=1.21.9 {
            ScreenMouseEvents.afterMouseClick(screen).register((scr, mouseEvent, consumed) -> {
                if (consumed) {
                    return false;
                }
                return JoinifyToastManager.handleClick(mouseEvent.x(), mouseEvent.y(), scr.width, scr.height);
            });
            ScreenKeyboardEvents.afterKeyPress(screen).register((scr, event) -> {
                if (event.key() == GLFW.GLFW_KEY_Y) {
                    JoinifyToastManager.acceptInviteShortcut();
                }
            });
            //?} else {
            /*ScreenMouseEvents.afterMouseClick(screen).register((scr, mouseX, mouseY, button) -> {
                JoinifyToastManager.handleClick(mouseX, mouseY, scr.width, scr.height);
            });
            ScreenKeyboardEvents.afterKeyPress(screen).register((scr, keyCode, scanCode, modifiers) -> {
                if (keyCode == GLFW.GLFW_KEY_Y) {
                    JoinifyToastManager.acceptInviteShortcut();
                }
            });*/
            //?}

            if (screen instanceof TitleScreen) {
                //? if >=1.21.9 {
                ScreenKeyboardEvents.afterKeyPress(screen).register((currentScreen, event) -> {
                    if (JoinifyKeybinds.OPEN.matches(event)) {
                        client.setScreen(new JoinifyScreen(currentScreen));
                    }
                });
                //?} else {
                /*ScreenKeyboardEvents.afterKeyPress(screen).register((currentScreen, keyCode, scanCode, modifiers) -> {
                    if (JoinifyKeybinds.OPEN.matches(keyCode, scanCode)) {
                        client.setScreen(new JoinifyScreen(currentScreen));
                    }
                });*/
                //?}
            }
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            JoinifyAutoHost.tickClient(client);
            if (client.screen != null) {
                inviteKeyWasDown = false;
                return;
            }
            //? if >=1.21.11 {
            boolean down = GLFW.glfwGetKey(client.getWindow().handle(), GLFW.GLFW_KEY_Y) == GLFW.GLFW_PRESS;
            //?} else {
            /*boolean down = GLFW.glfwGetKey(client.getWindow().getWindow(), GLFW.GLFW_KEY_Y) == GLFW.GLFW_PRESS;*/
            //?}
            if (down && !inviteKeyWasDown) {
                JoinifyToastManager.acceptInviteShortcut();
            }
            inviteKeyWasDown = down;
        });

        Joinify.LOGGER.info("Joinify client initialized ({})", Joinify.VERSION);
    }
}
