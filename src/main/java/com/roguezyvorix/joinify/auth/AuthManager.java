package com.roguezyvorix.joinify.auth;

import com.roguezyvorix.joinify.ui.JoinifyTexts;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.roguezyvorix.joinify.Joinify;
import com.roguezyvorix.joinify.net.JoinifySocketClient;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.lang.management.ManagementFactory;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Properties;

public final class AuthManager {
    public enum Status {
        CHECKING,
        AUTHENTICATED,
        OFFLINE_UNVERIFIED
    }

    public static final String PROVIDER_ELYBY = "elyby";
    public static final String PROVIDER_MOJANG = "mojang";

    private static final URI ELY_VALIDATE_URI = URI.create("https://authserver.ely.by/auth/validate");
    private static final URI MOJANG_PROFILE_URI = URI.create("https://api.minecraftservices.com/minecraft/profile");
    private static final HttpClient HTTP_CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    private static volatile Status status = Status.CHECKING;
    private static volatile String username = "Unknown";
    private static volatile String uuid = "";
    private static volatile String accessToken = "";
    private static volatile String provider = PROVIDER_MOJANG;

    private AuthManager() {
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
            provider = PROVIDER_MOJANG;
            return;
        }

        username = safe(minecraft.getUser().getName());
        //? if >=1.20.1 {
        uuid = minecraft.getUser().getProfileId() == null ? "" : minecraft.getUser().getProfileId().toString();
        //?} else {
        /*var gp = minecraft.getUser().getGameProfile();
        uuid = (gp == null || gp.getId() == null) ? "" : gp.getId().toString();*/
        //?}
        accessToken = safe(minecraft.getUser().getAccessToken());
        provider = detectAuthlibInjector() ? PROVIDER_ELYBY : PROVIDER_MOJANG;
    }

    /**
     * authlib-injector is used by Ely.by and third-party Yggdrasil launchers.
     * When it is active we authenticate through the Ely.by validate endpoint,
     * otherwise the session comes from a Microsoft/Mojang official account.
     */
    private static boolean detectAuthlibInjector() {
        try {
            List<String> inputArguments = ManagementFactory.getRuntimeMXBean().getInputArguments();
            for (String arg : inputArguments) {
                if (containsAuthlibKeyword(arg)) {
                    return true;
                }
            }
        } catch (Throwable ignored) {
            // Runtime MXBean not available; continue with other checks.
        }

        try {
            Properties properties = System.getProperties();
            for (String name : properties.stringPropertyNames()) {
                if (containsAuthlibKeyword(name) || containsAuthlibKeyword(System.getProperty(name))) {
                    return true;
                }
            }
        } catch (Throwable ignored) {
            // Properties inaccessible; continue with other checks.
        }

        try {
            Class.forName("moe.yushi.authlibinjector.AuthlibInjector");
            return true;
        } catch (Throwable ignored) {
            // authlib-injector class is not present on this classpath.
        }

        String env = System.getenv("AUTHLIB_INJECTOR_AUTHSERVER_URL");
        return env != null && !env.isBlank();
    }

    private static boolean containsAuthlibKeyword(String value) {
        if (value == null || value.isEmpty()) {
            return false;
        }
        String lower = value.toLowerCase(Locale.ROOT);
        return lower.contains("authlib-injector") || lower.contains("ely.by");
    }

    public static void verifyAsync() {
        refreshSession();
        final String token = accessToken;
        final String currentProvider = provider;
        final String currentUsername = username;

        if (token.isEmpty()) {
            status = Status.OFFLINE_UNVERIFIED;
            Joinify.LOGGER.warn("{} auth: access token kosong, status OFFLINE_UNVERIFIED", providerLabel(currentProvider));
            return;
        }

        status = Status.CHECKING;
        String threadName = PROVIDER_ELYBY.equals(currentProvider) ? "Joinify-ElyAuth" : "Joinify-MojangAuth";
        Thread thread = new Thread(() -> {
            try {
                if (PROVIDER_ELYBY.equals(currentProvider)) {
                    int code = validateElyToken(token);
                    if (code == 200 || code == 204) {
                        markAuthenticated(currentProvider, code);
                    } else {
                        status = Status.OFFLINE_UNVERIFIED;
                        Joinify.LOGGER.warn("Ely.by auth: token ditolak (HTTP {})", code);
                    }
                } else {
                    HttpRequest request = HttpRequest.newBuilder(MOJANG_PROFILE_URI)
                            .timeout(Duration.ofSeconds(10))
                            .header("Authorization", "Bearer " + token)
                            .header("Accept", "application/json")
                            .GET()
                            .build();
                    HttpResponse<String> response = HTTP_CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
                    int code = response.statusCode();
                    if (code == 200 && profileNameMatches(response.body(), currentUsername)) {
                        markAuthenticated(PROVIDER_MOJANG, code);
                    } else if (code == 401 || code == 404) {
                        int elyCode = validateElyToken(token);
                        if (elyCode == 200 || elyCode == 204) {
                            provider = PROVIDER_ELYBY;
                            Joinify.LOGGER.info("Mojang auth: verifikasi HTTP {}, fallback ke Ely.by berhasil (HTTP {})", code, elyCode);
                            markAuthenticated(PROVIDER_ELYBY, elyCode);
                        } else {
                            status = Status.OFFLINE_UNVERIFIED;
                            Joinify.LOGGER.warn("Mojang auth: token ditolak atau username tidak cocok (HTTP {}), fallback Ely.by juga gagal (HTTP {})", code, elyCode);
                        }
                    } else {
                        status = Status.OFFLINE_UNVERIFIED;
                        Joinify.LOGGER.warn("Mojang auth: token ditolak atau username tidak cocok (HTTP {})", code);
                    }
                }
            } catch (Exception e) {
                status = Status.OFFLINE_UNVERIFIED;
                Joinify.LOGGER.warn("{} auth: gagal memvalidasi token ({})", providerLabel(currentProvider), e.toString());
            }
        }, threadName);
        thread.setDaemon(true);
        thread.start();
    }

    private static int validateElyToken(String token) {
        try {
            String body = "{\"accessToken\":\"" + escapeJson(token) + "\"}";
            HttpRequest request = HttpRequest.newBuilder(ELY_VALIDATE_URI)
                    .timeout(Duration.ofSeconds(10))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();
            HttpResponse<String> response = HTTP_CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
            return response.statusCode();
        } catch (Exception e) {
            Joinify.LOGGER.warn("Ely.by auth: gagal menghubungi server validasi ({})", e.toString());
            return -1;
        }
    }

    private static void markAuthenticated(String authenticatedProvider, int httpCode) {
        status = Status.AUTHENTICATED;
        Joinify.LOGGER.info("{} auth: token tervalidasi (HTTP {})", providerLabel(authenticatedProvider), httpCode);
        JoinifySocketClient.onAuthenticated();
    }

    private static boolean profileNameMatches(String body, String expectedName) {
        if (expectedName == null || expectedName.isBlank()) {
            return false;
        }
        try {
            JsonObject obj = JsonParser.parseString(body).getAsJsonObject();
            if (!obj.has("name") || obj.get("name").isJsonNull()) {
                return false;
            }
            String name = obj.get("name").getAsString();
            return name != null && name.equalsIgnoreCase(expectedName.trim());
        } catch (Exception e) {
            return false;
        }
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

    public static String getProvider() {
        return provider;
    }

    public static String getProviderLabel() {
        return providerLabel(provider);
    }

    public static String getStatusLabel() {
        return switch (status) {
            case CHECKING -> JoinifyTexts.tr("joinify.auth.checking").getString();
            case AUTHENTICATED -> JoinifyTexts.tr(
                    PROVIDER_MOJANG.equals(provider) ? "joinify.auth.verified.mojang" : "joinify.auth.verified.elyby").getString();
            case OFFLINE_UNVERIFIED -> JoinifyTexts.tr("joinify.auth.unverified").getString();
        };
    }

    private static String providerLabel(String value) {
        return switch (value) {
            case PROVIDER_ELYBY -> "Ely.by";
            case PROVIDER_MOJANG -> "Mojang";
            default -> "Unknown";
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
