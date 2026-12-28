package com.roguezyvorix.zyconnect;

import com.roguezyvorix.zyconnect.auth.ElyAuthManager;
import com.roguezyvorix.zyconnect.client.ZyconnectKeybinds;
import com.roguezyvorix.zyconnect.net.LanTunnelManager;
import com.roguezyvorix.zyconnect.net.ZyconnectSocketClient;
import com.roguezyvorix.zyconnect.ui.screen.ZyconnectScreen;
import com.roguezyvorix.zyconnect.ui.toast.ZyconnectToastManager;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import org.lwjgl.glfw.GLFW;

public class ZyconnectClient implements ClientModInitializer {
    private static boolean inviteKeyWasDown = false;

    @Override
    public void onInitializeClient() {
        ZyconnectKeybinds.register();
        ZyconnectSocketClient.init();
        LanTunnelManager.init();
        ElyAuthManager.init();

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
            ZyconnectToastManager.render(guiGraphics, w, h);
        });

        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            ScreenEvents.afterRender(screen).register((scr, guiGraphics, mouseX, mouseY, tickDelta) -> {
                ZyconnectToastManager.render(guiGraphics, scr.width, scr.height);
            });

            //? if >=1.21.9 {
            ScreenMouseEvents.afterMouseClick(screen).register((scr, mouseEvent, consumed) -> {
                if (consumed) {
                    return false;
                }
                return ZyconnectToastManager.handleClick(mouseEvent.x(), mouseEvent.y(), scr.width, scr.height);
            });
            ScreenKeyboardEvents.afterKeyPress(screen).register((scr, event) -> {
                if (event.key() == GLFW.GLFW_KEY_Y) {
                    ZyconnectToastManager.acceptInviteShortcut();
                }
            });
            //?} else {
            /*ScreenMouseEvents.afterMouseClick(screen).register((scr, mouseX, mouseY, button) -> {
                ZyconnectToastManager.handleClick(mouseX, mouseY, scr.width, scr.height);
            });
            ScreenKeyboardEvents.afterKeyPress(screen).register((scr, keyCode, scanCode, modifiers) -> {
                if (keyCode == GLFW.GLFW_KEY_Y) {
                    ZyconnectToastManager.acceptInviteShortcut();
                }
            });*/
            //?}

            if (screen instanceof TitleScreen) {
                //? if >=1.21.9 {
                ScreenKeyboardEvents.afterKeyPress(screen).register((currentScreen, event) -> {
                    if (ZyconnectKeybinds.OPEN.matches(event)) {
                        client.setScreen(new ZyconnectScreen(currentScreen));
                    }
                });
                //?} else {
                /*ScreenKeyboardEvents.afterKeyPress(screen).register((currentScreen, keyCode, scanCode, modifiers) -> {
                    if (ZyconnectKeybinds.OPEN.matches(keyCode, scanCode)) {
                        client.setScreen(new ZyconnectScreen(currentScreen));
                    }
                });*/
                //?}
            }
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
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
                ZyconnectToastManager.acceptInviteShortcut();
            }
            inviteKeyWasDown = down;
        });

        Zyconnect.LOGGER.info("Zyconnect client initialized ({})", Zyconnect.VERSION);
    }
}
