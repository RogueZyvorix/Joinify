package com.roguezyvorix.zyconnect.net;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.roguezyvorix.zyconnect.Zyconnect;
import com.roguezyvorix.zyconnect.auth.ElyAuthManager;
import com.roguezyvorix.zyconnect.config.ZyconnectConfig;
import com.roguezyvorix.zyconnect.ui.model.FriendEntry;
import com.roguezyvorix.zyconnect.ui.toast.ZyconnectToastManager;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.CopyOnWriteArrayList;

public final class ZyconnectSocketClient {
    public static final class ChatMessage {
        public final String from;
        public final String to;
        public final String text;
        public final long ts;

        public ChatMessage(String from, String to, String text, long ts) {
            this.from = from;
            this.to = to;
            this.text = text;
            this.ts = ts;
        }
    }

    public static final class InviteNotification {
        public final String fromUsername;
        public final String serverAddress;
        public final long ts;
        public final boolean tunnel;

        public InviteNotification(String fromUsername, String serverAddress, long ts, boolean tunnel) {
            this.fromUsername = fromUsername;
            this.serverAddress = serverAddress;
            this.ts = ts;
            this.tunnel = tunnel;
        }
    }

    private static final HttpClient HTTP_CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    private static volatile WebSocket webSocket;
    private static volatile boolean connecting = false;
    private static volatile boolean authenticated = false;
    private static volatile Component statusMessage = Component.translatable("zyconnect.status.disconnected");

    public static final long INVITE_EXPIRE_MS = 30000L;

    private static final Object SEND_LOCK = new Object();
    private static CompletableFuture<WebSocket> sendChain = CompletableFuture.completedFuture(null);
    private static final List<FriendEntry> friends = new CopyOnWriteArrayList<>();
    private static final List<String> pending = new CopyOnWriteArrayList<>();
    private static final Map<String, List<ChatMessage>> chats = Collections.synchronizedMap(new HashMap<>());
    private static volatile InviteNotification lastInvite = null;
    private static volatile long inviteReceivedAt = 0L;

    private ZyconnectSocketClient() {
    }

    public static void init() {
        ZyconnectConfig.load();
    }

    public static synchronized void onElyAuthenticated() {
        connectIfNeeded();
    }

    public static synchronized void connectIfNeeded() {
        if (ElyAuthManager.getStatus() != ElyAuthManager.Status.AUTHENTICATED) {
            statusMessage = Component.translatable("zyconnect.status.waiting_ely_auth");
            return;
        }
        WebSocket ws = webSocket;
        if (ws != null && !ws.isOutputClosed()) {
            if (!authenticated) {
                sendAuth();
            }
            return;
        }
        if (connecting) {
            return;
        }
        connecting = true;
        statusMessage = Component.translatable("zyconnect.status.connecting_server");
        try {
            HTTP_CLIENT.newWebSocketBuilder()
                    .connectTimeout(Duration.ofSeconds(5))
                    .buildAsync(URI.create(ZyconnectConfig.getServerUrl()), new Listener())
                    .whenComplete((socket, err) -> {
                        connecting = false;
                        if (err != null) {
                            statusMessage = Component.translatable("zyconnect.status.connect_failed", safeMessage(err.getMessage()));
                            Zyconnect.LOGGER.warn("Zyconnect WS connect failed: {}", err.toString());
                            webSocket = null;
                            authenticated = false;
                        } else {
                            webSocket = socket;
                            statusMessage = Component.translatable("zyconnect.status.connected_authenticating");
                            Zyconnect.LOGGER.info("Zyconnect WS connected");
                            sendAuth();
                        }
                    });
        } catch (Exception e) {
            connecting = false;
            statusMessage = Component.translatable("zyconnect.status.connect_failed", safeMessage(e.getMessage()));
            Zyconnect.LOGGER.warn("Zyconnect WS connect error: {}", e.toString());
        }
    }

    private static void sendAuth() {
        JsonObject obj = new JsonObject();
        obj.addProperty("type", "auth");
        obj.addProperty("username", ElyAuthManager.getUsername());
        obj.addProperty("uuid", ElyAuthManager.getUuid());
        obj.addProperty("accessToken", ElyAuthManager.getAccessToken());
        send(obj.toString());
    }

    public static void requestRefresh() {
        if (!ensureConnected()) return;
        send("{\"type\":\"refresh\"}");
        statusMessage = Component.translatable("zyconnect.status.refresh_requested");
    }

    public static void sendAddFriend(String targetUsername) {
        if (!ensureConnected()) return;
        JsonObject obj = new JsonObject();
        obj.addProperty("type", "add_friend");
        obj.addProperty("targetUsername", targetUsername);
        send(obj.toString());
    }

    public static void sendRespondFriend(String fromUsername, boolean accept) {
        if (!ensureConnected()) return;
        JsonObject obj = new JsonObject();
        obj.addProperty("type", "respond_friend");
        obj.addProperty("fromUsername", fromUsername);
        obj.addProperty("accept", accept);
        send(obj.toString());
    }

    public static void sendChat(String toUsername, String message) {
        if (!ensureConnected()) return;
        JsonObject obj = new JsonObject();
        obj.addProperty("type", "chat");
        obj.addProperty("toUsername", toUsername);
        obj.addProperty("message", message);
        send(obj.toString());
    }

    public static void sendInvite(String toUsername, String serverAddress) {
        if (!ensureConnected()) return;
        JsonObject obj = new JsonObject();
        obj.addProperty("type", "invite");
        obj.addProperty("toUsername", toUsername);
        obj.addProperty("serverAddress", serverAddress);
        send(obj.toString());
    }

    public static void sendWsHostInvite(String toUsername) {
        if (!ensureConnected()) return;
        JsonObject obj = new JsonObject();
        obj.addProperty("type", "ws_host_invite");
        obj.addProperty("toUsername", toUsername);
        send(obj.toString());
    }

    public static boolean sendWsTunnelOpen(String toHost, String connId) {
        if (!ensureConnected()) return false;
        JsonObject obj = new JsonObject();
        obj.addProperty("type", "ws_tunnel_open");
        obj.addProperty("toHost", toHost);
        obj.addProperty("connId", connId);
        send(obj.toString());
        return true;
    }

    public static void sendWsTunnelData(String toUsername, String connId, String base64Data) {
        if (!ensureConnected()) return;
        JsonObject obj = new JsonObject();
        obj.addProperty("type", "ws_tunnel_data");
        obj.addProperty("toUsername", toUsername);
        obj.addProperty("connId", connId);
        obj.addProperty("data", base64Data);
        send(obj.toString());
    }

    public static void sendWsTunnelClose(String toUsername, String connId) {
        if (!ensureConnected()) return;
        JsonObject obj = new JsonObject();
        obj.addProperty("type", "ws_tunnel_close");
        obj.addProperty("toUsername", toUsername);
        obj.addProperty("connId", connId);
        send(obj.toString());
    }

    private static boolean ensureConnected() {
        WebSocket ws = webSocket;
        if (ws == null || ws.isOutputClosed()) {
            statusMessage = Component.translatable("zyconnect.status.disconnected");
            connectIfNeeded();
            return false;
        }
        if (!authenticated) {
            statusMessage = Component.translatable("zyconnect.status.waiting_server_auth");
            return false;
        }
        return true;
    }

    private static void send(String text) {
        WebSocket ws = webSocket;
        if (ws == null || ws.isOutputClosed()) {
            return;
        }
        try {
            synchronized (SEND_LOCK) {
                sendChain = sendChain.handle((ignored, err) -> (WebSocket) null)
                        .thenCompose(ignored -> {
                            WebSocket current = webSocket;
                            if (current == null || current.isOutputClosed()) {
                                return CompletableFuture.completedFuture(null);
                            }
                            return current.sendText(text, true);
                        })
                        .exceptionally(err -> {
                            Zyconnect.LOGGER.warn("Zyconnect WS send failed: {}", err.toString());
                            return null;
                        });
            }
        } catch (Exception e) {
            Zyconnect.LOGGER.warn("Zyconnect WS send failed: {}", e.toString());
        }
    }

    public static List<FriendEntry> getFriends() {
        return new ArrayList<>(friends);
    }

    public static List<String> getPending() {
        return new ArrayList<>(pending);
    }

    public static List<ChatMessage> getChat(String friendName) {
        synchronized (chats) {
            List<ChatMessage> list = chats.get(normalizeKey(friendName));
            if (list == null) return new ArrayList<>();
            return new ArrayList<>(list);
        }
    }

    public static String getStatusMessage() {
        return statusMessage.getString();
    }

    public static InviteNotification getLastInvite() {
        InviteNotification invite = lastInvite;
        if (invite == null) {
            return null;
        }
        long receivedAt = inviteReceivedAt;
        if (receivedAt <= 0L || System.currentTimeMillis() - receivedAt >= INVITE_EXPIRE_MS) {
            lastInvite = null;
            inviteReceivedAt = 0L;
            return null;
        }
        return invite;
    }

    public static void clearLastInvite() {
        lastInvite = null;
        inviteReceivedAt = 0L;
    }

    public static boolean isAuthenticated() {
        return authenticated;
    }

    private static void onMessage(String text) {
        try {
            JsonObject obj = JsonParser.parseString(text).getAsJsonObject();
            String type = getString(obj, "type");
            if ("ws_tunnel_open".equals(type) || "ws_tunnel_data".equals(type) || "ws_tunnel_close".equals(type)) {
                handleTunnelMessage(type, obj);
                return;
            }
            runOnClient(() -> handleMessage(type, obj));
        } catch (Exception e) {
            Zyconnect.LOGGER.warn("Zyconnect WS bad message: {}", e.toString());
        }
    }

    private static void handleTunnelMessage(String type, JsonObject obj) {
        switch (type) {
            case "ws_tunnel_open" -> WsTunnelManager.handleTunnelOpen(
                    getString(obj, "fromUsername"), getString(obj, "connId"));
            case "ws_tunnel_data" -> WsTunnelManager.handleTunnelData(
                    getString(obj, "connId"), getString(obj, "data"));
            case "ws_tunnel_close" -> WsTunnelManager.handleTunnelClose(getString(obj, "connId"));
            default -> {
            }
        }
    }

    private static void handleMessage(String type, JsonObject obj) {
        switch (type) {
            case "auth_ok" -> {
                authenticated = true;
                statusMessage = Component.translatable("zyconnect.status.connected_as", getString(obj, "username"));
            }
            case "sync" -> {
                authenticated = true;
                applySync(obj);
                statusMessage = Component.translatable("zyconnect.status.sync_success");
            }
            case "chat" -> handleChatMessage(obj);
            case "invite" -> handleInviteMessage(obj, false);
            case "ws_host_invite" -> handleInviteMessage(obj, true);
            case "friend_request" -> {
                String from = getString(obj, "fromUsername");
                statusMessage = Component.translatable("zyconnect.status.friend_request_from", from);
                ZyconnectToastManager.showFriendRequest(from);
            }
            case "info" -> statusMessage = Component.literal(getString(obj, "message"));
            case "error" -> statusMessage = Component.translatable("zyconnect.status.error_prefix", getString(obj, "message"));
            case "pong" -> {
            }
            default -> {
            }
        }
    }

    private static void applySync(JsonObject obj) {
        friends.clear();
        JsonArray friendsArr = obj.has("friends") && obj.get("friends").isJsonArray() ? obj.getAsJsonArray("friends") : new JsonArray();
        for (JsonElement el : friendsArr) {
            if (!el.isJsonObject()) continue;
            JsonObject f = el.getAsJsonObject();
            String name = getString(f, "username");
            boolean online = f.has("online") && f.get("online").isJsonPrimitive() && f.get("online").getAsBoolean();
            if (!name.isEmpty()) {
                friends.add(new FriendEntry(name, online));
            }
        }

        pending.clear();
        JsonArray pendingArr = obj.has("pending") && obj.get("pending").isJsonArray() ? obj.getAsJsonArray("pending") : new JsonArray();
        for (JsonElement el : pendingArr) {
            if (!el.isJsonObject()) continue;
            JsonObject p = el.getAsJsonObject();
            String name = getString(p, "username");
            if (!name.isEmpty()) {
                pending.add(name);
            }
        }
    }

    private static void handleChatMessage(JsonObject obj) {
        String from = getString(obj, "fromUsername");
        String to = getString(obj, "toUsername");
        String message = getString(obj, "message");
        long ts = obj.has("ts") ? obj.get("ts").getAsLong() : System.currentTimeMillis();
        if (from.isEmpty() || to.isEmpty()) return;

        String me = ElyAuthManager.getUsername();
        String peer = from.equalsIgnoreCase(me) ? to : from;
        String key = normalizeKey(peer);
        synchronized (chats) {
            List<ChatMessage> list = chats.computeIfAbsent(key, k -> new ArrayList<>());
            list.add(new ChatMessage(from, to, message, ts));
            if (list.size() > 50) {
                chats.put(key, new ArrayList<>(list.subList(list.size() - 50, list.size())));
            }
        }
        statusMessage = Component.translatable("zyconnect.status.chat_from", from);
        if (!from.equalsIgnoreCase(me)) {
            ZyconnectToastManager.showChat(from, message);
        }
    }

    private static void handleInviteMessage(JsonObject obj, boolean tunnel) {
        String from = getString(obj, "fromUsername");
        if (from.isEmpty()) {
            return;
        }
        String serverAddress = tunnel ? "" : getString(obj, "serverAddress");
        long ts = obj.has("ts") ? obj.get("ts").getAsLong() : System.currentTimeMillis();
        lastInvite = new InviteNotification(from, serverAddress, ts, tunnel);
        inviteReceivedAt = System.currentTimeMillis();
        statusMessage = Component.translatable("zyconnect.ui.invite_from", from);
        ZyconnectToastManager.showInvite(from, tunnel, serverAddress);

        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            mc.player.displayClientMessage(Component.translatable("zyconnect.toast.invite.chat", from), false);
        }
    }

    private static String getString(JsonObject obj, String key) {
        if (obj == null || key == null || !obj.has(key) || obj.get(key).isJsonNull()) {
            return "";
        }
        try {
            return obj.get(key).getAsString();
        } catch (Exception e) {
            return "";
        }
    }

    private static String normalizeKey(String name) {
        return name == null ? "" : name.trim().toLowerCase();
    }

    private static String safeMessage(String msg) {
        if (msg == null || msg.isBlank()) return "unknown error";
        return msg;
    }

    private static void runOnClient(Runnable runnable) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null) {
            return;
        }
        mc.execute(runnable);
    }

    private static final class Listener implements WebSocket.Listener {
        private final StringBuilder buffer = new StringBuilder();

        @Override
        public void onOpen(WebSocket webSocket) {
            Zyconnect.LOGGER.info("Zyconnect WS opened");
            webSocket.request(1);
        }

        @Override
        public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
            buffer.append(data);
            if (last) {
                String message = buffer.toString();
                buffer.setLength(0);
                onMessage(message);
            }
            webSocket.request(1);
            return CompletableFuture.completedFuture(null);
        }

        @Override
        public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
            WsTunnelManager.closeAll();
            runOnClient(() -> {
                authenticated = false;
                if (ZyconnectSocketClient.webSocket == webSocket) {
                    ZyconnectSocketClient.webSocket = null;
                }
                statusMessage = Component.translatable("zyconnect.status.disconnected_ws");
            });
            Zyconnect.LOGGER.warn("Zyconnect WS closed: {} {}", statusCode, reason);
            return CompletableFuture.completedFuture(null);
        }

        @Override
        public void onError(WebSocket webSocket, Throwable error) {
            WsTunnelManager.closeAll();
            runOnClient(() -> {
                authenticated = false;
                if (ZyconnectSocketClient.webSocket == webSocket) {
                    ZyconnectSocketClient.webSocket = null;
                }
                statusMessage = Component.translatable("zyconnect.status.ws_error", safeMessage(error.getMessage()));
            });
            Zyconnect.LOGGER.warn("Zyconnect WS error: {}", error.toString());
        }
    }
}
