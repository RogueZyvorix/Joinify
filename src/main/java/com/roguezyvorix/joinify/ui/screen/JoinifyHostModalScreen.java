package com.roguezyvorix.joinify.ui.screen;

import com.roguezyvorix.joinify.ui.JoinifyTexts;
import com.roguezyvorix.joinify.net.JoinifySocketClient;
import com.roguezyvorix.joinify.net.WsTunnelManager;
import com.roguezyvorix.joinify.ui.model.FriendEntry;
import net.minecraft.client.Minecraft;
//? if >=1.20.1 {
import net.minecraft.client.gui.GuiGraphics;
//?} else {
/*import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.GuiComponent;*/
//?}
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import com.roguezyvorix.joinify.ui.render.Draw;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class JoinifyHostModalScreen extends Screen {
    private static final int STEP1_W = 280;
    private static final int STEP1_H = 195;
    private static final int STEP2_W = 280;
    private static final int STEP2_H = 205;

    private final Screen parent;
    private int step = 1;
    private int hostGameModeIndex = 0;
    private boolean hostAllowCheats = false;
    private boolean hostOnlineMode = false;
    private String hostPort = "25565";
    private boolean portFocused = false;
    private String status = "";
    private boolean statusError = false;
    private EditBox searchBox;

    public JoinifyHostModalScreen(Screen parent) {
        super(JoinifyTexts.tr("joinify.ui.host_world.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        JoinifySocketClient.connectIfNeeded();

        Minecraft mc = Minecraft.getInstance();
        if (mc.getSingleplayerServer() != null && mc.getSingleplayerServer().isPublished()) {
            step = 2;
            WsTunnelManager.setActiveLanPort(mc.getSingleplayerServer().getPort());
            status = JoinifyTexts.tr("joinify.status.host_already").getString();
            statusError = false;
        } else if (step != 2) {
            step = 1;
            if (mc.getSingleplayerServer() != null) {
                hostGameModeIndex = gameModeToIndex(mc.getSingleplayerServer().getDefaultGameType());
            }
        }

        int modalW = step == 1 ? STEP1_W : STEP2_W;
        int modalH = step == 1 ? STEP1_H : STEP2_H;
        int x = (this.width - modalW) / 2;
        int y = (this.height - modalH) / 2;
        int searchY = y + 40;

        this.searchBox = new EditBox(this.font, x + 10, searchY, modalW - 20, 18, JoinifyTexts.tr("joinify.host.search"));
        this.searchBox.setMaxLength(24);
        //? if >1.18.2 {
        this.searchBox.setHint(JoinifyTexts.tr("joinify.host.search"));
        //?}
        this.searchBox.setVisible(step == 2);
        this.searchBox.setEditable(step == 2);
        this.addRenderableWidget(this.searchBox);

        if (step == 2) {
            this.setInitialFocus(this.searchBox);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    //? if >=1.21.1 {
    @Override
    public void renderBackground(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        Draw.fill(guiGraphics, 0, 0, this.width, this.height, 0x88000000);
    }
    //?} else if >=1.20.1 {
    /*@Override
    public void renderBackground(GuiGraphics guiGraphics) {
        Draw.fill(guiGraphics, 0, 0, this.width, this.height, 0x88000000);
    }*/
    //?} else {
    /*@Override
    public void renderBackground(PoseStack guiGraphics) {
        Draw.fill(guiGraphics, 0, 0, this.width, this.height, 0x88000000);
    }*/
    //?}

    @Override
    //? if >=1.20.1 {
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
    //?} else {
    /*public void render(PoseStack g, int mouseX, int mouseY, float delta) {*/
    //?}
        // 1) dark background (no blur)
        //? if >=1.21.1 {
        this.renderBackground(g, mouseX, mouseY, delta);
        //?} else {
        /*this.renderBackground(g);*/
        //?}

        // 2) modal box/panel
        if (step == 1) {
            renderStep1(g, mouseX, mouseY, false);
        } else {
            renderStep2(g, mouseX, mouseY, false);
        }

        // 3) widgets (EditBox)
        super.render(g, mouseX, mouseY, delta);

        // 4) labels/text on top (sharp)
        if (step == 1) {
            renderStep1(g, mouseX, mouseY, true);
        } else {
            renderStep2(g, mouseX, mouseY, true);
        }
    }

    //? if >=1.20.1 {
    private void renderStep1(GuiGraphics g, int mouseX, int mouseY, boolean textOnly) {
    //?} else {
    /*private void renderStep1(PoseStack g, int mouseX, int mouseY, boolean textOnly) {*/
    //?}
        int modalW = Math.min(STEP1_W, this.width - 40);
        int modalH = STEP1_H;
        int x = (this.width - modalW) / 2;
        int y = (this.height - modalH) / 2;

        if (!textOnly) {
            drawPanel(g, x, y, modalW, modalH);
        }

        int rowY = y + 40;
        int labelX = x + 12;
        int valueX = x + 118;
        int valueW = modalW - (valueX - x) - 12;

        if (textOnly) {
            Draw.drawString(g, this.font, JoinifyTexts.tr("joinify.ui.host_world.title"), x + 10, y + 10, 0xFF2DD4A8, true);
            Draw.drawString(g, this.font, JoinifyTexts.tr("joinify.host.step1"), x + 10, y + 22, 0xFF9AA7B2, true);
            Draw.drawString(g, this.font, JoinifyTexts.tr("joinify.ui.host_world.game_mode"), labelX, rowY + 5, 0xFF9AA7B2, true);
        }
        drawButton(g, mouseX, mouseY, valueX, rowY, valueW, 18, JoinifyTexts.tr(gameModeKey(hostGameModeIndex)), false, textOnly);

        rowY += 24;
        if (textOnly) Draw.drawString(g, this.font, JoinifyTexts.tr("joinify.ui.host_world.allow_cheats"), labelX, rowY + 5, 0xFF9AA7B2, true);
        drawButton(g, mouseX, mouseY, valueX, rowY, valueW, 18, hostAllowCheats ? JoinifyTexts.tr("joinify.ui.on") : JoinifyTexts.tr("joinify.ui.off"), false, textOnly);

        rowY += 24;
        if (textOnly) Draw.drawString(g, this.font, JoinifyTexts.tr("joinify.ui.host_world.online_mode"), labelX, rowY + 5, 0xFF9AA7B2, true);
        drawButton(g, mouseX, mouseY, valueX, rowY, valueW, 18, hostOnlineMode ? JoinifyTexts.tr("joinify.ui.online_mode.premium") : JoinifyTexts.tr("joinify.ui.online_mode.offline"), false, textOnly);

        rowY += 24;
        if (textOnly) Draw.drawString(g, this.font, JoinifyTexts.tr("joinify.ui.host_world.port"), labelX, rowY + 5, 0xFF9AA7B2, true);
        drawInput(g, valueX, rowY, valueW, 18, hostPort, portFocused, textOnly);

        if (textOnly && status != null && !status.isEmpty()) {
            Draw.drawString(g, this.font, trim(status, modalW - 24), x + 10, y + modalH - 44, statusError ? 0xFFFF6B6B : 0xFF9AA7B2, true);
        }

        int btnY = y + modalH - 28;
        drawButton(g, mouseX, mouseY, x + 10, btnY, 80, 18, JoinifyTexts.tr("joinify.ui.cancel"), false, textOnly);
        drawButton(g, mouseX, mouseY, x + modalW - 10 - 110, btnY, 110, 18, JoinifyTexts.tr("joinify.host.start_and_invite"), false, textOnly);
    }

    //? if >=1.20.1 {
    private void renderStep2(GuiGraphics g, int mouseX, int mouseY, boolean textOnly) {
    //?} else {
    /*private void renderStep2(PoseStack g, int mouseX, int mouseY, boolean textOnly) {*/
    //?}
        int modalW = Math.min(STEP2_W, this.width - 40);
        int modalH = STEP2_H;
        int x = (this.width - modalW) / 2;
        int y = (this.height - modalH) / 2;

        if (!textOnly) {
            drawPanel(g, x, y, modalW, modalH);
        }

        int searchY = y + 40;
        if (!textOnly) {
            // Search box background/border (EditBox widget renders text)
            drawBorder(g, x + 10, searchY, modalW - 20, 18, searchBox != null && searchBox.isFocused() ? 0xFF2DD4A8 : 0xFF3A4552);
            int listTop = searchY + 24;
            int listBottom = y + modalH - 30;
            Draw.fill(g, x + 10, listTop, x + modalW - 10, listBottom, 0xFF0D1117);
            drawBorder(g, x + 10, listTop, modalW - 20, listBottom - listTop, 0xFF2A3440);
        }

        int listTop = searchY + 24;
        int listBottom = y + modalH - 30;

        if (textOnly) {
            Draw.drawString(g, this.font, JoinifyTexts.tr("joinify.host.invite_title"), x + 10, y + 10, 0xFF2DD4A8, true);
            Draw.drawString(g, this.font, JoinifyTexts.tr("joinify.host.step2"), x + 10, y + 22, 0xFF9AA7B2, true);

            List<FriendEntry> friends = JoinifySocketClient.getFriends();
            String q = searchBox == null ? "" : searchBox.getValue().trim().toLowerCase(Locale.ROOT);
            List<FriendEntry> online = new ArrayList<>();
            List<FriendEntry> offline = new ArrayList<>();
            for (FriendEntry f : friends) {
                if (!q.isEmpty() && !f.getName().toLowerCase(Locale.ROOT).contains(q)) continue;
                if (f.isOnline()) online.add(f); else offline.add(f);
            }

            int rowY = listTop + 4;
            if (online.isEmpty() && offline.isEmpty()) {
                Draw.drawString(g, this.font, JoinifyTexts.tr("joinify.ui.no_friends"), x + 6, rowY + 2, 0xFF9AA7B2, true);
            } else {
                rowY = renderFriendGroup(g, mouseX, mouseY, x + 12, rowY, modalW - 24, listBottom, JoinifyTexts.tr("joinify.host.online"), online, true);
                rowY = renderFriendGroup(g, mouseX, mouseY, x + 12, rowY + 4, modalW - 24, listBottom, JoinifyTexts.tr("joinify.host.offline"), offline, false);
            }

            if (status != null && !status.isEmpty()) {
                int statusY = y + modalH - 24;
                Draw.drawString(g, this.font, trim(status, modalW - 100), x + 10, statusY, statusError ? 0xFFFF6B6B : 0xFF9AA7B2, true);
            }
        }

        drawButton(g, mouseX, mouseY, x + modalW - 10 - 60, y + modalH - 24, 60, 18, JoinifyTexts.tr("joinify.host.done"), false, textOnly);
    }

    //? if >=1.20.1 {
    private int renderFriendGroup(GuiGraphics g, int mouseX, int mouseY, int x, int y, int w, int listBottom, Component label, List<FriendEntry> list, boolean online) {
    //?} else {
    /*private int renderFriendGroup(PoseStack g, int mouseX, int mouseY, int x, int y, int w, int listBottom, Component label, List<FriendEntry> list, boolean online) {*/
    //?}
        if (y > listBottom - 10) return y;
        // header (text)
        Draw.drawString(g, this.font, label, x, y, online ? 0xFF4ADE80 : 0xFF8B949E, true);
        y += 14; // +14px spacing below header to avoid overlap
        if (list.isEmpty()) {
            if (y + 10 <= listBottom) {
                Draw.drawString(g, this.font, JoinifyTexts.tr("joinify.host.none"), x + 4, y, 0xFF6E7681, true);
                y += 12;
            }
            return y;
        }
        for (FriendEntry f : list) {
            if (y + 16 > listBottom) break;
            boolean hover = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + 16;
            // row bg + dot + button bg (draw behind text is ok in text pass; keep simple)
            Draw.fill(g, x, y, x + w, y + 16, hover ? 0xFF1F2D36 : 0xFF151C24);
            int dot = online ? 0xFF4ADE80 : 0xFF8B949E;
            Draw.fill(g, x + 4, y + 6, x + 8, y + 10, dot);
            Draw.drawString(g, this.font, f.getName(), x + 14, y + 4, 0xFFE6EDF3, true);

            int plusX = x + w - 18;
            boolean plusHover = mouseX >= plusX && mouseX < plusX + 16 && mouseY >= y && mouseY < y + 16;
            int plusBg = !online ? 0xFF2A2F35 : (plusHover ? 0xFF2C6B5A : 0xFF22303A);
            Draw.fill(g, plusX, y, plusX + 16, y + 16, plusBg);
            drawBorder(g, plusX, y, 16, 16, online ? 0xFF2DD4A8 : 0xFF555B61);
            Draw.drawString(g, this.font, "+", plusX + 4, y + 4, online ? 0xFF2DD4A8 : 0xFF777E85, true);
            y += 18;
        }
        return y;
    }

    //? if >=1.21.9 {
    @Override
    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        if (handleMouseClicked(event.x(), event.y(), event.button())) {
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }
    //?} else {
    /*@Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (handleMouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }*/
    //?}

    private boolean handleMouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) return false;
        int mx = (int) mouseX;
        int my = (int) mouseY;
        if (step == 1) {
            return handleStep1Click(mx, my);
        }
        return handleStep2Click(mx, my);
    }

    private boolean handleStep1Click(int mx, int my) {
        int modalW = Math.min(STEP1_W, this.width - 40);
        int modalH = STEP1_H;
        int x = (this.width - modalW) / 2;
        int y = (this.height - modalH) / 2;
        int rowY = y + 40;
        int valueX = x + 118;
        int valueW = modalW - (valueX - x) - 12;

        if (isHover(mx, my, valueX, rowY, valueW, 18)) { hostGameModeIndex = (hostGameModeIndex + 1) % 4; status = ""; return true; }
        rowY += 24;
        if (isHover(mx, my, valueX, rowY, valueW, 18)) { hostAllowCheats = !hostAllowCheats; status = ""; return true; }
        rowY += 24;
        if (isHover(mx, my, valueX, rowY, valueW, 18)) { hostOnlineMode = !hostOnlineMode; status = ""; return true; }
        rowY += 24;
        if (isHover(mx, my, valueX, rowY, valueW, 18)) { portFocused = true; return true; } else { portFocused = false; }

        int btnY = y + modalH - 28;
        if (isHover(mx, my, x + 10, btnY, 80, 18)) { onClose(); return true; }
        if (isHover(mx, my, x + modalW - 10 - 110, btnY, 110, 18)) { startHostingAndGoNext(); return true; }
        return false;
    }

    private boolean handleStep2Click(int mx, int my) {
        int modalW = Math.min(STEP2_W, this.width - 40);
        int modalH = STEP2_H;
        int x = (this.width - modalW) / 2;
        int y = (this.height - modalH) / 2;

        // Done
        if (isHover(mx, my, x + modalW - 10 - 60, y + modalH - 24, 60, 18)) {
            onClose();
            return true;
        }

        int searchY = y + 40;
        int listTop = searchY + 24;
        int listBottom = y + modalH - 30;
        List<FriendEntry> friends = JoinifySocketClient.getFriends();
        String q = searchBox == null ? "" : searchBox.getValue().trim().toLowerCase(Locale.ROOT);
        List<FriendEntry> online = new ArrayList<>();
        List<FriendEntry> offline = new ArrayList<>();
        for (FriendEntry f : friends) {
            if (!q.isEmpty() && !f.getName().toLowerCase(Locale.ROOT).contains(q)) continue;
            if (f.isOnline()) online.add(f); else offline.add(f);
        }

        int rowY = listTop + 4;
        // Online group
        rowY += 14;
        if (online.isEmpty()) {
            rowY += 12;
        } else {
            for (FriendEntry f : online) {
                if (rowY + 16 > listBottom) break;
                int plusX = x + 12 + (modalW - 24) - 18;
                if (isHover(mx, my, plusX, rowY, 16, 16)) {
                    WsTunnelManager.sendHostInvite(f.getName());
                    status = JoinifyTexts.tr("joinify.status.invite_sending", f.getName()).getString();
                    statusError = false;
                    return true;
                }
                rowY += 18;
            }
        }

        // Offline group
        rowY += 4;
        rowY += 14;
        if (offline.isEmpty()) {
            rowY += 12;
        } else {
            for (FriendEntry f : offline) {
                if (rowY + 16 > listBottom) break;
                int plusX = x + 12 + (modalW - 24) - 18;
                if (isHover(mx, my, plusX, rowY, 16, 16)) {
                    status = JoinifyTexts.tr("joinify.status.friend_offline").getString();
                    statusError = true;
                    return true;
                }
                rowY += 18;
            }
        }

        return false;
    }

    private void startHostingAndGoNext() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getSingleplayerServer() == null) {
            status = JoinifyTexts.tr("joinify.status.host_no_world").getString();
            statusError = true;
            return;
        }
        if (mc.getSingleplayerServer().isPublished()) {
            WsTunnelManager.setActiveLanPort(mc.getSingleplayerServer().getPort());
            goToStep2();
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
                goToStep2();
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

    private void goToStep2() {
        step = 2;
        portFocused = false;
        // Rebuild widgets for step 2 (position search box for new modal size)
        this.clearWidgets();
        int modalW = Math.min(STEP2_W, this.width - 40);
        int modalH = STEP2_H;
        int x = (this.width - modalW) / 2;
        int y = (this.height - modalH) / 2;
        int searchY = y + 40;
        this.searchBox = new EditBox(this.font, x + 10, searchY, modalW - 20, 18, JoinifyTexts.tr("joinify.host.search"));
        this.searchBox.setMaxLength(24);
        //? if >1.18.2 {
        this.searchBox.setHint(JoinifyTexts.tr("joinify.host.search"));
        //?}
        this.searchBox.setVisible(true);
        this.searchBox.setEditable(true);
        this.addRenderableWidget(this.searchBox);
        this.setInitialFocus(this.searchBox);
    }

    //? if >=1.21.9 {
    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        if (handleKeyPressed(event.key())) {
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean charTyped(net.minecraft.client.input.CharacterEvent event) {
        if (handleCharTyped((char) event.codepoint())) {
            return true;
        }
        return super.charTyped(event);
    }
    //?} else {
    /*@Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (handleKeyPressed(keyCode)) {
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char chr, int modifiers) {
        if (handleCharTyped(chr)) {
            return true;
        }
        return super.charTyped(chr, modifiers);
    }*/
    //?}

    private boolean handleKeyPressed(int keyCode) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            onClose();
            return true;
        }
        if (step == 1 && portFocused) {
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                startHostingAndGoNext();
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_BACKSPACE && hostPort != null && !hostPort.isEmpty()) {
                hostPort = hostPort.substring(0, hostPort.length() - 1);
                return true;
            }
            return false; // let charTyped/other handle
        }
        return false;
    }

    private boolean handleCharTyped(char chr) {
        if (step == 1 && portFocused) {
            if (hostPort == null) hostPort = "";
            if (hostPort.length() < 5 && chr >= '0' && chr <= '9') {
                hostPort += chr;
                return true;
            }
            return true;
        }
        return false;
    }

    //? if >=1.20.1 {
    private void drawPanel(GuiGraphics g, int x, int y, int w, int h) {
    //?} else {
    /*private void drawPanel(PoseStack g, int x, int y, int w, int h) {*/
    //?}
        Draw.fill(g, x, y, x + w, y + h, 0xF0141A20);
        Draw.fill(g, x, y, x + w, y + 1, 0xFF2DD4A8);
        Draw.fill(g, x, y + h - 1, x + w, y + h, 0xFF2DD4A8);
        Draw.fill(g, x, y, x + 1, y + h, 0xFF2DD4A8);
        Draw.fill(g, x + w - 1, y, x + w, y + h, 0xFF2DD4A8);
    }

    //? if >=1.20.1 {
    private void drawBorder(GuiGraphics g, int x, int y, int w, int h, int color) {
    //?} else {
    /*private void drawBorder(PoseStack g, int x, int y, int w, int h, int color) {*/
    //?}
        Draw.fill(g, x, y, x + w, y + 1, color);
        Draw.fill(g, x, y + h - 1, x + w, y + h, color);
        Draw.fill(g, x, y, x + 1, y + h, color);
        Draw.fill(g, x + w - 1, y, x + w, y + h, color);
    }

    //? if >=1.20.1 {
    private void drawButton(GuiGraphics g, int mouseX, int mouseY, int x, int y, int w, int h, Component label, boolean active, boolean textOnly) {
    //?} else {
    /*private void drawButton(PoseStack g, int mouseX, int mouseY, int x, int y, int w, int h, Component label, boolean active, boolean textOnly) {*/
    //?}
        boolean hover = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
        if (!textOnly) {
            int bg = active ? 0xFF1E3A3A : (hover ? 0xFF2C3E4A : 0xFF22303A);
            Draw.fill(g, x, y, x + w, y + h, bg);
            drawBorder(g, x, y, w, h, active ? 0xFF2DD4A8 : 0xFF3A4552);
        } else {
            int tw = this.font.width(label);
            Draw.drawString(g, this.font, label, x + (w - tw) / 2, y + (h - 8) / 2, hover ? 0xFF2DD4A8 : 0xFFE6EDF3, true);
        }
    }

    //? if >=1.20.1 {
    private void drawInput(GuiGraphics g, int x, int y, int w, int h, String value, boolean focused, boolean textOnly) {
    //?} else {
    /*private void drawInput(PoseStack g, int x, int y, int w, int h, String value, boolean focused, boolean textOnly) {*/
    //?}
        int border = focused ? 0xFF2DD4A8 : 0xFF3A4552;
        if (!textOnly) {
            Draw.fill(g, x, y, x + w, y + h, 0xFF0D1117);
            drawBorder(g, x, y, w, h, border);
        } else {
            String shown = value == null ? "" : value;
            if (focused && System.currentTimeMillis() / 500 % 2 == 0) shown = shown + "_";
            Draw.drawString(g, this.font, trim(shown, w - 8), x + 4, y + (h - 8) / 2, 0xFFE6EDF3, true);
        }
    }

    private String trim(String text, int maxWidth) {
        if (text == null) return "";
        if (this.font.width(text) <= maxWidth) return text;
        String ellipsis = "...";
        int ew = this.font.width(ellipsis);
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            String next = out.toString() + text.charAt(i);
            if (this.font.width(next) + ew > maxWidth) break;
            out.append(text.charAt(i));
        }
        return out + ellipsis;
    }

    private boolean isHover(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private int gameModeToIndex(net.minecraft.world.level.GameType type) {
        if (type == null) return 0;
        if (type == net.minecraft.world.level.GameType.CREATIVE) return 1;
        if (type == net.minecraft.world.level.GameType.ADVENTURE) return 2;
        if (type == net.minecraft.world.level.GameType.SPECTATOR) return 3;
        return 0;
    }

    private net.minecraft.world.level.GameType indexToGameMode(int index) {
        return switch (index) {
            case 1 -> net.minecraft.world.level.GameType.CREATIVE;
            case 2 -> net.minecraft.world.level.GameType.ADVENTURE;
            case 3 -> net.minecraft.world.level.GameType.SPECTATOR;
            default -> net.minecraft.world.level.GameType.SURVIVAL;
        };
    }

    private String gameModeKey(int index) {
        return switch (index) {
            case 1 -> "joinify.ui.gamemode.creative";
            case 2 -> "joinify.ui.gamemode.adventure";
            case 3 -> "joinify.ui.gamemode.spectator";
            default -> "joinify.ui.gamemode.survival";
        };
    }

    @Override
    public void onClose() {
        if (this.minecraft != null) {
            this.minecraft.setScreen(this.parent);
        }
    }
}
