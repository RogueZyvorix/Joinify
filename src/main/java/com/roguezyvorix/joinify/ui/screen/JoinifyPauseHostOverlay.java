package com.roguezyvorix.joinify.ui.screen;

import com.roguezyvorix.joinify.ui.JoinifyTexts;
import com.roguezyvorix.joinify.net.JoinifySocketClient;
import com.roguezyvorix.joinify.net.WsTunnelManager;
import com.roguezyvorix.joinify.ui.model.FriendEntry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
//? if >=1.20.1 {
import net.minecraft.client.gui.GuiGraphics;
//?} else {
/*import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.GuiComponent;*/
//?}
import net.minecraft.network.chat.Component;
import com.roguezyvorix.joinify.ui.render.Draw;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 2-step Host World + Invite overlay rendered on top of PauseScreen.
 * Static state so it can be driven by PauseScreenMixin (render) and ScreenEvents (input).
 */
public final class JoinifyPauseHostOverlay {
    private static boolean open = false;
    private static int step = 1;
    private static int hostGameModeIndex = 0;
    private static boolean hostAllowCheats = false;
    private static boolean hostOnlineMode = false;
    private static String hostPort = "25565";
    private static String inviteSearch = "";
    private static boolean searchFocused = false;
    private static boolean portFocused = false;
    private static String status = "";
    private static boolean statusError = false;

    private JoinifyPauseHostOverlay() {}

    public static boolean isOpen() {
        return open;
    }

    public static boolean isStep2() {
        return open && step == 2;
    }

    public static String getInviteSearch() {
        return inviteSearch == null ? "" : inviteSearch;
    }

    public static void setInviteSearch(String value) {
        inviteSearch = value == null ? "" : value;
    }

    public static void open() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getSingleplayerServer() == null) {
            // Not in a local world; fall back to Joinify screen
            mc.setScreen(new JoinifyScreen(mc.screen));
            return;
        }
        open = true;
        status = "";
        statusError = false;
        inviteSearch = "";
        searchFocused = false;
        portFocused = false;
        JoinifySocketClient.connectIfNeeded();

        if (mc.getSingleplayerServer().isPublished()) {
            step = 2;
            WsTunnelManager.setActiveLanPort(mc.getSingleplayerServer().getPort());
            status = JoinifyTexts.tr("joinify.status.host_already").getString();
        } else {
            step = 1;
            hostGameModeIndex = gameModeToIndex(mc.getSingleplayerServer().getDefaultGameType());
            hostAllowCheats = false;
            hostOnlineMode = false;
            if (hostPort == null || hostPort.isBlank()) hostPort = "25565";
        }
    }

    public static void close() {
        open = false;
        searchFocused = false;
        portFocused = false;
    }

    //? if >=1.20.1 {
    public static void render(GuiGraphics g, Font font, int mouseX, int mouseY, int screenW, int screenH) {
    //?} else {
    /*public static void render(PoseStack g, Font font, int mouseX, int mouseY, int screenW, int screenH) {*/
    //?}
        if (!open) return;
        Draw.fill(g, 0, 0, screenW, screenH, 0xB0000000);
        if (step == 1) {
            renderStep1(g, font, mouseX, mouseY, screenW, screenH);
        } else {
            renderStep2(g, font, mouseX, mouseY, screenW, screenH);
        }
    }

    //? if >=1.20.1 {
    private static void renderStep1(GuiGraphics g, Font font, int mouseX, int mouseY, int screenW, int screenH) {
    //?} else {
    /*private static void renderStep1(PoseStack g, Font font, int mouseX, int mouseY, int screenW, int screenH) {*/
    //?}
        int modalW = 320;
        int modalH = 210;
        int x = (screenW - modalW) / 2;
        int y = (screenH - modalH) / 2;
        drawPanel(g, x, y, modalW, modalH);

        Draw.drawString(g, font, JoinifyTexts.tr("joinify.ui.host_world.title"), x + 10, y + 10, 0xFF2DD4A8, true);
        Draw.drawString(g, font, JoinifyTexts.tr("joinify.host.step1"), x + 10, y + 24, 0xFF9AA7B2, true);

        int rowY = y + 44;
        int labelX = x + 12;
        int valueX = x + 140;

        Draw.drawString(g, font, JoinifyTexts.tr("joinify.ui.host_world.game_mode"), labelX, rowY + 5, 0xFF9AA7B2, true);
        drawButton(g, font, mouseX, mouseY, valueX, rowY, 160, 18, JoinifyTexts.tr(gameModeKey(hostGameModeIndex)), false);

        rowY += 28;
        Draw.drawString(g, font, JoinifyTexts.tr("joinify.ui.host_world.allow_cheats"), labelX, rowY + 5, 0xFF9AA7B2, true);
        drawButton(g, font, mouseX, mouseY, valueX, rowY, 160, 18, hostAllowCheats ? JoinifyTexts.tr("joinify.ui.on") : JoinifyTexts.tr("joinify.ui.off"), false);

        rowY += 28;
        Draw.drawString(g, font, JoinifyTexts.tr("joinify.ui.host_world.online_mode"), labelX, rowY + 5, 0xFF9AA7B2, true);
        drawButton(g, font, mouseX, mouseY, valueX, rowY, 160, 18, hostOnlineMode ? JoinifyTexts.tr("joinify.ui.online_mode.premium") : JoinifyTexts.tr("joinify.ui.online_mode.offline"), false);

        rowY += 28;
        Draw.drawString(g, font, JoinifyTexts.tr("joinify.ui.host_world.port"), labelX, rowY + 5, 0xFF9AA7B2, true);
        drawInput(g, font, valueX, rowY, 160, 18, hostPort, portFocused);

        if (status != null && !status.isEmpty()) {
            Draw.drawString(g, font, trim(font, status, modalW - 24), x + 12, y + modalH - 48, statusError ? 0xFFFF6B6B : 0xFF9AA7B2, true);
        }

        int btnY = y + modalH - 28;
        drawButton(g, font, mouseX, mouseY, x + 12, btnY, 90, 18, JoinifyTexts.tr("joinify.ui.cancel"), false);
        drawButton(g, font, mouseX, mouseY, x + modalW - 12 - 120, btnY, 120, 18, JoinifyTexts.tr("joinify.host.start_and_invite"), false);
    }

    //? if >=1.20.1 {
    private static void renderStep2(GuiGraphics g, Font font, int mouseX, int mouseY, int screenW, int screenH) {
    //?} else {
    /*private static void renderStep2(PoseStack g, Font font, int mouseX, int mouseY, int screenW, int screenH) {*/
    //?}
        int modalW = Math.min(420, screenW - 40);
        int modalH = Math.min(320, screenH - 40);
        int x = (screenW - modalW) / 2;
        int y = (screenH - modalH) / 2;
        drawPanel(g, x, y, modalW, modalH);

        Draw.drawString(g, font, JoinifyTexts.tr("joinify.host.invite_title"), x + 10, y + 10, 0xFF2DD4A8, true);
        Draw.drawString(g, font, JoinifyTexts.tr("joinify.host.step2"), x + 10, y + 24, 0xFF9AA7B2, true);

        int searchY = y + 40;
        // Draw only the input background/border; the real EditBox widget renders the text.
        drawInput(g, font, x + 10, searchY, modalW - 20, 18, "", searchFocused);

        int listTop = searchY + 24;
        int listBottom = y + modalH - 34;
        Draw.fill(g, x + 10, listTop, x + modalW - 10, listBottom, 0xFF0D1117);
        drawBorder(g, x + 10, listTop, modalW - 20, listBottom - listTop, 0xFF2A3440);

        List<FriendEntry> friends = JoinifySocketClient.getFriends();
        String q = inviteSearch == null ? "" : inviteSearch.trim().toLowerCase(Locale.ROOT);
        List<FriendEntry> online = new ArrayList<>();
        List<FriendEntry> offline = new ArrayList<>();
        for (FriendEntry f : friends) {
            if (!q.isEmpty() && !f.getName().toLowerCase(Locale.ROOT).contains(q)) continue;
            if (f.isOnline()) online.add(f); else offline.add(f);
        }

        int rowY = listTop + 4;
        rowY = renderFriendGroup(g, font, mouseX, mouseY, x + 12, rowY, modalW - 24, listBottom, JoinifyTexts.tr("joinify.host.online"), online, true);
        rowY = renderFriendGroup(g, font, mouseX, mouseY, x + 12, rowY + 2, modalW - 24, listBottom, JoinifyTexts.tr("joinify.host.offline"), offline, false);

        if (online.isEmpty() && offline.isEmpty()) {
            Draw.drawString(g, font, JoinifyTexts.tr("joinify.ui.no_friends"), x + 16, listTop + 8, 0xFF9AA7B2, true);
        }

        if (status != null && !status.isEmpty()) {
            Draw.drawString(g, font, trim(font, status, modalW - 140), x + 12, y + modalH - 24, statusError ? 0xFFFF6B6B : 0xFF9AA7B2, true);
        }

        drawButton(g, font, mouseX, mouseY, x + modalW - 12 - 70, y + modalH - 28, 70, 18, JoinifyTexts.tr("joinify.host.done"), false);
    }

    //? if >=1.20.1 {
    private static int renderFriendGroup(GuiGraphics g, Font font, int mouseX, int mouseY, int x, int y, int w, int listBottom, Component label, List<FriendEntry> list, boolean online) {
    //?} else {
    /*private static int renderFriendGroup(PoseStack g, Font font, int mouseX, int mouseY, int x, int y, int w, int listBottom, Component label, List<FriendEntry> list, boolean online) {*/
    //?}
        if (y > listBottom - 12) return y;
        Draw.drawString(g, font, label, x, y, online ? 0xFF4ADE80 : 0xFF8B949E, true);
        y += 12;
        for (FriendEntry f : list) {
            if (y + 18 > listBottom) break;
            boolean hover = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + 18;
            Draw.fill(g, x, y, x + w, y + 18, hover ? 0xFF1F2D36 : 0xFF151C24);
            int dot = online ? 0xFF4ADE80 : 0xFF8B949E;
            Draw.fill(g, x + 4, y + 7, x + 8, y + 11, dot);
            Draw.drawString(g, font, f.getName(), x + 14, y + 5, 0xFFE6EDF3, true);

            int plusX = x + w - 22;
            boolean plusHover = mouseX >= plusX && mouseX < plusX + 18 && mouseY >= y + 1 && mouseY < y + 17;
            int plusBg = !online ? 0xFF2A2F35 : (plusHover ? 0xFF2C6B5A : 0xFF22303A);
            Draw.fill(g, plusX, y + 1, plusX + 18, y + 17, plusBg);
            drawBorder(g, plusX, y + 1, 18, 16, online ? 0xFF2DD4A8 : 0xFF555B61);
            Draw.drawString(g, font, "+", plusX + 6, y + 5, online ? 0xFF2DD4A8 : 0xFF777E85, true);
            y += 20;
        }
        if (list.isEmpty()) {
            Draw.drawString(g, font, JoinifyTexts.literal("-"), x + 4, y, 0xFF6E7681, true);
            y += 12;
        }
        return y;
    }

    public static boolean mouseClicked(double mouseX, double mouseY, int button, int screenW, int screenH) {
        if (!open) return false;
        if (button != 0) return true; // consume
        int mx = (int) mouseX;
        int my = (int) mouseY;
        if (step == 1) return handleStep1Click(mx, my, screenW, screenH);
        return handleStep2Click(mx, my, screenW, screenH);
    }

    private static boolean handleStep1Click(int mx, int my, int screenW, int screenH) {
        int modalW = 320;
        int modalH = 210;
        int x = (screenW - modalW) / 2;
        int y = (screenH - modalH) / 2;
        int rowY = y + 44;
        int valueX = x + 140;

        if (isHover(mx, my, valueX, rowY, 160, 18)) { hostGameModeIndex = (hostGameModeIndex + 1) % 4; status = ""; return true; }
        rowY += 28;
        if (isHover(mx, my, valueX, rowY, 160, 18)) { hostAllowCheats = !hostAllowCheats; status = ""; return true; }
        rowY += 28;
        if (isHover(mx, my, valueX, rowY, 160, 18)) { hostOnlineMode = !hostOnlineMode; status = ""; return true; }
        rowY += 28;
        if (isHover(mx, my, valueX, rowY, 160, 18)) { portFocused = true; searchFocused = false; return true; } else { portFocused = false; }

        int btnY = y + modalH - 28;
        if (isHover(mx, my, x + 12, btnY, 90, 18)) { close(); return true; }
        if (isHover(mx, my, x + modalW - 12 - 120, btnY, 120, 18)) { startHostingAndGoNext(); return true; }
        return true; // consume clicks while modal open
    }

    private static boolean handleStep2Click(int mx, int my, int screenW, int screenH) {
        int modalW = Math.min(420, screenW - 40);
        int modalH = Math.min(320, screenH - 40);
        int x = (screenW - modalW) / 2;
        int y = (screenH - modalH) / 2;

        int searchY = y + 40;
        if (isHover(mx, my, x + 10, searchY, modalW - 20, 18)) {
            // Let the real EditBox widget handle focus/click.
            searchFocused = true;
            portFocused = false;
            return false;
        } else {
            searchFocused = false;
        }

        if (isHover(mx, my, x + modalW - 12 - 70, y + modalH - 28, 70, 18)) { close(); return true; }

        int listTop = searchY + 24;
        int listBottom = y + modalH - 34;
        List<FriendEntry> friends = JoinifySocketClient.getFriends();
        String q = inviteSearch == null ? "" : inviteSearch.trim().toLowerCase(Locale.ROOT);
        List<FriendEntry> online = new ArrayList<>();
        List<FriendEntry> offline = new ArrayList<>();
        for (FriendEntry f : friends) {
            if (!q.isEmpty() && !f.getName().toLowerCase(Locale.ROOT).contains(q)) continue;
            if (f.isOnline()) online.add(f); else offline.add(f);
        }

        int rowY = listTop + 4 + 12; // header
        for (FriendEntry f : online) {
            if (rowY + 18 > listBottom) break;
            int plusX = x + 12 + (modalW - 24) - 22;
            if (isHover(mx, my, plusX, rowY + 1, 18, 16)) {
                if (f.isOnline()) {
                    WsTunnelManager.sendHostInvite(f.getName());
                    status = JoinifyTexts.tr("joinify.status.invite_sending", f.getName()).getString();
                    statusError = false;
                }
                return true;
            }
            rowY += 20;
        }
        if (online.isEmpty()) rowY += 12;
        rowY += 2 + 12; // offline header
        for (FriendEntry f : offline) {
            if (rowY + 18 > listBottom) break;
            int plusX = x + 12 + (modalW - 24) - 22;
            if (isHover(mx, my, plusX, rowY + 1, 18, 16)) {
                status = JoinifyTexts.tr("joinify.status.friend_offline").getString();
                statusError = true;
                return true;
            }
            rowY += 20;
        }
        return true;
    }

    private static void startHostingAndGoNext() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getSingleplayerServer() == null) {
            status = JoinifyTexts.tr("joinify.status.host_no_world").getString();
            statusError = true;
            return;
        }
        if (mc.getSingleplayerServer().isPublished()) {
            WsTunnelManager.setActiveLanPort(mc.getSingleplayerServer().getPort());
            step = 2;
            status = JoinifyTexts.tr("joinify.status.host_already").getString();
            statusError = false;
            return;
        }

        int port;
        try {
            port = Integer.parseInt(hostPort == null ? "" : hostPort.trim());
        } catch (NumberFormatException e) {
            status = JoinifyTexts.tr("joinify.status.host_port_invalid").getString();
            statusError = true;
            return;
        }
        if (port < 1024 || port > 65535) {
            status = JoinifyTexts.tr("joinify.status.host_port_range").getString();
            statusError = true;
            return;
        }

        try {
            mc.getSingleplayerServer().setUsesAuthentication(hostOnlineMode);
            boolean ok = mc.getSingleplayerServer().publishServer(indexToGameMode(hostGameModeIndex), hostAllowCheats, port);
            if (ok) {
                WsTunnelManager.setActiveLanPort(port);
                step = 2;
                searchFocused = true;
                portFocused = false;
                status = JoinifyTexts.tr("joinify.status.host_success", port).getString();
                statusError = false;
            } else {
                status = JoinifyTexts.tr("joinify.status.host_failed_port", port).getString();
                statusError = true;
            }
        } catch (Exception e) {
            status = JoinifyTexts.tr("joinify.status.host_failed", String.valueOf(e.getMessage())).getString();
            statusError = true;
        }
    }

    public static boolean keyPressed(int keyCode) {
        if (!open) return false;
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) { close(); return true; }
        if (step == 1 && portFocused) {
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) { startHostingAndGoNext(); return true; }
            if (keyCode == GLFW.GLFW_KEY_BACKSPACE && hostPort != null && !hostPort.isEmpty()) { hostPort = hostPort.substring(0, hostPort.length() - 1); return true; }
            // Accept digits via key codes (charTyped is not intercepted globally).
            char digit = digitFromKeyCode(keyCode);
            if (digit != 0) {
                if (hostPort == null) hostPort = "";
                if (hostPort.length() < 5) hostPort += digit;
            }
            return true;
        }
        // Step 2 search is handled by the real EditBox widget.
        return true; // consume while modal open
    }

    public static boolean charTyped(char chr) {
        if (!open) return false;
        if (step == 1 && portFocused) {
            if (hostPort == null) hostPort = "";
            if (hostPort.length() < 5 && chr >= '0' && chr <= '9') hostPort += chr;
            return true;
        }
        if (step == 2 && searchFocused) {
            if (inviteSearch == null) inviteSearch = "";
            if (inviteSearch.length() < 24 && chr >= 32 && chr != 127) inviteSearch += chr;
            return true;
        }
        return true;
    }

    private static char digitFromKeyCode(int keyCode) {
        if (keyCode >= GLFW.GLFW_KEY_0 && keyCode <= GLFW.GLFW_KEY_9) {
            return (char) ('0' + (keyCode - GLFW.GLFW_KEY_0));
        }
        if (keyCode >= GLFW.GLFW_KEY_KP_0 && keyCode <= GLFW.GLFW_KEY_KP_9) {
            return (char) ('0' + (keyCode - GLFW.GLFW_KEY_KP_0));
        }
        return 0;
    }

    //? if >=1.20.1 {
    private static void drawPanel(GuiGraphics g, int x, int y, int w, int h) {
    //?} else {
    /*private static void drawPanel(PoseStack g, int x, int y, int w, int h) {*/
    //?}
        Draw.fill(g, x, y, x + w, y + h, 0xF0141A20);
        Draw.fill(g, x, y, x + w, y + 1, 0xFF2DD4A8);
        Draw.fill(g, x, y + h - 1, x + w, y + h, 0xFF2DD4A8);
        Draw.fill(g, x, y, x + 1, y + h, 0xFF2DD4A8);
        Draw.fill(g, x + w - 1, y, x + w, y + h, 0xFF2DD4A8);
    }

    //? if >=1.20.1 {
    private static void drawBorder(GuiGraphics g, int x, int y, int w, int h, int color) {
    //?} else {
    /*private static void drawBorder(PoseStack g, int x, int y, int w, int h, int color) {*/
    //?}
        Draw.fill(g, x, y, x + w, y + 1, color);
        Draw.fill(g, x, y + h - 1, x + w, y + h, color);
        Draw.fill(g, x, y, x + 1, y + h, color);
        Draw.fill(g, x + w - 1, y, x + w, y + h, color);
    }

    //? if >=1.20.1 {
    private static void drawButton(GuiGraphics g, Font font, int mouseX, int mouseY, int x, int y, int w, int h, Component label, boolean active) {
    //?} else {
    /*private static void drawButton(PoseStack g, Font font, int mouseX, int mouseY, int x, int y, int w, int h, Component label, boolean active) {*/
    //?}
        boolean hover = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
        int bg = active ? 0xFF1E3A3A : (hover ? 0xFF2C3E4A : 0xFF22303A);
        Draw.fill(g, x, y, x + w, y + h, bg);
        drawBorder(g, x, y, w, h, active ? 0xFF2DD4A8 : 0xFF3A4552);
        int tw = font.width(label);
        Draw.drawString(g, font, label, x + (w - tw) / 2, y + (h - 8) / 2, hover ? 0xFF2DD4A8 : 0xFFE6EDF3, true);
    }

    //? if >=1.20.1 {
    private static void drawInput(GuiGraphics g, Font font, int x, int y, int w, int h, String value, boolean focused) {
    //?} else {
    /*private static void drawInput(PoseStack g, Font font, int x, int y, int w, int h, String value, boolean focused) {*/
    //?}
        int border = focused ? 0xFF2DD4A8 : 0xFF3A4552;
        Draw.fill(g, x, y, x + w, y + h, 0xFF0D1117);
        drawBorder(g, x, y, w, h, border);
        String shown = value == null ? "" : value;
        if (focused && System.currentTimeMillis() / 500 % 2 == 0) shown = shown + "_";
        Draw.drawString(g, font, trim(font, shown, w - 8), x + 4, y + (h - 8) / 2, 0xFFE6EDF3, true);
    }

    private static String trim(Font font, String text, int maxWidth) {
        if (text == null) return "";
        if (font.width(text) <= maxWidth) return text;
        String ellipsis = "...";
        int ew = font.width(ellipsis);
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            String next = out.toString() + text.charAt(i);
            if (font.width(next) + ew > maxWidth) break;
            out.append(text.charAt(i));
        }
        return out + ellipsis;
    }

    private static boolean isHover(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private static int gameModeToIndex(net.minecraft.world.level.GameType type) {
        if (type == null) return 0;
        if (type == net.minecraft.world.level.GameType.CREATIVE) return 1;
        if (type == net.minecraft.world.level.GameType.ADVENTURE) return 2;
        if (type == net.minecraft.world.level.GameType.SPECTATOR) return 3;
        return 0;
    }

    private static net.minecraft.world.level.GameType indexToGameMode(int index) {
        return switch (index) {
            case 1 -> net.minecraft.world.level.GameType.CREATIVE;
            case 2 -> net.minecraft.world.level.GameType.ADVENTURE;
            case 3 -> net.minecraft.world.level.GameType.SPECTATOR;
            default -> net.minecraft.world.level.GameType.SURVIVAL;
        };
    }

    private static String gameModeKey(int index) {
        return switch (index) {
            case 1 -> "joinify.ui.gamemode.creative";
            case 2 -> "joinify.ui.gamemode.adventure";
            case 3 -> "joinify.ui.gamemode.spectator";
            default -> "joinify.ui.gamemode.survival";
        };
    }
}
