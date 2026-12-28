package com.roguezyvorix.zyconnect.config;

import com.roguezyvorix.zyconnect.Zyconnect;

public final class ZyconnectConfig {
    private static final String SERVER_URL = "ws://sg1.plugged.host:20077";

    private ZyconnectConfig() {
    }

    public static void load() {
        Zyconnect.LOGGER.info("Using Zyconnect server URL: {}", SERVER_URL);
    }

    public static String getServerUrl() {
        return SERVER_URL;
    }
}
