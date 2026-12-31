package com.roguezyvorix.joinify.config;

import com.roguezyvorix.joinify.Joinify;

public final class JoinifyConfig {
    private static final String DEFAULT_SERVER_URL = "wss://joinify-backend.up.railway.app";

    private JoinifyConfig() {
    }

    public static void load() {
        Joinify.LOGGER.info("Using Joinify server URL: {}", DEFAULT_SERVER_URL);
    }

    public static String getServerUrl() {
        return DEFAULT_SERVER_URL;
    }
}
