package com.roguezyvorix.zyconnect.config;

import com.roguezyvorix.zyconnect.Zyconnect;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public final class ZyconnectConfig {
    private static final String DEFAULT_SERVER_URL = "ws://localhost:25590";
    private static String serverUrl = DEFAULT_SERVER_URL;

    private ZyconnectConfig() {
    }

    public static void load() {
        try {
            Path configDir = FabricLoader.getInstance().getConfigDir();
            Path configFile = configDir.resolve("zyconnect.json");
            if (!Files.exists(configFile)) {
                saveDefault(configFile);
            }
            String json = Files.readString(configFile, StandardCharsets.UTF_8);
            String parsed = readStringField(json, "serverUrl");
            if (parsed != null && !parsed.isBlank()) {
                serverUrl = parsed.trim();
            } else {
                serverUrl = DEFAULT_SERVER_URL;
            }
            Zyconnect.LOGGER.info("Zyconnect config loaded, serverUrl={}", serverUrl);
        } catch (Exception e) {
            serverUrl = DEFAULT_SERVER_URL;
            Zyconnect.LOGGER.warn("Failed to load zyconnect config, using default: {}", e.toString());
        }
    }

    private static void saveDefault(Path configFile) throws IOException {
        Path parent = configFile.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        String json = "{\n  \"serverUrl\": \"" + escapeJson(DEFAULT_SERVER_URL) + "\"\n}\n";
        Files.writeString(configFile, json, StandardCharsets.UTF_8);
    }

    public static String getServerUrl() {
        return serverUrl;
    }

    private static String readStringField(String json, String field) {
        String needle = "\"" + field + "\"";
        int i = json.indexOf(needle);
        if (i < 0) return null;
        int colon = json.indexOf(':', i + needle.length());
        if (colon < 0) return null;
        int firstQuote = json.indexOf('"', colon + 1);
        if (firstQuote < 0) return null;
        StringBuilder out = new StringBuilder();
        boolean escaped = false;
        for (int j = firstQuote + 1; j < json.length(); j++) {
            char c = json.charAt(j);
            if (escaped) {
                out.append(c);
                escaped = false;
            } else if (c == '\\') {
                escaped = true;
            } else if (c == '"') {
                return out.toString();
            } else {
                out.append(c);
            }
        }
        return null;
    }

    private static String escapeJson(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
