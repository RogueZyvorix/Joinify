package com.roguezyvorix.zyconnect.config;

import com.roguezyvorix.zyconnect.Zyconnect;

public final class ZyconnectConfig {
    private static final String DEFAULT_SERVER_URL = "wss://artistic-strength-production-b8d1b07a.up.railway.app";

    private ZyconnectConfig() {
    }

    public static void load() {
        Zyconnect.LOGGER.info("Using Zyconnect server URL: {}", DEFAULT_SERVER_URL);
    }

    public static String getServerUrl() {
        return DEFAULT_SERVER_URL;
    }
}
