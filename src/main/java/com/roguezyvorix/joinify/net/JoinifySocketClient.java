package com.roguezyvorix.joinify.net;

import com.roguezyvorix.joinify.ui.JoinifyTexts;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.roguezyvorix.joinify.Joinify;
import com.roguezyvorix.joinify.auth.AuthManager;
import com.roguezyvorix.joinify.config.JoinifyConfig;
import com.roguezyvorix.joinify.skin.JoinifySkinManager;
import com.roguezyvorix.joinify.ui.model.FriendEntry;
import com.roguezyvorix.joinify.ui.toast.JoinifyToastManager;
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

public final class JoinifySocketClient {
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
    private static volatile Component statusMessage = JoinifyTexts.tr("joinify.status.disconnected");

    public static final long INVITE_EXPIRE_MS = 30000L;

    private static final Object SEND_LOCK = new Object();
    private static CompletableFuture<WebSocket> sendChain = CompletableFuture.completedFuture(null);
    private static final List<FriendEntry> friends = new CopyOnWriteArrayList<>();
    private static final List<String> pending = new CopyOnWriteArrayList<>();
    private static final Map<String, List<ChatMessage>> chats = Collections.synchronizedMap(new HashMap<>());
    private static volatile InviteNotification lastInvite = null;
    private static volatile long inviteReceivedAt = 0L;

    private JoinifySocketClient() {
    }

    public static void init() {
        JoinifyConfig.load();
    }

    public static synchronized void onAuthenticated() {
        connectIfNeeded();
    }

    public static synchronized void connectIfNeeded() {
        if (AuthManager.getStatus() != AuthManager.Status.AUTHENTICATED) {
            statusMessage = JoinifyTexts.tr("joinify.status.waiting_auth");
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
        statusMessage = JoinifyTexts.tr("joinify.status.connecting_server");
        try {
            HTTP_CLIENT.newWebSocketBuilder()
                    .connectTimeout(Duration.ofSeconds(5))
                    .buildAsync(URI.create(JoinifyConfig.getServerUrl()), new Listener())
                    .whenComplete((socket, err) -> {
                        connecting = false;
                        if (err != null) {
                            statusMessage = JoinifyTexts.tr("joinify.status.connect_failed", safeMessage(err.getMessage()));
                            Joinify.LOGGER.warn("Joinify WS connect failed: {}", err.toString());
                            webSocket = null;
                            authenticated = false;
                        } else {
                            webSocket = socket;
                            statusMessage = JoinifyTexts.tr("joinify.status.connected_authenticating");
                            Joinify.LOGGER.info("Joinify WS connected");
                            sendAuth();
                        }
                    });
        } catch (Exception e) {
            connecting = false;
            statusMessage = JoinifyTexts.tr("joinify.status.connect_failed", safeMessage(e.getMessage()));
            Joinify.LOGGER.warn("Joinify WS connect error: {}", e.toString());
        }
    }

    private static void sendAuth() {
        JsonObject obj = new JsonObject();
        obj.addProperty("type", "auth");
        obj.addProperty("provider", AuthManager.getProvider());
        obj.addProperty("username", AuthManager.getUsername());
        obj.addProperty("uuid", AuthManager.getUuid());
        obj.addProperty("accessToken", AuthManager.getAccessToken());
        send(obj.toString());
    }

    public static boolean sendUpdateSkin(String skinBase64, String skinModel) {
        return sendUpdateSkin("", "", skinBase64, skinModel);
    }

    public static boolean sendUpdateSkin(String id, String name, String skinBase64, String skinModel) {
        if (!ensureConnected()) {
            return false;
        }
        JsonObject obj = new JsonObject();
        obj.addProperty("type", "update_skin");
        if (id != null && !id.isBlank()) obj.addProperty("id", id.trim());
        if (name != null && !name.isBlank()) obj.addProperty("name", name.trim());
        if (skinBase64 != null && !skinBase64.isEmpty()) obj.addProperty("skinBase64", skinBase64);
        obj.addProperty("skinModel", "slim".equalsIgnoreCase(skinModel) ? "slim" : "default");
        send(obj.toString());
        return true;
    }

    public static boolean sendWardrobeAdd(String id, String name, String skinBase64, String skinModel) {
        if (!ensureConnected()) return false;
        JsonObject obj = new JsonObject();
        obj.addProperty("type", "wardrobe_add");
        if (id != null && !id.isBlank()) obj.addProperty("id", id.trim());
        obj.addProperty("name", name == null ? "Skin" : name.trim());
        obj.addProperty("skinBase64", skinBase64);
        obj.addProperty("skinModel", "slim".equalsIgnoreCase(skinModel) ? "slim" : "default");
        send(obj.toString());
        return true;
    }

    public static boolean sendWardrobeRename(String id, String name) {
        if (!ensureConnected()) return false;
        if (id == null || id.isBlank()) return false;
        JsonObject obj = new JsonObject();
        obj.addProperty("type", "wardrobe_rename");
        obj.addProperty("id", id.trim());
        obj.addProperty("name", name == null ? "" : name.trim());
        send(obj.toString());
        return true;
    }

    public static boolean sendWardrobeDelete(String id) {
        if (!ensureConnected()) return false;
        if (id == null || id.isBlank()) return false;
        JsonObject obj = new JsonObject();
        obj.addProperty("type", "wardrobe_delete");
        obj.addProperty("id", id.trim());
        send(obj.toString());
        return true;
    }

    public static void sendGetSkin(String username) {
        if (username == null || username.isBlank()) {
            return;
        }
        if (!ensureConnected()) {
            return;
        }
        JsonObject obj = new JsonObject();
        obj.addProperty("type", "get_skin");
        obj.addProperty("username", username.trim());
        send(obj.toString());
    }

    public static void requestRefresh() {
        if (!ensureConnected()) return;
        JsonObject obj = new JsonObject();
        obj.addProperty("type", "refresh");
        obj.addProperty("username", AuthManager.getUsername());
        obj.addProperty("uuid", AuthManager.getUuid());
        obj.addProperty("provider", AuthManager.getProvider());
        obj.addProperty("accessToken", AuthManager.getAccessToken());
        send(obj.toString());
        statusMessage = JoinifyTexts.tr("joinify.status.refresh_requested");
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

    public static void sendGetChatHistory(String withUsername) {
        if (withUsername == null || withUsername.isBlank()) {
            return;
        }
        if (!ensureConnected()) return;
        JsonObject obj = new JsonObject();
        obj.addProperty("type", "get_chat_history");
        obj.addProperty("withUsername", withUsername.trim());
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
            statusMessage = JoinifyTexts.tr("joinify.status.disconnected");
            connectIfNeeded();
            return false;
        }
        if (!authenticated) {
            statusMessage = JoinifyTexts.tr("joinify.status.waiting_server_auth");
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
                            Joinify.LOGGER.warn("Joinify WS send failed: {}", err.toString());
                            return null;
                        });
            }
        } catch (Exception e) {
            Joinify.LOGGER.warn("Joinify WS send failed: {}", e.toString());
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

    public static boolean isConnected() {
        WebSocket ws = webSocket;
        return ws != null && !ws.isOutputClosed() && authenticated;
    }

    public static boolean isConnecting() {
        if (connecting) {
            return true;
        }
        WebSocket ws = webSocket;
        return ws != null && !ws.isOutputClosed() && !authenticated;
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
            Joinify.LOGGER.warn("Joinify WS bad message: {}", e.toString());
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
                statusMessage = JoinifyTexts.tr("joinify.status.connected_as", getString(obj, "username"));
            }
            case "sync" -> {
                authenticated = true;
                applySync(obj);
                statusMessage = JoinifyTexts.tr("joinify.status.sync_success");
            }
            case "chat" -> handleChatMessage(obj);
            case "chat_history" -> handleChatHistory(obj);
            case "wardrobe_sync" -> handleWardrobeSync(obj);
            case "skin_data" -> handleSkinMessage(obj);
            case "peer_skin_updated" -> handleSkinMessage(obj);
            case "invite" -> handleInviteMessage(obj, false);
            case "ws_host_invite" -> handleInviteMessage(obj, true);
            case "friend_request" -> {
                String from = getString(obj, "fromUsername");
                statusMessage = JoinifyTexts.tr("joinify.status.friend_request_from", from);
                JoinifyToastManager.showFriendRequest(from);
            }
            case "info" -> statusMessage = JoinifyTexts.literal(getString(obj, "message"));
            case "error" -> statusMessage = JoinifyTexts.tr("joinify.status.error_prefix", getString(obj, "message"));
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

        String selfName = getString(obj, "username");
        if (!selfName.isEmpty()) {
            if (obj.has("skinBase64")) {
                handleSkinMessage(obj);
            } else {
                sendGetSkin(selfName);
            }
        }
        for (FriendEntry entry : friends) {
            if (!entry.getName().equalsIgnoreCase(selfName)) {
                sendGetSkin(entry.getName());
                sendGetChatHistory(entry.getName());
            }
        }
    }

    private static void handleWardrobeSync(JsonObject obj) {
        try {
            JsonArray arr = obj.has("skins") && obj.get("skins").isJsonArray() ? obj.getAsJsonArray("skins") : new JsonArray();
            java.util.List<com.roguezyvorix.joinify.skin.JoinifySkinLibrary.SkinEntry> skins = new java.util.ArrayList<>();
            for (JsonElement el : arr) {
                if (!el.isJsonObject()) continue;
                JsonObject s = el.getAsJsonObject();
                String id = getString(s, "id");
                String name = getString(s, "name");
                String model = getString(s, "skinModel");
                String base64 = getString(s, "skinBase64");
                if (id.isEmpty() || base64.isEmpty()) continue;
                com.roguezyvorix.joinify.skin.JoinifySkinLibrary.SkinEntry e = new com.roguezyvorix.joinify.skin.JoinifySkinLibrary.SkinEntry();
                e.id = id;
                e.name = name == null || name.isEmpty() ? "Skin" : name;
                e.model = "slim".equalsIgnoreCase(model) ? "slim" : "default";
                e.fileName = base64; // carrier for replaceFromServer
                skins.add(e);
            }
            String activeId = getString(obj, "activeSkinId");
            // Preserve local wardrobe/selection when server has no wardrobe data,
            // and preserve local active selection when server omits activeSkinId.
            if (!skins.isEmpty()) {
                String effectiveActive = (activeId == null || activeId.isBlank())
                        ? com.roguezyvorix.joinify.skin.JoinifySkinLibrary.getActiveSkinId()
                        : activeId;
                com.roguezyvorix.joinify.skin.JoinifySkinLibrary.replaceFromServer(skins, effectiveActive);
            } else if (activeId != null && !activeId.isBlank()) {
                com.roguezyvorix.joinify.skin.JoinifySkinLibrary.setActiveSkinIdAndSave(activeId);
            }

            // Apply active skin locally for current user (local selection is authoritative on startup).
            String me = AuthManager.getUsername();
            com.roguezyvorix.joinify.skin.JoinifySkinLibrary.SkinEntry active = com.roguezyvorix.joinify.skin.JoinifySkinLibrary.getActiveSkin();
            if (me != null && !me.isBlank() && active != null) {
                java.io.File file = com.roguezyvorix.joinify.skin.JoinifySkinLibrary.resolveFile(active);
                if (file != null && file.isFile()) {
                    JoinifySkinManager.ValidationResult vr = JoinifySkinManager.validateAndEncodeFile(file);
                    if (vr.valid) {
                        JoinifySkinManager.applySkin(me, vr.base64, active.safeModel());
                    }
                }
            }
        } catch (Exception e) {
            Joinify.LOGGER.warn("Joinify: gagal memproses wardrobe_sync ({})", e.toString());
        }
    }

    private static void handleSkinMessage(JsonObject obj) {
        String username = getString(obj, "username");
        if (username.isEmpty()) {
            return;
        }
        String skinBase64 = getString(obj, "skinBase64");
        String skinModel = getString(obj, "skinModel");
        boolean applied = JoinifySkinManager.applySkin(username, skinBase64, skinModel);
        if (!applied && !skinBase64.isEmpty()) {
            Joinify.LOGGER.warn("Joinify: skin dari {} ditolak (format/dimensi/ukuran tidak valid)", username);
            return;
        }

        // Persist activeSkinId when our own skin is synced from server/startup.
        String me = AuthManager.getUsername();
        if (applied && me != null && me.equalsIgnoreCase(username) && !skinBase64.isEmpty()) {
            try {
                com.roguezyvorix.joinify.skin.JoinifySkinLibrary.SkinEntry match =
                        com.roguezyvorix.joinify.skin.JoinifySkinLibrary.findBySkinData(skinBase64, skinModel);
                if (match != null && match.id != null) {
                    com.roguezyvorix.joinify.skin.JoinifySkinLibrary.setActiveSkinIdAndSave(match.id);
                }
            } catch (Exception ignored) {
            }
        }
    }

    private static void handleChatHistory(JsonObject obj) {
        String withUsername = getString(obj, "withUsername");
        if (withUsername.isEmpty()) {
            return;
        }
        JsonArray arr = obj.has("messages") && obj.get("messages").isJsonArray() ? obj.getAsJsonArray("messages") : new JsonArray();
        List<ChatMessage> loaded = new ArrayList<>();
        for (JsonElement el : arr) {
            if (!el.isJsonObject()) continue;
            JsonObject m = el.getAsJsonObject();
            String from = getString(m, "from");
            String to = getString(m, "to");
            String text = getString(m, "text");
            long ts = m.has("ts") ? m.get("ts").getAsLong() : 0L;
            if (from.isEmpty() || to.isEmpty()) continue;
            loaded.add(new ChatMessage(from, to, text, ts));
        }

        String key = normalizeKey(withUsername);
        synchronized (chats) {
            List<ChatMessage> existing = chats.get(key);
            if (existing == null || existing.isEmpty()) {
                chats.put(key, loaded);
                return;
            }
            // Merge without duplication (preserve any live messages not in history yet).
            List<ChatMessage> merged = new ArrayList<>(loaded);
            for (ChatMessage msg : existing) {
                boolean dup = false;
                for (ChatMessage h : loaded) {
                    if (sameChatMessage(msg, h)) {
                        dup = true;
                        break;
                    }
                }
                if (!dup) {
                    merged.add(msg);
                }
            }
            merged.sort((a, b) -> Long.compare(a.ts, b.ts));
            if (merged.size() > 200) {
                merged = new ArrayList<>(merged.subList(merged.size() - 200, merged.size()));
            }
            chats.put(key, merged);
        }
    }

    private static boolean sameChatMessage(ChatMessage a, ChatMessage b) {
        if (a == null || b == null) return false;
        if (a.ts != b.ts) return false;
        if (!normalizeKey(a.from).equals(normalizeKey(b.from))) return false;
        if (!normalizeKey(a.to).equals(normalizeKey(b.to))) return false;
        return String.valueOf(a.text).equals(String.valueOf(b.text));
    }

    private static void handleChatMessage(JsonObject obj) {
        String from = getString(obj, "fromUsername");
        String to = getString(obj, "toUsername");
        String message = getString(obj, "message");
        long ts = obj.has("ts") ? obj.get("ts").getAsLong() : System.currentTimeMillis();
        if (from.isEmpty() || to.isEmpty()) return;

        String me = AuthManager.getUsername();
        String peer = from.equalsIgnoreCase(me) ? to : from;
        String key = normalizeKey(peer);
        synchronized (chats) {
            List<ChatMessage> list = chats.computeIfAbsent(key, k -> new ArrayList<>());
            ChatMessage incoming = new ChatMessage(from, to, message, ts);
            boolean dup = false;
            for (int i = Math.max(0, list.size() - 20); i < list.size(); i++) {
                if (sameChatMessage(list.get(i), incoming)) {
                    dup = true;
                    break;
                }
            }
            if (!dup) {
                list.add(incoming);
            }
            if (list.size() > 200) {
                chats.put(key, new ArrayList<>(list.subList(list.size() - 200, list.size())));
            }
        }
        statusMessage = JoinifyTexts.tr("joinify.status.chat_from", from);
        if (!from.equalsIgnoreCase(me)) {
            JoinifyToastManager.showChat(from, message);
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
        statusMessage = JoinifyTexts.tr("joinify.ui.invite_from", from);
        JoinifyToastManager.showInvite(from, tunnel, serverAddress);

        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            mc.player.displayClientMessage(JoinifyTexts.tr("joinify.toast.invite.chat", from), false);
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
            Joinify.LOGGER.info("Joinify WS opened");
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
                if (JoinifySocketClient.webSocket == webSocket) {
                    JoinifySocketClient.webSocket = null;
                }
                statusMessage = JoinifyTexts.tr("joinify.status.disconnected_ws");
            });
            Joinify.LOGGER.warn("Joinify WS closed: {} {}", statusCode, reason);
            return CompletableFuture.completedFuture(null);
        }

        @Override
        public void onError(WebSocket webSocket, Throwable error) {
            WsTunnelManager.closeAll();
            runOnClient(() -> {
                authenticated = false;
                if (JoinifySocketClient.webSocket == webSocket) {
                    JoinifySocketClient.webSocket = null;
                }
                statusMessage = JoinifyTexts.tr("joinify.status.ws_error", safeMessage(error.getMessage()));
            });
            Joinify.LOGGER.warn("Joinify WS error: {}", error.toString());
        }
    }
}
