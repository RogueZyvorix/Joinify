package com.roguezyvorix.zyconnect.ui.toast;

import com.roguezyvorix.zyconnect.Zyconnect;
import com.roguezyvorix.zyconnect.net.WsTunnelManager;
import com.roguezyvorix.zyconnect.net.ZyconnectSocketClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;

public final class ZyconnectToastManager {
    public enum Type {
        INFO,
        FRIEND_REQUEST,
        CHAT,
        INVITE
    }

    public static final class Toast {
        public final Type type;
        public final String line1;
        public final String line2;
        public final String inviteTarget;
        public final boolean inviteTunnel;
        public final long createdAt;
        public final long durationMs;

        public Toast(Type type, String line1, String line2, String inviteTarget, boolean inviteTunnel, long durationMs) {
            this.type = type;
            this.line1 = line1;
            this.line2 = line2;
            this.inviteTarget = inviteTarget;
            this.inviteTunnel = inviteTunnel;
            this.createdAt = System.currentTimeMillis();
            this.durationMs = durationMs;
        }

        public boolean isExpired() {
            return System.currentTimeMillis() - createdAt > durationMs;
        }
    }

    private static volatile Toast currentToast;

    private ZyconnectToastManager() {
    }

    public static void show(Type type, String line1, String line2) {
        show(type, line1, line2, null, false);
    }

    private static void show(Type type, String line1, String line2, String inviteTarget, boolean inviteTunnel) {
        long duration = type == Type.INVITE ? ZyconnectSocketClient.INVITE_EXPIRE_MS : 6000L;
        currentToast = new Toast(type, line1, line2, inviteTarget, inviteTunnel, duration);
    }

    public static void showFriendRequest(String username) {
        show(Type.FRIEND_REQUEST,
                net.minecraft.network.chat.Component.translatable("zyconnect.toast.friend_request.title", username).getString(),
                net.minecraft.network.chat.Component.translatable("zyconnect.toast.friend_request.body").getString());
    }

    public static void showChat(String username, String message) {
        show(Type.CHAT,
                net.minecraft.network.chat.Component.translatable("zyconnect.toast.chat.title", username).getString(),
                message);
    }

    public static void showInvite(String username, boolean tunnel, String serverAddress) {
        show(Type.INVITE,
                net.minecraft.network.chat.Component.translatable("zyconnect.ui.invite_from", username).getString(),
                net.minecraft.network.chat.Component.translatable("zyconnect.toast.invite.body").getString(),
                tunnel ? username : serverAddress,
                tunnel);
    }

    public static void clearInviteToast() {
        Toast toast = currentToast;
        if (toast != null && toast.type == Type.INVITE) {
            currentToast = null;
        }
    }

    public static Toast getCurrentToast() {
        Toast t = currentToast;
        if (t != null && t.isExpired()) {
            currentToast = null;
            return null;
        }
        return t;
    }

    public static void clear() {
        currentToast = null;
    }

    public static void render(GuiGraphics context, int screenWidth, int screenHeight) {
        Toast toast = getCurrentToast();
        if (toast == null) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.font == null) {
            return;
        }

        String l1 = toast.line1 == null ? "" : toast.line1;
        String l2 = toast.line2 == null ? "" : toast.line2;
        int w = Math.max(mc.font.width(l1), mc.font.width(l2)) + 20;
        w = Math.max(180, Math.min(320, w));
        int h = 34;
        int x = screenWidth - w - 8;
        int y = screenHeight - h - 8;

        context.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xFF2DD4A8);
        context.fill(x, y, x + w, y + h, 0xEE141A20);
        context.drawString(mc.font, trim(mc, l1, w - 12), x + 6, y + 6, 0xFFE6EDF3, true);
        int l2Color = toast.type == Type.INVITE ? 0xFF7DD3FC : 0xFF9AA7B2;
        context.drawString(mc.font, trim(mc, l2, w - 12), x + 6, y + 20, l2Color, true);
    }

    public static boolean isMouseOver(double mouseX, double mouseY, int screenWidth, int screenHeight) {
        Toast toast = getCurrentToast();
        if (toast == null) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        String l1 = toast.line1 == null ? "" : toast.line1;
        String l2 = toast.line2 == null ? "" : toast.line2;
        int w = Math.max(mc.font.width(l1), mc.font.width(l2)) + 20;
        w = Math.max(180, Math.min(320, w));
        int h = 34;
        int x = screenWidth - w - 8;
        int y = screenHeight - h - 8;
        return mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + h;
    }

    public static boolean handleClick(double mouseX, double mouseY, int screenWidth, int screenHeight) {
        Toast toast = getCurrentToast();
        if (toast == null) {
            return false;
        }
        if (!isMouseOver(mouseX, mouseY, screenWidth, screenHeight)) {
            return false;
        }
        if (toast.type == Type.INVITE && toast.inviteTarget != null && !toast.inviteTarget.isBlank()) {
            return joinInviteTarget(toast.inviteTarget, toast.inviteTunnel);
        }
        clear();
        return true;
    }

    public static boolean acceptInviteShortcut() {
        Toast toast = getCurrentToast();
        if (toast == null || toast.type != Type.INVITE) {
            return false;
        }
        if (toast.inviteTarget == null || toast.inviteTarget.isBlank()) {
            return false;
        }
        return joinInviteTarget(toast.inviteTarget, toast.inviteTunnel);
    }

    private static boolean joinInviteTarget(String target, boolean tunnel) {
        ZyconnectSocketClient.clearLastInvite();
        clear();
        Minecraft mc = Minecraft.getInstance();
        if (mc == null) {
            return false;
        }
        String address = tunnel ? WsTunnelManager.openClientTunnel(target) : target;
        if (address == null || address.isBlank()) {
            Zyconnect.LOGGER.warn("Failed to prepare invite connection for {}", target);
            return true;
        }
        if ("Singleplayer/LAN".equalsIgnoreCase(address) || "Unknown".equalsIgnoreCase(address)) {
            Zyconnect.LOGGER.warn("Invite address is not a direct multiplayer address: {}", address);
            return true;
        }
        try {
            Screen parent = mc.screen;
            //? if >=1.20.5 {
            ServerAddress serverAddress = ServerAddress.parseString(address);
            ServerData serverData = new ServerData("Zyconnect Invite", address, ServerData.Type.OTHER);
            ConnectScreen.startConnecting(parent, mc, serverAddress, serverData, false, null);
            //?} else {
            /*ServerAddress serverAddress = ServerAddress.parseString(address);
            ServerData serverData = new ServerData("Zyconnect Invite", address, false);
            ConnectScreen.startConnecting(parent, mc, serverAddress, serverData, false);*/
            //?}
            return true;
        } catch (Exception e) {
            Zyconnect.LOGGER.warn("Failed to join invite address: {}", e.toString());
            return false;
        }
    }

    private static String trim(Minecraft mc, String text, int maxWidth) {
        if (text == null) return "";
        if (mc.font.width(text) <= maxWidth) return text;
        String ellipsis = "...";
        int ellipsisWidth = mc.font.width(ellipsis);
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            String next = out.toString() + text.charAt(i);
            if (mc.font.width(next) + ellipsisWidth > maxWidth) {
                break;
            }
            out.append(text.charAt(i));
        }
        return out + ellipsis;
    }
}
