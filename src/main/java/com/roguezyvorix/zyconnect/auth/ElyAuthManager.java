package com.roguezyvorix.zyconnect.auth;

import com.roguezyvorix.zyconnect.Zyconnect;
import com.roguezyvorix.zyconnect.net.ZyconnectSocketClient;
import net.minecraft.client.Minecraft;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

public final class ElyAuthManager {
    public enum Status {
        CHECKING,
        AUTHENTICATED,
        OFFLINE_UNVERIFIED
    }

    private static final URI VALIDATE_URI = URI.create("https://authserver.ely.by/auth/validate");
    private static final HttpClient HTTP_CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    private static volatile Status status = Status.CHECKING;
    private static volatile String username = "Unknown";
    private static volatile String uuid = "";
    private static volatile String accessToken = "";

    private ElyAuthManager() {
    }

    public static void init() {
        refreshSession();
        verifyAsync();
    }

    public static synchronized void refreshSession() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null || minecraft.getUser() == null) {
            username = "Unknown";
            uuid = "";
            accessToken = "";
            return;
        }

        username = safe(minecraft.getUser().getName());
        uuid = minecraft.getUser().getProfileId() == null ? "" : minecraft.getUser().getProfileId().toString();
        accessToken = safe(minecraft.getUser().getAccessToken());
    }

    public static void verifyAsync() {
        refreshSession();
        final String token = accessToken;
        if (token.isEmpty()) {
            status = Status.OFFLINE_UNVERIFIED;
            Zyconnect.LOGGER.warn("Ely.by auth: access token kosong, status OFFLINE_UNVERIFIED");
            return;
        }

        status = Status.CHECKING;
        Thread thread = new Thread(() -> {
            try {
                String body = "{\"accessToken\":\"" + escapeJson(token) + "\"}";
                HttpRequest request = HttpRequest.newBuilder(VALIDATE_URI)
                        .timeout(Duration.ofSeconds(10))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(body))
                        .build();
                HttpResponse<String> response = HTTP_CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
                int code = response.statusCode();
                if (code == 200 || code == 204) {
                    status = Status.AUTHENTICATED;
                    Zyconnect.LOGGER.info("Ely.by auth: token tervalidasi (HTTP {})", code);
                    ZyconnectSocketClient.onElyAuthenticated();
                } else {
                    status = Status.OFFLINE_UNVERIFIED;
                    Zyconnect.LOGGER.warn("Ely.by auth: token ditolak (HTTP {})", code);
                }
            } catch (Exception e) {
                status = Status.OFFLINE_UNVERIFIED;
                Zyconnect.LOGGER.warn("Ely.by auth: gagal memvalidasi token ({})", e.toString());
            }
        }, "Zyconnect-ElyAuth");
        thread.setDaemon(true);
        thread.start();
    }

    public static Status getStatus() {
        return status;
    }

    public static String getUsername() {
        return username;
    }

    public static String getUuid() {
        return uuid;
    }

    public static String getAccessToken() {
        return accessToken;
    }

    public static String getStatusLabel() {
        return switch (status) {
            case CHECKING -> net.minecraft.network.chat.Component.translatable("zyconnect.auth.checking").getString();
            case AUTHENTICATED -> net.minecraft.network.chat.Component.translatable("zyconnect.auth.verified").getString();
            case OFFLINE_UNVERIFIED -> net.minecraft.network.chat.Component.translatable("zyconnect.auth.unverified").getString();
        };
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }

    private static String escapeJson(String value) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '\\' -> out.append("\\\\");
                case '"' -> out.append("\\\"");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                default -> out.append(c);
            }
        }
        return out.toString();
    }
}
