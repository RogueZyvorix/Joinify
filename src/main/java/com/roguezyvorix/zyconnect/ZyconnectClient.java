package com.roguezyvorix.zyconnect;

import com.roguezyvorix.zyconnect.client.ZyconnectKeybinds;
import net.fabricmc.api.ClientModInitializer;

public class ZyconnectClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ZyconnectKeybinds.register();
        Zyconnect.LOGGER.info("Zyconnect client initialized ({})", Zyconnect.VERSION);
    }
}
