package com.roguezyvorix.joinify;

//? if fabric {
import com.roguezyvorix.joinify.client.JoinifyKeybinds;
import com.roguezyvorix.joinify.ui.screen.JoinifyScreen;
import com.roguezyvorix.joinify.ui.toast.JoinifyToastManager;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import org.lwjgl.glfw.GLFW;

public class JoinifyClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        JoinifyBootstrap.init();
        KeyBindingHelper.registerKeyBinding(JoinifyKeybinds.OPEN);

        //? if >=1.20.1 {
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
        //?} else {
        //HudRenderCallback.EVENT.register((matrixStack, tickDelta) -> {
        //    Minecraft mc = Minecraft.getInstance();
        //    if (mc.options != null && mc.options.hideGui) {
        //        return;
        //    }
        //    if (mc.screen != null) {
        //        return;
        //    }
        //    int w = mc.getWindow().getGuiScaledWidth();
        //    int h = mc.getWindow().getGuiScaledHeight();
        //    JoinifyToastManager.render(matrixStack, w, h);
        //});
        //?}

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
            //ScreenMouseEvents.afterMouseClick(screen).register((scr, mouseX, mouseY, button) -> {
            //    JoinifyToastManager.handleClick(mouseX, mouseY, scr.width, scr.height);
            //});
            //ScreenKeyboardEvents.afterKeyPress(screen).register((scr, keyCode, scanCode, modifiers) -> {
            //    if (keyCode == GLFW.GLFW_KEY_Y) {
            //        JoinifyToastManager.acceptInviteShortcut();
            //    }
            //});
            //?}

            if (screen instanceof TitleScreen) {
                //? if >=1.21.9 {
                ScreenKeyboardEvents.afterKeyPress(screen).register((currentScreen, event) -> {
                    if (JoinifyKeybinds.OPEN.matches(event)) {
                        client.setScreen(new JoinifyScreen(currentScreen));
                    }
                });
                //?} else {
                //ScreenKeyboardEvents.afterKeyPress(screen).register((currentScreen, keyCode, scanCode, modifiers) -> {
                //    if (JoinifyKeybinds.OPEN.matches(keyCode, scanCode)) {
                //        client.setScreen(new JoinifyScreen(currentScreen));
                //    }
                //});
                //?}
            }
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            JoinifyKeybinds.tick(client);
            JoinifyBootstrap.clientTick(client);
        });

        Joinify.LOGGER.info("Joinify client initialized ({} / fabric)", Joinify.VERSION);
    }
}
//?}
