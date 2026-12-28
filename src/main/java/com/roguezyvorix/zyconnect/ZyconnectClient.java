package com.roguezyvorix.zyconnect;

import com.roguezyvorix.zyconnect.auth.ElyAuthManager;
import com.roguezyvorix.zyconnect.client.ZyconnectKeybinds;
import com.roguezyvorix.zyconnect.net.ZyconnectSocketClient;
import com.roguezyvorix.zyconnect.ui.screen.ZyconnectScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.minecraft.client.gui.screens.TitleScreen;

public class ZyconnectClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ZyconnectKeybinds.register();
        ZyconnectSocketClient.init();
        ElyAuthManager.init();

        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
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

        Zyconnect.LOGGER.info("Zyconnect client initialized ({})", Zyconnect.VERSION);
    }
}
