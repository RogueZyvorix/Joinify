package com.roguezyvorix.joinify.ui.screen;

import com.roguezyvorix.joinify.ui.JoinifyTexts;
import com.roguezyvorix.joinify.auth.AuthManager;
import com.roguezyvorix.joinify.net.WsTunnelManager;
import com.roguezyvorix.joinify.net.JoinifySocketClient;
import com.roguezyvorix.joinify.ui.model.FriendEntry;
import com.roguezyvorix.joinify.ui.toast.JoinifyToastManager;
//? if >=1.20.1 {
import net.minecraft.client.gui.GuiGraphics;
//?} else {
/*import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.GuiComponent;*/
//?}
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;
import com.roguezyvorix.joinify.ui.render.Draw;
import org.lwjgl.glfw.GLFW;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class JoinifyScreen extends Screen {
    private static final int SIDEBAR_WIDTH = 240;
    private static final int HEADER_HEIGHT = 40;
    private static final int ROW_HEIGHT = 20;
    private static final int BUTTON_HEIGHT = 18;
    private static final int STATUS_HEIGHT = 40;
    private static final int PADDING = 8;

    private static final int COLOR_DIM = 0xAA000000;
    private static final int COLOR_PANEL_BG = 0xF010141A;
    private static final int COLOR_PANEL_BORDER = 0xFF2DD4A8;
    private static final int COLOR_HEADER_BG = 0xFF162028;
    private static final int COLOR_ROW_BG = 0xFF1A232C;
    private static final int COLOR_ROW_HOVER = 0xFF1F2D36;
    private static final int COLOR_ROW_SELECTED = 0xFF243B45;
    private static final int COLOR_TEXT = 0xFFE6EDF3;
    private static final int COLOR_MUTED = 0xFF9AA7B2;
    private static final int COLOR_ACCENT = 0xFF2DD4A8;
    private static final int COLOR_ONLINE = 0xFF4ADE80;
    private static final int COLOR_OFFLINE = 0xFF8B949E;
    private static final int COLOR_ERROR = 0xFFFF6B6B;
    private static final int COLOR_BUTTON_BG = 0xFF22303A;
    private static final int COLOR_BUTTON_HOVER = 0xFF2C3E4A;
    private static final int COLOR_INPUT_BG = 0xFF0D1117;

    private enum Tab {
        FRIENDS,
        PENDING
    }

    private enum Focus {
        NONE,
        ADD_FRIEND,
        CHAT,
        HOST_PORT
    }

    public enum Intent {
        NONE,
        HOST_WORLD
    }

    private final Screen parent;
    private final Intent intent;
    private boolean intentHandled = false;
    private int selectedIndex = -1;
    private String selectedFriendName = "";
    private Tab activeTab = Tab.FRIENDS;
    private Focus focus = Focus.NONE;
    private String statusText = "";
    private boolean statusError = false;
    private boolean addingFriend = false;
    private String addFriendInput = "";
    private String chatInput = "";
    private boolean hostingModal = false;
    private int hostGameModeIndex = 0;
    private boolean hostAllowCheats = false;
    private boolean hostOnlineMode = false;
    private String hostPort = "25565";
    private String lastHistoryRequestedFor = "";
    private boolean historyRequestedAfterAuth = false;

    public JoinifyScreen(Screen parent) {
        this(parent, Intent.NONE);
    }

    public JoinifyScreen(Screen parent, Intent intent) {
        super(JoinifyTexts.tr("joinify.ui.title"));
        this.parent = parent;
        this.intent = intent == null ? Intent.NONE : intent;
        JoinifySocketClient.connectIfNeeded();
    }

    private List<FriendEntry> friends() {
        return JoinifySocketClient.getFriends();
    }

    private List<String> pending() {
        return JoinifySocketClient.getPending();
    }

    private List<JoinifySocketClient.ChatMessage> chatMessages() {
        FriendEntry selected = getSelectedFriend();
        if (selected == null) {
            return new ArrayList<>();
        }
        return JoinifySocketClient.getChat(selected.getName());
    }

    private void requestHistoryIfNeeded() {
        if (!JoinifySocketClient.isAuthenticated()) {
            historyRequestedAfterAuth = false;
            return;
        }
        if (!historyRequestedAfterAuth) {
            historyRequestedAfterAuth = true;
            lastHistoryRequestedFor = "";
        }
        if (selectedFriendName != null && !selectedFriendName.isEmpty()
                && !selectedFriendName.equalsIgnoreCase(lastHistoryRequestedFor)) {
            lastHistoryRequestedFor = selectedFriendName;
            JoinifySocketClient.sendGetChatHistory(selectedFriendName);
        }
    }

    private boolean isFullScreenMode() {
        // Always full-screen (both from Title Screen and in-world) for better chat UX.
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private int panelLeft() {
        return isFullScreenMode() ? 0 : this.width - SIDEBAR_WIDTH;
    }

    @Override
    //? if >=1.20.1 {
    public void render(GuiGraphics context, int mouseX, int mouseY, float delta) {
    //?} else {
    /*public void render(PoseStack context, int mouseX, int mouseY, float delta) {*/
    //?}
        syncSelection();
        requestHistoryIfNeeded();
        if (!intentHandled) {
            intentHandled = true;
            if (intent == Intent.HOST_WORLD) {
                openHostModal();
            }
        }
        if (isFullScreenMode()) {
            renderFullScreen(context, mouseX, mouseY);
        } else {
            renderSidebar(context, mouseX, mouseY);
        }
    }

    private void syncSelection() {
        List<FriendEntry> friends = friends();
        if (selectedFriendName == null || selectedFriendName.isEmpty()) {
            selectedIndex = -1;
            return;
        }
        selectedIndex = -1;
        for (int i = 0; i < friends.size(); i++) {
            if (friends.get(i).getName().equalsIgnoreCase(selectedFriendName)) {
                selectedIndex = i;
                selectedFriendName = friends.get(i).getName();
                return;
            }
        }
    }

    //? if >=1.20.1 {
    private void renderSidebar(GuiGraphics context, int mouseX, int mouseY) {
    //?} else {
    /*private void renderSidebar(PoseStack context, int mouseX, int mouseY) {*/
    //?}
        Draw.fill(context, 0, 0, this.width, this.height, 0x88000000);

        int left = panelLeft();
        int right = this.width;
        int top = 0;
        int bottom = this.height;

        Draw.fill(context, left, top, right, bottom, COLOR_PANEL_BG);
        Draw.fill(context, left, top, left + 1, bottom, COLOR_PANEL_BORDER);

        drawHeader(context, mouseX, mouseY, left, top, right);

        int listTop = top + HEADER_HEIGHT + PADDING;
        Draw.drawString(context, this.font, JoinifyTexts.tr("joinify.ui.friends"), left + PADDING, listTop, COLOR_MUTED, true);

        int rowY = listTop + 12;
        int buttonsY2 = bottom - STATUS_HEIGHT - PADDING - 18;
        int buttonsY1 = buttonsY2 - 22;
        int listBottom = buttonsY1 - 4;
        renderFriendList(context, mouseX, mouseY, left, right, rowY, listBottom);

        int halfW = (SIDEBAR_WIDTH - PADDING * 2 - 6) / 2;
        drawButton(context, mouseX, mouseY, left + PADDING, buttonsY1, halfW, BUTTON_HEIGHT, JoinifyTexts.tr("joinify.ui.add_friend"));
        drawButton(context, mouseX, mouseY, left + PADDING + halfW + 6, buttonsY1, halfW, BUTTON_HEIGHT, JoinifyTexts.tr("joinify.ui.refresh"));
        drawButton(context, mouseX, mouseY, left + PADDING, buttonsY2, halfW, BUTTON_HEIGHT, JoinifyTexts.tr("joinify.ui.join"));
        drawButton(context, mouseX, mouseY, left + PADDING + halfW + 6, buttonsY2, halfW, BUTTON_HEIGHT, shouldShowHostButton() ? JoinifyTexts.tr("joinify.ui.host_world") : JoinifyTexts.tr("joinify.ui.invite"));

        drawStatusBar(context, left, right, bottom, mouseX, mouseY);
        renderAddFriendModal(context, mouseX, mouseY);
        renderHostWorldModal(context, mouseX, mouseY);
    }

    //? if >=1.20.1 {
    private void renderFullScreen(GuiGraphics context, int mouseX, int mouseY) {
    //?} else {
    /*private void renderFullScreen(PoseStack context, int mouseX, int mouseY) {*/
    //?}
        Draw.fill(context, 0, 0, this.width, this.height, COLOR_DIM);

        int margin = 12;
        int left = margin;
        int right = this.width - margin;
        int top = margin;
        int bottom = this.height - margin;

        Draw.fill(context, left, top, right, bottom, 0xEE101418);
        Draw.fill(context, left, top, right, top + 1, COLOR_PANEL_BORDER);
        Draw.fill(context, left, bottom - 1, right, bottom, COLOR_PANEL_BORDER);
        Draw.fill(context, left, top, left + 1, bottom, COLOR_PANEL_BORDER);
        Draw.fill(context, right - 1, top, right, bottom, COLOR_PANEL_BORDER);

        drawHeader(context, mouseX, mouseY, left, top, right);

        int contentTop = top + HEADER_HEIGHT + PADDING;
        int contentBottom = bottom - STATUS_HEIGHT - PADDING;
        int leftColLeft = left + PADDING;
        boolean hasSelection = getSelectedFriend() != null;

        if (hasSelection) {
            int leftColW = 260;
            int leftColRight = leftColLeft + leftColW;
            int rightColLeft = leftColRight + 10;
            int rightColRight = right - PADDING;

            Draw.fill(context, leftColRight + 4, contentTop - 2, leftColRight + 5, contentBottom, 0xFF2A3440);

            renderLeftColumn(context, mouseX, mouseY, leftColLeft, leftColRight, contentTop, contentBottom);
            renderChatColumn(context, mouseX, mouseY, rightColLeft, rightColRight, contentTop, contentBottom);
        } else {
            // No friend selected: hide chat panel/input/send and expand friends panel.
            if (focus == Focus.CHAT) {
                focus = Focus.NONE;
            }
            renderLeftColumn(context, mouseX, mouseY, leftColLeft, right - PADDING, contentTop, contentBottom);
        }

        drawStatusBar(context, left, right, bottom, mouseX, mouseY);
        renderAddFriendModal(context, mouseX, mouseY);
        renderHostWorldModal(context, mouseX, mouseY);
    }

    //? if >=1.20.1 {
    private void drawHeader(GuiGraphics context, int mouseX, int mouseY, int left, int top, int right) {
    //?} else {
    /*private void drawHeader(PoseStack context, int mouseX, int mouseY, int left, int top, int right) {*/
    //?}
        Draw.fill(context, left, top, right, top + HEADER_HEIGHT, COLOR_HEADER_BG);
        Draw.fill(context, left, top + HEADER_HEIGHT - 1, right, top + HEADER_HEIGHT, COLOR_PANEL_BORDER);
        Draw.drawString(context, this.font, JoinifyTexts.tr("joinify.ui.title"), left + PADDING, top + 6, COLOR_ACCENT, true);

        int closeX = right - PADDING - 12;
        int closeY = top + 6;
        boolean closeHover = isHovering(mouseX, mouseY, closeX - 2, closeY - 2, 14, 14);
        Draw.drawString(context, this.font, "X", closeX, closeY, closeHover ? COLOR_ERROR : COLOR_TEXT, true);

        if (AuthManager.getStatus() == AuthManager.Status.OFFLINE_UNVERIFIED) {
            int btnW = 66;
            int btnH = 14;
            int btnX = closeX - 6 - btnW;
            int btnY = top + 4;
            drawSmallButton(context, mouseX, mouseY, btnX, btnY, btnW, btnH, JoinifyTexts.tr("joinify.ui.login"));
        }

        Component account = JoinifyTexts.tr("joinify.ui.account", AuthManager.getUsername(), AuthManager.getStatusLabel());
        int maxAccountW = (right - left) - PADDING * 2;
        Draw.drawString(context, this.font, trimToWidth(account, Math.max(40, maxAccountW)), left + PADDING, top + 24, authColor(), true);
    }

    private int authColor() {
        return switch (AuthManager.getStatus()) {
            case AUTHENTICATED -> 0xFF4ADE80;
            case CHECKING -> 0xFFFFD166;
            case OFFLINE_UNVERIFIED -> 0xFFFFD166;
        };
    }

    private boolean handleLoginButtonClick(int mx, int my, int right, int top) {
        if (AuthManager.getStatus() != AuthManager.Status.OFFLINE_UNVERIFIED) {
            return false;
        }
        int closeX = right - PADDING - 12;
        int btnW = 66;
        int btnH = 14;
        int btnX = closeX - 6 - btnW;
        int btnY = top + 4;
        if (isHovering(mx, my, btnX, btnY, btnW, btnH)) {
            AuthManager.verifyAsync();
            setStatus(JoinifyTexts.tr("joinify.status.login_hint").getString(), false);
            return true;
        }
        return false;
    }

    //? if >=1.20.1 {
    private void renderLeftColumn(GuiGraphics context, int mouseX, int mouseY, int left, int right, int top, int bottom) {
    //?} else {
    /*private void renderLeftColumn(PoseStack context, int mouseX, int mouseY, int left, int right, int top, int bottom) {*/
    //?}
        int tabW = (right - left - 6) / 2;
        drawTab(context, mouseX, mouseY, left, top, tabW, BUTTON_HEIGHT, JoinifyTexts.tr("joinify.ui.friends"), activeTab == Tab.FRIENDS);
        drawTab(context, mouseX, mouseY, left + tabW + 6, top, tabW, BUTTON_HEIGHT, JoinifyTexts.tr("joinify.ui.pending"), activeTab == Tab.PENDING);

        int listTop = top + BUTTON_HEIGHT + 10;
        int listBottom = bottom - 22;

        if (activeTab == Tab.FRIENDS) {
            Draw.drawString(context, this.font, JoinifyTexts.tr("joinify.ui.friends"), left, listTop - 10, COLOR_MUTED, true);
            renderFriendList(context, mouseX, mouseY, left - PADDING, right + PADDING, listTop, listBottom);
        } else {
            Draw.drawString(context, this.font, JoinifyTexts.tr("joinify.ui.pending_incoming"), left, listTop - 10, COLOR_MUTED, true);
            renderPendingList(context, mouseX, mouseY, left, right, listTop, listBottom);
        }

        int addBtnY = bottom - 18;
        int totalW = (right - left);
        int gap = 6;
        int btnW = (totalW - gap) / 2;
        drawButton(context, mouseX, mouseY, left, addBtnY, btnW, BUTTON_HEIGHT, JoinifyTexts.tr("joinify.ui.add_friend"));
        drawButton(context, mouseX, mouseY, left + btnW + gap, addBtnY, totalW - btnW - gap, BUTTON_HEIGHT, JoinifyTexts.tr("joinify.ui.refresh"));
    }

    //? if >=1.20.1 {
    private void renderPendingList(GuiGraphics context, int mouseX, int mouseY, int left, int right, int rowY, int listBottom) {
    //?} else {
    /*private void renderPendingList(PoseStack context, int mouseX, int mouseY, int left, int right, int rowY, int listBottom) {*/
    //?}
        List<String> pending = pending();
        if (pending.isEmpty()) {
            Draw.drawString(context, this.font, JoinifyTexts.tr("joinify.ui.no_pending"), left, rowY + 4, COLOR_MUTED, true);
            return;
        }
        for (int i = 0; i < pending.size(); i++) {
            int y = rowY + i * (ROW_HEIGHT + 4);
            if (y + ROW_HEIGHT > listBottom) {
                break;
            }
            String name = pending.get(i);
            boolean hover = isHovering(mouseX, mouseY, left, y, right - left, ROW_HEIGHT + 2);
            Draw.fill(context, left, y, right, y + ROW_HEIGHT + 2, hover ? COLOR_ROW_HOVER : COLOR_ROW_BG);
            Draw.drawString(context, this.font, name, left + 6, y + 6, COLOR_TEXT, true);

            int declineW = 50;
            int acceptW = 46;
            int declineX = right - declineW - 2;
            int acceptX = declineX - acceptW - 4;
            drawSmallButton(context, mouseX, mouseY, acceptX, y + 2, acceptW, 16, JoinifyTexts.tr("joinify.ui.accept"));
            drawSmallButton(context, mouseX, mouseY, declineX, y + 2, declineW, 16, JoinifyTexts.tr("joinify.ui.decline"));
        }
    }

    //? if >=1.20.1 {
    private void renderChatColumn(GuiGraphics context, int mouseX, int mouseY, int left, int right, int top, int bottom) {
    //?} else {
    /*private void renderChatColumn(PoseStack context, int mouseX, int mouseY, int left, int right, int top, int bottom) {*/
    //?}
        FriendEntry selected = getSelectedFriend();
        Component title = selected == null ? JoinifyTexts.tr("joinify.ui.chat") : JoinifyTexts.tr("joinify.ui.chat.with", selected.getName());
        Draw.drawString(context, this.font, title, left, top, COLOR_MUTED, true);

        int chatTop = top + 12;
        int inputY = bottom - 20;
        int chatBottom = inputY - 8;

        Draw.fill(context, left, chatTop, right, chatBottom, 0xFF0D1117);
        Draw.fill(context, left, chatTop, right, chatTop + 1, 0xFF2A3440);
        Draw.fill(context, left, chatBottom - 1, right, chatBottom, 0xFF2A3440);
        Draw.fill(context, left, chatTop, left + 1, chatBottom, 0xFF2A3440);
        Draw.fill(context, right - 1, chatTop, right, chatBottom, 0xFF2A3440);

        if (selected == null) {
            Draw.drawString(context, this.font, JoinifyTexts.tr("joinify.ui.chat.select_friend"), left + 8, chatTop + 10, COLOR_MUTED, true);
        } else {
            List<JoinifySocketClient.ChatMessage> messages = chatMessages();
            if (messages.isEmpty()) {
                Draw.drawString(context, this.font, JoinifyTexts.tr("joinify.ui.chat.no_messages"), left + 8, chatTop + 10, COLOR_MUTED, true);
            } else {
                renderChatBubbles(context, left, right, chatTop, chatBottom, messages);
            }
        }

        int sendW = 50;
        int inputW = (right - left) - sendW - 6;
        drawInputBox(context, left, inputY, inputW, 18, chatInput, focus == Focus.CHAT);
        drawButton(context, mouseX, mouseY, left + inputW + 6, inputY, sendW, 18, JoinifyTexts.tr("joinify.ui.send"));
    }

    //? if >=1.20.1 {
    private void renderChatBubbles(GuiGraphics context, int left, int right, int chatTop, int chatBottom, List<JoinifySocketClient.ChatMessage> messages) {
    //?} else {
    /*private void renderChatBubbles(PoseStack context, int left, int right, int chatTop, int chatBottom, List<JoinifySocketClient.ChatMessage> messages) {*/
    //?}
        String myName = AuthManager.getUsername();
        int panelW = right - left;
        int bubbleMaxW = Math.max(80, Math.min((int) (panelW * 0.70f), panelW - 16));
        int innerPadX = 6;
        int innerPadY = 4;
        int lineH = this.font.lineHeight;
        int bubbleGap = 4;
        int availableH = (chatBottom - 8) - (chatTop + 8);

        class Bubble {
            final boolean own;
            final List<String> lines;
            final int textW;
            final int h;
            Bubble(boolean own, List<String> lines, int textW, int h) {
                this.own = own;
                this.lines = lines;
                this.textW = textW;
                this.h = h;
            }
        }

        List<Bubble> bubbles = new ArrayList<>();
        int totalH = 0;
        for (int i = 0; i < messages.size(); i++) {
            JoinifySocketClient.ChatMessage msg = messages.get(i);
            boolean own = myName != null && msg.from != null && myName.equalsIgnoreCase(msg.from);
            List<String> lines = wrapText(msg.text == null ? "" : msg.text, bubbleMaxW - innerPadX * 2);
            int textW = 0;
            for (String line : lines) {
                int w = this.font.width(line);
                if (w > textW) textW = w;
            }
            int h = lines.size() * lineH + innerPadY * 2;
            bubbles.add(new Bubble(own, lines, textW, h));
            totalH += h + bubbleGap;
        }

        // Show the latest messages that fit
        int start = 0;
        int usedH = totalH;
        while (start < bubbles.size() - 1 && usedH > availableH) {
            usedH -= bubbles.get(start).h + bubbleGap;
            start++;
        }

        int y = chatTop + 8;
        for (int i = start; i < bubbles.size(); i++) {
            Bubble b = bubbles.get(i);
            if (y + b.h > chatBottom - 4) {
                break;
            }
            int bubbleW = Math.min(bubbleMaxW, b.textW + innerPadX * 2);
            int bubbleX = b.own ? (right - 8 - bubbleW) : (left + 8);
            int bubbleY = y;

            int bg = b.own ? 0xFF143D33 : 0xFF1C232E;
            int border = b.own ? 0xFF23866B : 0xFF334155;
            int textColor = b.own ? 0xFFD7FFF1 : COLOR_TEXT;

            Draw.fill(context, bubbleX, bubbleY, bubbleX + bubbleW, bubbleY + b.h, bg);
            Draw.fill(context, bubbleX, bubbleY, bubbleX + bubbleW, bubbleY + 1, border);
            Draw.fill(context, bubbleX, bubbleY + b.h - 1, bubbleX + bubbleW, bubbleY + b.h, border);
            Draw.fill(context, bubbleX, bubbleY, bubbleX + 1, bubbleY + b.h, border);
            Draw.fill(context, bubbleX + bubbleW - 1, bubbleY, bubbleX + bubbleW, bubbleY + b.h, border);

            int textY = bubbleY + innerPadY;
            for (String line : b.lines) {
                Draw.drawString(context, this.font, line, bubbleX + innerPadX, textY, textColor, true);
                textY += lineH;
            }

            y += b.h + bubbleGap;
        }
    }

    //? if >=1.20.1 {
    private void renderFriendList(GuiGraphics context, int mouseX, int mouseY, int left, int right, int rowY, int listBottom) {
    //?} else {
    /*private void renderFriendList(PoseStack context, int mouseX, int mouseY, int left, int right, int rowY, int listBottom) {*/
    //?}
        List<FriendEntry> friends = friends();
        if (friends.isEmpty()) {
            Draw.drawString(context, this.font, JoinifyTexts.tr("joinify.ui.no_friends"), left + PADDING, rowY + 4, COLOR_MUTED, true);
            return;
        }
        for (int i = 0; i < friends.size(); i++) {
            int y = rowY + i * ROW_HEIGHT;
            if (y + ROW_HEIGHT > listBottom) {
                break;
            }
            FriendEntry friend = friends.get(i);
            boolean selected = i == selectedIndex;
            boolean hover = isHovering(mouseX, mouseY, left + PADDING, y, (right - left) - PADDING * 2, ROW_HEIGHT - 2);
            int rowColor = selected ? COLOR_ROW_SELECTED : (hover ? COLOR_ROW_HOVER : COLOR_ROW_BG);
            Draw.fill(context, left + PADDING, y, right - PADDING, y + ROW_HEIGHT - 2, rowColor);
            if (selected) {
                Draw.fill(context, left + PADDING, y, left + PADDING + 2, y + ROW_HEIGHT - 2, COLOR_ACCENT);
            }

            int dotColor = friend.isOnline() ? COLOR_ONLINE : COLOR_OFFLINE;
            Draw.fill(context, left + PADDING + 6, y + 6, left + PADDING + 10, y + 10, dotColor);
            Draw.drawString(context, this.font, friend.getName(), left + PADDING + 16, y + 5, COLOR_TEXT, true);

            Component state = friend.isOnline() ? JoinifyTexts.tr("joinify.ui.online") : JoinifyTexts.tr("joinify.ui.offline");
            int stateWidth = this.font.width(state);
            Draw.drawString(context, this.font, state, right - PADDING - stateWidth - 4, y + 5, friend.isOnline() ? COLOR_ONLINE : COLOR_OFFLINE, true);
        }
    }

    //? if >=1.20.1 {
    private void renderAddFriendModal(GuiGraphics context, int mouseX, int mouseY) {
    //?} else {
    /*private void renderAddFriendModal(PoseStack context, int mouseX, int mouseY) {*/
    //?}
        if (!addingFriend) {
            return;
        }
        Draw.fill(context, 0, 0, this.width, this.height, 0xB0000000);

        int modalW = 280;
        int modalH = 118;
        int x = (this.width - modalW) / 2;
        int y = (this.height - modalH) / 2;
        int x2 = x + modalW;
        int y2 = y + modalH;

        Draw.fill(context, x, y, x2, y2, 0xF0141A20);
        Draw.fill(context, x, y, x2, y + 1, COLOR_PANEL_BORDER);
        Draw.fill(context, x, y2 - 1, x2, y2, COLOR_PANEL_BORDER);
        Draw.fill(context, x, y, x + 1, y2, COLOR_PANEL_BORDER);
        Draw.fill(context, x2 - 1, y, x2, y2, COLOR_PANEL_BORDER);

        Draw.drawString(context, this.font, JoinifyTexts.tr("joinify.ui.add_friend.title"), x + PADDING, y + 10, COLOR_ACCENT, true);
        Draw.drawString(context, this.font, JoinifyTexts.tr("joinify.ui.add_friend.prompt"), x + PADDING, y + 30, COLOR_MUTED, true);

        int inputX = x + PADDING;
        int inputY = y + 44;
        int inputW = modalW - PADDING * 2;
        drawInputBox(context, inputX, inputY, inputW, 18, addFriendInput, focus == Focus.ADD_FRIEND);

        int btnY = y + 78;
        int sendW = 96;
        int cancelW = 70;
        drawButton(context, mouseX, mouseY, x + PADDING, btnY, sendW, BUTTON_HEIGHT, JoinifyTexts.tr("joinify.ui.send_request"));
        drawButton(context, mouseX, mouseY, x + PADDING + sendW + 8, btnY, cancelW, BUTTON_HEIGHT, JoinifyTexts.tr("joinify.ui.cancel"));
    }

    //? if >=1.20.1 {
    private void renderHostWorldModal(GuiGraphics context, int mouseX, int mouseY) {
    //?} else {
    /*private void renderHostWorldModal(PoseStack context, int mouseX, int mouseY) {*/
    //?}
        if (!hostingModal) {
            return;
        }
        Draw.fill(context, 0, 0, this.width, this.height, 0xB0000000);

        int modalW = 300;
        int modalH = 190;
        int x = (this.width - modalW) / 2;
        int y = (this.height - modalH) / 2;
        int x2 = x + modalW;
        int y2 = y + modalH;

        Draw.fill(context, x, y, x2, y2, 0xF0141A20);
        Draw.fill(context, x, y, x2, y + 1, COLOR_PANEL_BORDER);
        Draw.fill(context, x, y2 - 1, x2, y2, COLOR_PANEL_BORDER);
        Draw.fill(context, x, y, x + 1, y2, COLOR_PANEL_BORDER);
        Draw.fill(context, x2 - 1, y, x2, y2, COLOR_PANEL_BORDER);

        Draw.drawString(context, this.font, JoinifyTexts.tr("joinify.ui.host_world.title"), x + PADDING, y + 10, COLOR_ACCENT, true);

        int rowY = y + 30;
        int labelX = x + PADDING;
        int valueX = x + 130;

        Draw.drawString(context, this.font, JoinifyTexts.tr("joinify.ui.host_world.game_mode"), labelX, rowY + 5, COLOR_MUTED, true);
        drawButton(context, mouseX, mouseY, valueX, rowY, 150, 18, JoinifyTexts.tr(gameModeKey(hostGameModeIndex)));

        rowY += 26;
        Draw.drawString(context, this.font, JoinifyTexts.tr("joinify.ui.host_world.allow_cheats"), labelX, rowY + 5, COLOR_MUTED, true);
        drawButton(context, mouseX, mouseY, valueX, rowY, 150, 18, hostAllowCheats ? JoinifyTexts.tr("joinify.ui.on") : JoinifyTexts.tr("joinify.ui.off"));

        rowY += 26;
        Draw.drawString(context, this.font, JoinifyTexts.tr("joinify.ui.host_world.online_mode"), labelX, rowY + 5, COLOR_MUTED, true);
        drawButton(context, mouseX, mouseY, valueX, rowY, 150, 18, hostOnlineMode ? JoinifyTexts.tr("joinify.ui.online_mode.premium") : JoinifyTexts.tr("joinify.ui.online_mode.offline"));

        rowY += 26;
        Draw.drawString(context, this.font, JoinifyTexts.tr("joinify.ui.host_world.port"), labelX, rowY + 5, COLOR_MUTED, true);
        drawInputBox(context, valueX, rowY, 150, 18, hostPort, focus == Focus.HOST_PORT);

        int btnY = y + modalH - 28;
        drawButton(context, mouseX, mouseY, x + PADDING, btnY, 110, BUTTON_HEIGHT, JoinifyTexts.tr("joinify.ui.start_hosting"));
        drawButton(context, mouseX, mouseY, x + PADDING + 118, btnY, 70, BUTTON_HEIGHT, JoinifyTexts.tr("joinify.ui.cancel"));
    }

    //? if >=1.20.1 {
    private void drawInputBox(GuiGraphics context, int x, int y, int w, int h, String value, boolean focused) {
    //?} else {
    /*private void drawInputBox(PoseStack context, int x, int y, int w, int h, String value, boolean focused) {*/
    //?}
        int border = focused ? COLOR_ACCENT : 0xFF3A4552;
        Draw.fill(context, x, y, x + w, y + h, COLOR_INPUT_BG);
        Draw.fill(context, x, y, x + w, y + 1, border);
        Draw.fill(context, x, y + h - 1, x + w, y + h, border);
        Draw.fill(context, x, y, x + 1, y + h, border);
        Draw.fill(context, x + w - 1, y, x + w, y + h, border);
        String shown = value;
        if (focused && System.currentTimeMillis() / 500 % 2 == 0) {
            shown = shown + "_";
        }
        Draw.drawString(context, this.font, trimToWidth(shown, w - 8), x + 4, y + (h - 8) / 2, COLOR_TEXT, true);
    }

    //? if >=1.20.1 {
    private void drawButton(GuiGraphics context, int mouseX, int mouseY, int x, int y, int w, int h, Component label) {
    //?} else {
    /*private void drawButton(PoseStack context, int mouseX, int mouseY, int x, int y, int w, int h, Component label) {*/
    //?}
        boolean hover = isHovering(mouseX, mouseY, x, y, w, h);
        Draw.fill(context, x, y, x + w, y + h, hover ? COLOR_BUTTON_HOVER : COLOR_BUTTON_BG);
        Draw.fill(context, x, y, x + w, y + 1, COLOR_PANEL_BORDER);
        Draw.fill(context, x, y + h - 1, x + w, y + h, COLOR_PANEL_BORDER);
        Draw.fill(context, x, y, x + 1, y + h, COLOR_PANEL_BORDER);
        Draw.fill(context, x + w - 1, y, x + w, y + h, COLOR_PANEL_BORDER);
        int textW = this.font.width(label);
        int tx = x + (w - textW) / 2;
        int ty = y + (h - 8) / 2;
        Draw.drawString(context, this.font, label, tx, ty, hover ? COLOR_ACCENT : COLOR_TEXT, true);
    }

    //? if >=1.20.1 {
    private void drawSmallButton(GuiGraphics context, int mouseX, int mouseY, int x, int y, int w, int h, Component label) {
    //?} else {
    /*private void drawSmallButton(PoseStack context, int mouseX, int mouseY, int x, int y, int w, int h, Component label) {*/
    //?}
        boolean hover = isHovering(mouseX, mouseY, x, y, w, h);
        int bg = hover ? COLOR_BUTTON_HOVER : 0xFF1C2730;
        Draw.fill(context, x, y, x + w, y + h, bg);
        Draw.fill(context, x, y, x + w, y + 1, COLOR_PANEL_BORDER);
        Draw.fill(context, x, y + h - 1, x + w, y + h, COLOR_PANEL_BORDER);
        Draw.fill(context, x, y, x + 1, y + h, COLOR_PANEL_BORDER);
        Draw.fill(context, x + w - 1, y, x + w, y + h, COLOR_PANEL_BORDER);
        int textW = this.font.width(label);
        Draw.drawString(context, this.font, label, x + (w - textW) / 2, y + (h - 8) / 2, hover ? COLOR_ACCENT : COLOR_TEXT, true);
    }

    //? if >=1.20.1 {
    private void drawTab(GuiGraphics context, int mouseX, int mouseY, int x, int y, int w, int h, Component label, boolean active) {
    //?} else {
    /*private void drawTab(PoseStack context, int mouseX, int mouseY, int x, int y, int w, int h, Component label, boolean active) {*/
    //?}
        boolean hover = isHovering(mouseX, mouseY, x, y, w, h);
        int bg = active ? 0xFF1E3A3A : (hover ? COLOR_BUTTON_HOVER : COLOR_BUTTON_BG);
        Draw.fill(context, x, y, x + w, y + h, bg);
        Draw.fill(context, x, y, x + w, y + 1, active ? COLOR_ACCENT : 0xFF3A4552);
        Draw.fill(context, x, y + h - 1, x + w, y + h, active ? COLOR_ACCENT : 0xFF3A4552);
        Draw.fill(context, x, y, x + 1, y + h, active ? COLOR_ACCENT : 0xFF3A4552);
        Draw.fill(context, x + w - 1, y, x + w, y + h, active ? COLOR_ACCENT : 0xFF3A4552);
        int textW = this.font.width(label);
        Draw.drawString(context, this.font, label, x + (w - textW) / 2, y + (h - 8) / 2, active ? COLOR_ACCENT : COLOR_TEXT, true);
    }

    //? if >=1.20.1 {
    private void drawStatusBar(GuiGraphics context, int left, int right, int bottom, int mouseX, int mouseY) {
    //?} else {
    /*private void drawStatusBar(PoseStack context, int left, int right, int bottom, int mouseX, int mouseY) {*/
    //?}
        int statusTop = bottom - STATUS_HEIGHT;
        Draw.fill(context, left, statusTop, right, statusTop + 1, 0xFF2A3440);
        Draw.fill(context, left, statusTop, right, bottom, 0xFF12181E);

        Component line1 = JoinifyTexts.tr("joinify.ui.status", currentStatusLine());
        int line1Color = statusError ? COLOR_ERROR : COLOR_TEXT;
        Draw.drawString(context, this.font, trimToWidth(line1, (right - left) - PADDING * 2), left + PADDING, statusTop + 6, line1Color, true);

        JoinifySocketClient.InviteNotification invite = JoinifySocketClient.getLastInvite();
        if (invite != null) {
            Component inviteText = JoinifyTexts.tr("joinify.ui.invite_from", invite.fromUsername);
            int btnW = 54;
            int btnX = right - PADDING - btnW;
            int btnY = statusTop + 20;
            drawSmallButton(context, mouseX, mouseY, btnX, btnY, btnW, 14, JoinifyTexts.tr("joinify.ui.join"));
            Draw.drawString(context, this.font, trimToWidth(inviteText, (right - left) - PADDING * 3 - btnW), left + PADDING, statusTop + 24, 0xFF7DD3FC, true);
        } else {
            Component serverLine;
            int serverColor;
            if (JoinifySocketClient.isConnected()) {
                serverLine = JoinifyTexts.tr("joinify.ui.server_online");
                serverColor = 0xFF55FF55;
            } else if (JoinifySocketClient.isConnecting()) {
                serverLine = JoinifyTexts.tr("joinify.ui.server_connecting");
                serverColor = 0xFFFFFF55;
            } else {
                serverLine = JoinifyTexts.tr("joinify.ui.server_offline");
                serverColor = 0xFFFF5555;
            }
            Draw.drawString(context, this.font, trimToWidth(serverLine, (right - left) - PADDING * 2), left + PADDING, statusTop + 24, serverColor, true);
        }
    }

    private String currentStatusLine() {
        if (statusText != null && !statusText.isEmpty()) {
            return statusText;
        }
        return JoinifySocketClient.getStatusMessage();
    }

    private boolean isHovering(int mouseX, int mouseY, int x, int y, int w, int h) {
        return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
    }

    private String trimToWidth(String text, int maxWidth) {
        if (maxWidth <= 0) {
            return "";
        }
        if (this.font.width(text) <= maxWidth) {
            return text;
        }
        String ellipsis = "...";
        int ellipsisWidth = this.font.width(ellipsis);
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            String next = out.toString() + text.charAt(i);
            if (this.font.width(next) + ellipsisWidth > maxWidth) {
                break;
            }
            out.append(text.charAt(i));
        }
        return out + ellipsis;
    }

    private Component trimToWidth(Component text, int maxWidth) {
        return JoinifyTexts.literal(trimToWidth(text.getString(), maxWidth));
    }

    private List<String> wrapText(String text, int maxWidth) {
        List<String> lines = new ArrayList<>();
        if (text == null || text.isEmpty()) {
            lines.add("");
            return lines;
        }
        if (maxWidth <= 8) {
            lines.add(text);
            return lines;
        }
        String[] words = text.split(" ", -1);
        StringBuilder current = new StringBuilder();
        for (String word : words) {
            String candidate = current.length() == 0 ? word : current + " " + word;
            if (this.font.width(candidate) <= maxWidth) {
                current.setLength(0);
                current.append(candidate);
                continue;
            }

            if (current.length() > 0) {
                lines.add(current.toString());
                current.setLength(0);
            }

            String remaining = word;
            while (!remaining.isEmpty() && this.font.width(remaining) > maxWidth) {
                int cut = 1;
                while (cut < remaining.length() && this.font.width(remaining.substring(0, cut + 1)) <= maxWidth) {
                    cut++;
                }
                lines.add(remaining.substring(0, cut));
                remaining = remaining.substring(cut);
            }
            if (!remaining.isEmpty()) {
                current.append(remaining);
            }
        }
        if (current.length() > 0 || lines.isEmpty()) {
            lines.add(current.toString());
        }
        return lines;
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
        if (button != 0) {
            return false;
        }
        int mx = (int) mouseX;
        int my = (int) mouseY;
        if (isFullScreenMode()) {
            return handleFullScreenClick(mx, my);
        }
        return handleSidebarClick(mx, my);
    }

    private boolean handleSidebarClick(int mx, int my) {
        int left = panelLeft();
        int right = this.width;
        int bottom = this.height;
        int top = 0;

        int closeX = right - PADDING - 12;
        int closeY = top + 6;
        if (isHovering(mx, my, closeX - 2, closeY - 2, 14, 14)) {
            this.onClose();
            return true;
        }
        if (handleLoginButtonClick(mx, my, right, top)) {
            return true;
        }
        if (handleInviteJoinClick(mx, my, left, right, bottom)) {
            return true;
        }

        if (addingFriend) {
            return handleAddFriendModalClick(mx, my);
        }
        if (hostingModal) {
            return handleHostModalClick(mx, my);
        }

        int listTop = HEADER_HEIGHT + PADDING;
        int rowY = listTop + 12;
        int buttonsY2 = bottom - STATUS_HEIGHT - PADDING - 18;
        int buttonsY1 = buttonsY2 - 22;
        int listBottom = buttonsY1 - 4;
        if (handleFriendListClick(mx, my, left, right, rowY, listBottom)) {
            return true;
        }

        int halfW = (SIDEBAR_WIDTH - PADDING * 2 - 6) / 2;
        if (isHovering(mx, my, left + PADDING, buttonsY1, halfW, BUTTON_HEIGHT)) {
            toggleAddFriend();
            return true;
        }
        if (isHovering(mx, my, left + PADDING + halfW + 6, buttonsY1, halfW, BUTTON_HEIGHT)) {
            refreshData();
            return true;
        }
        if (isHovering(mx, my, left + PADDING, buttonsY2, halfW, BUTTON_HEIGHT)) {
            handleJoin();
            return true;
        }
        if (isHovering(mx, my, left + PADDING + halfW + 6, buttonsY2, halfW, BUTTON_HEIGHT)) {
            if (shouldShowHostButton()) {
                openHostModal();
            } else {
                handleInvite();
            }
            return true;
        }

        return false;
    }

    private boolean handleFullScreenClick(int mx, int my) {
        int margin = 12;
        int left = margin;
        int right = this.width - margin;
        int top = margin;
        int bottom = this.height - margin;

        int closeX = right - PADDING - 12;
        int closeY = top + 6;
        if (isHovering(mx, my, closeX - 2, closeY - 2, 14, 14)) {
            this.onClose();
            return true;
        }
        if (handleLoginButtonClick(mx, my, right, top)) {
            return true;
        }
        if (handleInviteJoinClick(mx, my, left, right, bottom)) {
            return true;
        }

        int contentTop = top + HEADER_HEIGHT + PADDING;
        int contentBottom = bottom - STATUS_HEIGHT - PADDING;
        int leftColLeft = left + PADDING;
        boolean hasSelection = getSelectedFriend() != null;
        int leftColRight = hasSelection ? (leftColLeft + 260) : (right - PADDING);

        int tabW = (leftColRight - leftColLeft - 6) / 2;
        if (isHovering(mx, my, leftColLeft, contentTop, tabW, BUTTON_HEIGHT)) {
            activeTab = Tab.FRIENDS;
            setStatus(JoinifyTexts.tr("joinify.status.tab.friends").getString(), false);
            return true;
        }
        if (isHovering(mx, my, leftColLeft + tabW + 6, contentTop, tabW, BUTTON_HEIGHT)) {
            activeTab = Tab.PENDING;
            setStatus(JoinifyTexts.tr("joinify.status.tab.pending").getString(), false);
            return true;
        }

        if (addingFriend) {
            return handleAddFriendModalClick(mx, my);
        }
        if (hostingModal) {
            return handleHostModalClick(mx, my);
        }

        int listTop = contentTop + BUTTON_HEIGHT + 10;
        int listBottom = contentBottom - 22;

        if (activeTab == Tab.FRIENDS) {
            if (handleFriendListClick(mx, my, leftColLeft - PADDING, leftColRight + PADDING, listTop, listBottom)) {
                focus = Focus.NONE;
                return true;
            }
        } else {
            if (handlePendingListClick(mx, my, leftColLeft, leftColRight, listTop, listBottom)) {
                return true;
            }
        }

        int addBtnY = contentBottom - 18;
        int totalW = (leftColRight - leftColLeft);
        int gap = 6;
        int btnW = (totalW - gap) / 2;
        if (isHovering(mx, my, leftColLeft, addBtnY, btnW, BUTTON_HEIGHT)) {
            toggleAddFriend();
            return true;
        }
        if (isHovering(mx, my, leftColLeft + btnW + gap, addBtnY, totalW - btnW - gap, BUTTON_HEIGHT)) {
            refreshData();
            return true;
        }

        if (hasSelection) {
            int rightColLeft = leftColRight + 10;
            int rightColRight = right - PADDING;
            int inputY = contentBottom - 20;
            int sendW = 50;
            int inputW = (rightColRight - rightColLeft) - sendW - 6;
            if (isHovering(mx, my, rightColLeft, inputY, inputW, 18)) {
                focus = Focus.CHAT;
                setStatus(JoinifyTexts.tr("joinify.status.typing").getString(), false);
                return true;
            }
            if (isHovering(mx, my, rightColLeft + inputW + 6, inputY, sendW, 18)) {
                sendChatMessage();
                return true;
            }
        }

        if (focus == Focus.CHAT) {
            focus = Focus.NONE;
        }
        return false;
    }

    private boolean handleFriendListClick(int mx, int my, int left, int right, int rowY, int listBottom) {
        List<FriendEntry> friends = friends();
        for (int i = 0; i < friends.size(); i++) {
            int y = rowY + i * ROW_HEIGHT;
            if (y + ROW_HEIGHT > listBottom) {
                break;
            }
            if (isHovering(mx, my, left + PADDING, y, (right - left) - PADDING * 2, ROW_HEIGHT - 2)) {
                selectedIndex = i;
                selectedFriendName = friends.get(i).getName();
                lastHistoryRequestedFor = "";
                requestHistoryIfNeeded();
                setStatus(JoinifyTexts.tr("joinify.status.selected", selectedFriendName).getString(), false);
                return true;
            }
        }
        return false;
    }

    private boolean handlePendingListClick(int mx, int my, int left, int right, int rowY, int listBottom) {
        List<String> pending = pending();
        for (int i = 0; i < pending.size(); i++) {
            int y = rowY + i * (ROW_HEIGHT + 4);
            if (y + ROW_HEIGHT > listBottom) {
                break;
            }
            int declineW = 50;
            int acceptW = 46;
            int declineX = right - declineW - 2;
            int acceptX = declineX - acceptW - 4;
            String name = pending.get(i);
            if (isHovering(mx, my, acceptX, y + 2, acceptW, 16)) {
                JoinifySocketClient.sendRespondFriend(name, true);
                setStatus(JoinifyTexts.tr("joinify.status.pending_accept", name).getString(), false);
                return true;
            }
            if (isHovering(mx, my, declineX, y + 2, declineW, 16)) {
                JoinifySocketClient.sendRespondFriend(name, false);
                setStatus(JoinifyTexts.tr("joinify.status.pending_decline", name).getString(), false);
                return true;
            }
        }
        return false;
    }

    private boolean handleHostModalClick(int mx, int my) {
        if (!hostingModal) {
            return false;
        }
        int modalW = 300;
        int modalH = 190;
        int x = (this.width - modalW) / 2;
        int y = (this.height - modalH) / 2;

        int rowY = y + 30;
        int valueX = x + 130;

        if (isHovering(mx, my, valueX, rowY, 150, 18)) {
            hostGameModeIndex = (hostGameModeIndex + 1) % 4;
            setStatus(JoinifyTexts.tr("joinify.status.host_gamemode", JoinifyTexts.tr(gameModeKey(hostGameModeIndex))).getString(), false);
            return true;
        }
        rowY += 26;
        if (isHovering(mx, my, valueX, rowY, 150, 18)) {
            hostAllowCheats = !hostAllowCheats;
            setStatus(JoinifyTexts.tr("joinify.status.host_cheats", hostAllowCheats ? JoinifyTexts.tr("joinify.ui.on") : JoinifyTexts.tr("joinify.ui.off")).getString(), false);
            return true;
        }
        rowY += 26;
        if (isHovering(mx, my, valueX, rowY, 150, 18)) {
            hostOnlineMode = !hostOnlineMode;
            setStatus(JoinifyTexts.tr("joinify.status.host_online_mode", hostOnlineMode ? JoinifyTexts.tr("joinify.ui.online_mode.premium") : JoinifyTexts.tr("joinify.ui.online_mode.offline")).getString(), false);
            return true;
        }
        rowY += 26;
        if (isHovering(mx, my, valueX, rowY, 150, 18)) {
            focus = Focus.HOST_PORT;
            return true;
        }

        int btnY = y + modalH - 28;
        if (isHovering(mx, my, x + PADDING, btnY, 110, BUTTON_HEIGHT)) {
            startHosting();
            return true;
        }
        if (isHovering(mx, my, x + PADDING + 118, btnY, 70, BUTTON_HEIGHT)) {
            hostingModal = false;
            focus = Focus.NONE;
            setStatus(JoinifyTexts.tr("joinify.status.host_cancelled").getString(), false);
            return true;
        }

        if (mx < x || mx > x + modalW || my < y || my > y + modalH) {
            hostingModal = false;
            focus = Focus.NONE;
            setStatus(JoinifyTexts.tr("joinify.status.host_cancelled").getString(), false);
            return true;
        }

        return true;
    }

    private void startHosting() {
        if (this.minecraft == null || this.minecraft.getSingleplayerServer() == null) {
            setStatus(JoinifyTexts.tr("joinify.status.host_no_world").getString(), true);
            return;
        }
        if (this.minecraft.getSingleplayerServer().isPublished()) {
            hostingModal = false;
            setStatus(JoinifyTexts.tr("joinify.status.host_already").getString(), false);
            return;
        }

        int port;
        try {
            port = Integer.parseInt(hostPort.trim());
        } catch (NumberFormatException e) {
            setStatus(JoinifyTexts.tr("joinify.status.host_port_invalid").getString(), true);
            return;
        }
        if (port < 1024 || port > 65535) {
            setStatus(JoinifyTexts.tr("joinify.status.host_port_range").getString(), true);
            return;
        }

        try {
            this.minecraft.getSingleplayerServer().setUsesAuthentication(hostOnlineMode);
            boolean ok = this.minecraft.getSingleplayerServer().publishServer(indexToGameMode(hostGameModeIndex), hostAllowCheats, port);
            if (ok) {
                hostingModal = false;
                focus = Focus.NONE;
                WsTunnelManager.setActiveLanPort(port);
                setStatus(JoinifyTexts.tr("joinify.status.host_success", port).getString(), false);
            } else {
                setStatus(JoinifyTexts.tr("joinify.status.host_failed_port", port).getString(), true);
            }
        } catch (Exception e) {
            setStatus(JoinifyTexts.tr("joinify.status.host_failed", String.valueOf(e.getMessage())).getString(), true);
        }
    }

    private boolean handleAddFriendModalClick(int mx, int my) {
        if (!addingFriend) {
            return false;
        }
        int modalW = 280;
        int modalH = 118;
        int x = (this.width - modalW) / 2;
        int y = (this.height - modalH) / 2;

        int inputX = x + PADDING;
        int inputY = y + 44;
        int inputW = modalW - PADDING * 2;
        if (isHovering(mx, my, inputX, inputY, inputW, 18)) {
            focus = Focus.ADD_FRIEND;
            return true;
        }

        int btnY = y + 78;
        int sendW = 96;
        int cancelW = 70;
        if (isHovering(mx, my, x + PADDING, btnY, sendW, BUTTON_HEIGHT)) {
            confirmAddFriend();
            return true;
        }
        if (isHovering(mx, my, x + PADDING + sendW + 8, btnY, cancelW, BUTTON_HEIGHT)) {
            addingFriend = false;
            addFriendInput = "";
            focus = Focus.NONE;
            setStatus(JoinifyTexts.tr("joinify.status.add_friend_cancelled").getString(), false);
            return true;
        }

        // Click outside modal closes it
        if (mx < x || mx > x + modalW || my < y || my > y + modalH) {
            addingFriend = false;
            addFriendInput = "";
            focus = Focus.NONE;
            setStatus(JoinifyTexts.tr("joinify.status.add_friend_cancelled").getString(), false);
            return true;
        }
        return true;
    }

    private boolean handleInviteJoinClick(int mx, int my, int left, int right, int bottom) {
        JoinifySocketClient.InviteNotification invite = JoinifySocketClient.getLastInvite();
        if (invite == null) {
            return false;
        }
        int statusTop = bottom - STATUS_HEIGHT;
        int btnW = 54;
        int btnX = right - PADDING - btnW;
        int btnY = statusTop + 20;
        if (isHovering(mx, my, btnX, btnY, btnW, 14)) {
            JoinifySocketClient.clearLastInvite();
            JoinifyToastManager.clearInviteToast();
            if (invite.tunnel) {
                joinTunnelHost(invite.fromUsername);
            } else {
                joinServerAddress(invite.serverAddress);
            }
            return true;
        }
        return false;
    }

    private void toggleAddFriend() {
        addingFriend = !addingFriend;
        if (addingFriend) {
            hostingModal = false;
                addFriendInput = "";
            focus = Focus.ADD_FRIEND;
            setStatus(JoinifyTexts.tr("joinify.status.add_friend_prompt").getString(), false);
        } else {
            addFriendInput = "";
            if (focus == Focus.ADD_FRIEND) {
                focus = Focus.NONE;
            }
            setStatus(JoinifyTexts.tr("joinify.status.add_friend_cancelled").getString(), false);
        }
    }

    private void openHostModal() {
        if (!shouldShowHostButton()) {
            setStatus(JoinifyTexts.tr("joinify.status.host_only_singleplayer").getString(), true);
            return;
        }
        addingFriend = false;
        addFriendInput = "";
        hostingModal = true;
        focus = Focus.NONE;
        hostAllowCheats = false;
        hostOnlineMode = false;
        if (hostPort == null || hostPort.isBlank()) {
            hostPort = "25565";
        }
        if (this.minecraft != null && this.minecraft.getSingleplayerServer() != null) {
            hostGameModeIndex = gameModeToIndex(this.minecraft.getSingleplayerServer().getDefaultGameType());
        } else {
            hostGameModeIndex = 0;
        }
        setStatus(JoinifyTexts.tr("joinify.status.host_prompt").getString(), false);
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

    private void refreshData() {
        this.statusText = "";
        this.statusError = false;
        JoinifySocketClient.requestRefresh();
    }

    private void handleJoin() {
        FriendEntry friend = getSelectedFriend();
        if (friend == null) {
            setStatus(JoinifyTexts.tr("joinify.status.select_friend_first").getString(), true);
            return;
        }
        if (!friend.isOnline()) {
            setStatus(JoinifyTexts.tr("joinify.status.friend_offline").getString(), true);
            return;
        }
        setStatus(JoinifyTexts.tr("joinify.status.connecting", friend.getName()).getString(), false);
    }

    private void handleInvite() {
        FriendEntry friend = getSelectedFriend();
        if (friend == null) {
            setStatus(JoinifyTexts.tr("joinify.status.select_friend_first").getString(), true);
            return;
        }
        if (!friend.isOnline()) {
            setStatus(JoinifyTexts.tr("joinify.status.friend_offline").getString(), true);
            return;
        }
        if (isSingleplayerHost() && isLanPublished()) {
            WsTunnelManager.sendHostInvite(friend.getName());
        } else {
            String address = getCurrentServerAddress();
            JoinifySocketClient.sendInvite(friend.getName(), address);
        }
        setStatus(JoinifyTexts.tr("joinify.status.invite_sending", friend.getName()).getString(), false);
    }

    private boolean isSingleplayerHost() {
        return this.minecraft != null && this.minecraft.getSingleplayerServer() != null;
    }

    private boolean isLanPublished() {
        return isSingleplayerHost() && this.minecraft.getSingleplayerServer().isPublished();
    }

    private boolean shouldShowHostButton() {
        if (this.minecraft == null) {
            return false;
        }
        if (this.minecraft.getCurrentServer() != null) {
            return false;
        }
        return isSingleplayerHost() && !isLanPublished();
    }

    private String getCurrentServerAddress() {
        if (this.minecraft == null) {
            return "Unknown";
        }
        if (this.minecraft.getCurrentServer() != null && this.minecraft.getCurrentServer().ip != null && !this.minecraft.getCurrentServer().ip.isBlank()) {
            return this.minecraft.getCurrentServer().ip;
        }
        if (this.minecraft.hasSingleplayerServer()) {
            return "Singleplayer/LAN";
        }
        return "Singleplayer/LAN";
    }

    private void confirmAddFriend() {
        String name = addFriendInput.trim();
        if (name.isEmpty()) {
            setStatus(JoinifyTexts.tr("joinify.status.name_empty").getString(), true);
            return;
        }
        JoinifySocketClient.sendAddFriend(name);
        addFriendInput = "";
        addingFriend = false;
        focus = Focus.NONE;
        setStatus(JoinifyTexts.tr("joinify.status.friend_request_sending", name).getString(), false);
    }

    private void sendChatMessage() {
        FriendEntry friend = getSelectedFriend();
        if (friend == null) {
            setStatus(JoinifyTexts.tr("joinify.status.select_friend_chat").getString(), true);
            return;
        }
        String msg = chatInput.trim();
        if (msg.isEmpty()) {
            setStatus(JoinifyTexts.tr("joinify.status.message_empty").getString(), true);
            return;
        }
        JoinifySocketClient.sendChat(friend.getName(), msg);
        chatInput = "";
        focus = Focus.CHAT;
        setStatus(JoinifyTexts.tr("joinify.status.message_sending").getString(), false);
    }

    private void joinTunnelHost(String hostUsername) {
        setStatus(JoinifyTexts.tr("joinify.status.connecting", hostUsername).getString(), false);
        String localAddress = WsTunnelManager.openClientTunnel(hostUsername);
        if (localAddress == null || localAddress.isBlank()) {
            setStatus(JoinifyTexts.tr("joinify.status.join_failed", "tunnel").getString(), true);
            return;
        }
        joinServerAddress(localAddress);
    }

    private void joinServerAddress(String address) {
        if (this.minecraft == null || address == null || address.isBlank()) {
            setStatus(JoinifyTexts.tr("joinify.status.server_address_invalid").getString(), true);
            return;
        }
        if ("Singleplayer/LAN".equalsIgnoreCase(address) || "Unknown".equalsIgnoreCase(address)) {
            setStatus(JoinifyTexts.tr("joinify.status.invite_not_direct").getString(), true);
            return;
        }
        try {
            //? if >=1.20.5 {
            ServerAddress serverAddress = ServerAddress.parseString(address);
            ServerData serverData = new ServerData("Joinify Invite", address, ServerData.Type.OTHER);
            ConnectScreen.startConnecting(this, this.minecraft, serverAddress, serverData, false, null);
            //?} else if <=1.18.2 {
            /*ServerAddress serverAddress = ServerAddress.parseString(address);
            ServerData serverData = new ServerData("Joinify Invite", address, false);
            ConnectScreen.startConnecting(this, this.minecraft, serverAddress, serverData);*/
            //?} else {
            /*ServerAddress serverAddress = ServerAddress.parseString(address);
            ServerData serverData = new ServerData("Joinify Invite", address, false);
            ConnectScreen.startConnecting(this, this.minecraft, serverAddress, serverData, false);*/
            //?}
        } catch (Exception e) {
            setStatus(JoinifyTexts.tr("joinify.status.join_failed", String.valueOf(e.getMessage())).getString(), true);
        }
    }

    private FriendEntry getSelectedFriend() {
        if (selectedIndex < 0) {
            return null;
        }
        List<FriendEntry> friends = friends();
        if (selectedIndex >= friends.size()) {
            return null;
        }
        return friends.get(selectedIndex);
    }

    private void setStatus(String text, boolean error) {
        this.statusText = text;
        this.statusError = error;
    }

    //? if >=1.21.9 {
    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        if (handleKeyPressed(event.key(), event.scancode(), event.modifiers())) {
            return true;
        }
        return super.keyPressed(event);
    }
    //?} else {
    /*@Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (handleKeyPressed(keyCode, scanCode, modifiers)) {
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }*/
    //?}

    private boolean handleKeyPressed(int keyCode, int scanCode, int modifiers) {
        if (focus == Focus.ADD_FRIEND && addingFriend) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                addingFriend = false;
                addFriendInput = "";
                focus = Focus.NONE;
                setStatus(JoinifyTexts.tr("joinify.status.add_friend_cancelled").getString(), false);
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                confirmAddFriend();
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_BACKSPACE && !addFriendInput.isEmpty()) {
                addFriendInput = addFriendInput.substring(0, addFriendInput.length() - 1);
                return true;
            }
            return false;
        }

        if (focus == Focus.HOST_PORT && hostingModal) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                hostingModal = false;
                focus = Focus.NONE;
                setStatus(JoinifyTexts.tr("joinify.status.host_cancelled").getString(), false);
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                startHosting();
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_BACKSPACE && !hostPort.isEmpty()) {
                hostPort = hostPort.substring(0, hostPort.length() - 1);
                return true;
            }
            return false;
        }

        if (focus == Focus.CHAT && isFullScreenMode() && getSelectedFriend() != null) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                focus = Focus.NONE;
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                sendChatMessage();
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_BACKSPACE && !chatInput.isEmpty()) {
                chatInput = chatInput.substring(0, chatInput.length() - 1);
                return true;
            }
            return false;
        }

        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            this.onClose();
            return true;
        }
        return false;
    }

    //? if >=1.21.9 {
    @Override
    public boolean charTyped(net.minecraft.client.input.CharacterEvent event) {
        if (handleCharTyped((char) event.codepoint(), event.modifiers())) {
            return true;
        }
        return super.charTyped(event);
    }
    //?} else {
    /*@Override
    public boolean charTyped(char chr, int modifiers) {
        if (handleCharTyped(chr, modifiers)) {
            return true;
        }
        return super.charTyped(chr, modifiers);
    }*/
    //?}

    private boolean handleCharTyped(char chr, int modifiers) {
        if (focus == Focus.ADD_FRIEND && addingFriend) {
            if (addFriendInput.length() < 24 && isAllowedNameChar(chr)) {
                addFriendInput += chr;
                return true;
            }
            return true;
        }
        if (focus == Focus.HOST_PORT && hostingModal) {
            if (hostPort.length() < 5 && chr >= '0' && chr <= '9') {
                hostPort += chr;
                return true;
            }
            return true;
        }
        if (focus == Focus.CHAT && isFullScreenMode() && getSelectedFriend() != null) {
            if (chatInput.length() < 64 && isAllowedChatChar(chr)) {
                chatInput += chr;
                return true;
            }
            return true;
        }
        return false;
    }

    private boolean isAllowedNameChar(char chr) {
        return Character.isLetterOrDigit(chr) || chr == '_' || chr == '-' || chr == ' ';
    }

    private boolean isAllowedChatChar(char chr) {
        return chr >= 32 && chr != 127;
    }

    @Override
    public void onClose() {
        if (this.minecraft != null) {
            this.minecraft.setScreen(this.parent);
        }
    }
}
