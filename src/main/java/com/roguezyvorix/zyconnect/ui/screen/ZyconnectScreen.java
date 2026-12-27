package com.roguezyvorix.zyconnect.ui.screen;

import com.roguezyvorix.zyconnect.ui.model.FriendEntry;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

public class ZyconnectScreen extends Screen {
    private static final int PANEL_WIDTH = 240;
    private static final int HEADER_HEIGHT = 28;
    private static final int ROW_HEIGHT = 20;
    private static final int BUTTON_HEIGHT = 18;
    private static final int STATUS_HEIGHT = 28;
    private static final int PADDING = 8;

    private static final int COLOR_DIM = 0x88000000;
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

    private final Screen parent;
    private final List<FriendEntry> friends = new ArrayList<>();
    private int selectedIndex = -1;
    private String statusText = "Ready";
    private boolean statusError = false;
    private boolean addingFriend = false;
    private String addFriendInput = "";

    public ZyconnectScreen(Screen parent) {
        super(Component.literal("Zyconnect"));
        this.parent = parent;
        loadDummyFriends();
    }

    private void loadDummyFriends() {
        friends.clear();
        friends.add(new FriendEntry("Alex", true));
        friends.add(new FriendEntry("Bima", false));
        friends.add(new FriendEntry("Citra", true));
        selectedIndex = -1;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private int panelLeft() {
        return this.width - PANEL_WIDTH;
    }

    @Override
    public void render(GuiGraphics context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, this.width, this.height, COLOR_DIM);

        int left = panelLeft();
        int right = this.width;
        int top = 0;
        int bottom = this.height;

        // Panel background and border
        context.fill(left, top, right, bottom, COLOR_PANEL_BG);
        context.fill(left, top, left + 1, bottom, COLOR_PANEL_BORDER);

        // Header
        context.fill(left, top, right, top + HEADER_HEIGHT, COLOR_HEADER_BG);
        context.fill(left, top + HEADER_HEIGHT - 1, right, top + HEADER_HEIGHT, COLOR_PANEL_BORDER);
        context.drawString(this.font, "Zyconnect", left + PADDING, top + 10, COLOR_ACCENT, true);

        // Close button [X]
        int closeX = right - PADDING - 12;
        int closeY = top + 8;
        boolean closeHover = isHovering(mouseX, mouseY, closeX - 2, closeY - 2, 14, 14);
        context.drawString(this.font, "X", closeX, closeY, closeHover ? COLOR_ERROR : COLOR_TEXT, true);

        // Section label
        int listTop = top + HEADER_HEIGHT + PADDING;
        context.drawString(this.font, "Teman", left + PADDING, listTop, COLOR_MUTED, true);

        // Friend list
        int rowY = listTop + 12;
        int listBottom = bottom - STATUS_HEIGHT - PADDING - (addingFriend ? 54 : 28);
        if (friends.isEmpty()) {
            context.drawString(this.font, "Belum ada teman", left + PADDING, rowY + 4, COLOR_MUTED, true);
        } else {
            for (int i = 0; i < friends.size(); i++) {
                int y = rowY + i * ROW_HEIGHT;
                if (y + ROW_HEIGHT > listBottom) {
                    break;
                }
                FriendEntry friend = friends.get(i);
                boolean selected = i == selectedIndex;
                boolean hover = isHovering(mouseX, mouseY, left + PADDING, y, PANEL_WIDTH - PADDING * 2, ROW_HEIGHT - 2);
                int rowColor = selected ? COLOR_ROW_SELECTED : (hover ? COLOR_ROW_HOVER : COLOR_ROW_BG);
                context.fill(left + PADDING, y, right - PADDING, y + ROW_HEIGHT - 2, rowColor);
                if (selected) {
                    context.fill(left + PADDING, y, left + PADDING + 2, y + ROW_HEIGHT - 2, COLOR_ACCENT);
                }

                int dotColor = friend.isOnline() ? COLOR_ONLINE : COLOR_OFFLINE;
                context.fill(left + PADDING + 6, y + 6, left + PADDING + 10, y + 10, dotColor);
                context.drawString(this.font, friend.getName(), left + PADDING + 16, y + 5, COLOR_TEXT, true);

                String state = friend.isOnline() ? "Online" : "Offline";
                int stateWidth = this.font.width(state);
                context.drawString(this.font, state, right - PADDING - stateWidth - 4, y + 5, friend.isOnline() ? COLOR_ONLINE : COLOR_OFFLINE, true);
            }
        }

        // Add friend inline input
        int controlsY = bottom - STATUS_HEIGHT - PADDING - (addingFriend ? 54 : 28);
        if (addingFriend) {
            context.drawString(this.font, "Nama teman:", left + PADDING, controlsY, COLOR_MUTED, true);
            int inputY = controlsY + 12;
            context.fill(left + PADDING, inputY, right - PADDING, inputY + 16, 0xFF0D1117);
            context.fill(left + PADDING, inputY, right - PADDING, inputY + 1, COLOR_ACCENT);
            context.fill(left + PADDING, inputY + 15, right - PADDING, inputY + 16, COLOR_ACCENT);
            context.fill(left + PADDING, inputY, left + PADDING + 1, inputY + 16, COLOR_ACCENT);
            context.fill(right - PADDING - 1, inputY, right - PADDING, inputY + 16, COLOR_ACCENT);
            String shown = addFriendInput + (System.currentTimeMillis() / 500 % 2 == 0 ? "_" : " ");
            context.drawString(this.font, shown, left + PADDING + 4, inputY + 4, COLOR_TEXT, true);

            int confirmY = inputY + 20;
            drawButton(context, mouseX, mouseY, left + PADDING, confirmY, 70, BUTTON_HEIGHT, "Confirm");
            drawButton(context, mouseX, mouseY, left + PADDING + 76, confirmY, 60, BUTTON_HEIGHT, "Cancel");
        }

        // Action buttons
        int buttonsY = bottom - STATUS_HEIGHT - PADDING - 18;
        int btnW = 70;
        drawButton(context, mouseX, mouseY, left + PADDING, buttonsY, btnW, BUTTON_HEIGHT, "Add Friend");
        drawButton(context, mouseX, mouseY, left + PADDING + btnW + 6, buttonsY, 44, BUTTON_HEIGHT, "Join");
        drawButton(context, mouseX, mouseY, left + PADDING + btnW + 56, buttonsY, 56, BUTTON_HEIGHT, "Refresh");

        // Status area
        int statusTop = bottom - STATUS_HEIGHT;
        context.fill(left, statusTop, right, statusTop + 1, 0xFF2A3440);
        context.fill(left, statusTop, right, bottom, 0xFF12181E);
        String statusPrefix = "Status: ";
        context.drawString(this.font, statusPrefix, left + PADDING, statusTop + 10, COLOR_MUTED, true);
        int prefixW = this.font.width(statusPrefix);
        int statusColor = statusError ? COLOR_ERROR : COLOR_TEXT;
        String clippedStatus = trimToWidth(statusText, PANEL_WIDTH - PADDING * 2 - prefixW);
        context.drawString(this.font, clippedStatus, left + PADDING + prefixW, statusTop + 10, statusColor, true);
    }

    private void drawButton(GuiGraphics context, int mouseX, int mouseY, int x, int y, int w, int h, String label) {
        boolean hover = isHovering(mouseX, mouseY, x, y, w, h);
        context.fill(x, y, x + w, y + h, hover ? COLOR_BUTTON_HOVER : COLOR_BUTTON_BG);
        context.fill(x, y, x + w, y + 1, COLOR_PANEL_BORDER);
        context.fill(x, y + h - 1, x + w, y + h, COLOR_PANEL_BORDER);
        context.fill(x, y, x + 1, y + h, COLOR_PANEL_BORDER);
        context.fill(x + w - 1, y, x + w, y + h, COLOR_PANEL_BORDER);
        int textW = this.font.width(label);
        int tx = x + (w - textW) / 2;
        int ty = y + (h - 8) / 2;
        context.drawString(this.font, label, tx, ty, hover ? COLOR_ACCENT : COLOR_TEXT, true);
    }

    private boolean isHovering(int mouseX, int mouseY, int x, int y, int w, int h) {
        return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
    }

    private String trimToWidth(String text, int maxWidth) {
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

        int left = panelLeft();
        int right = this.width;
        int mx = (int) mouseX;
        int my = (int) mouseY;

        // Close button
        int closeX = right - PADDING - 12;
        int closeY = 8;
        if (isHovering(mx, my, closeX - 2, closeY - 2, 14, 14)) {
            this.onClose();
            return true;
        }

        // Friend list selection
        int listTop = HEADER_HEIGHT + PADDING;
        int rowY = listTop + 12;
        int listBottom = this.height - STATUS_HEIGHT - PADDING - (addingFriend ? 54 : 28);
        for (int i = 0; i < friends.size(); i++) {
            int y = rowY + i * ROW_HEIGHT;
            if (y + ROW_HEIGHT > listBottom) {
                break;
            }
            if (isHovering(mx, my, left + PADDING, y, PANEL_WIDTH - PADDING * 2, ROW_HEIGHT - 2)) {
                selectedIndex = i;
                setStatus("Selected: " + friends.get(i).getName(), false);
                return true;
            }
        }

        // Add-friend inline controls
        int controlsY = this.height - STATUS_HEIGHT - PADDING - (addingFriend ? 54 : 28);
        if (addingFriend) {
            int inputY = controlsY + 12;
            int confirmY = inputY + 20;
            if (isHovering(mx, my, left + PADDING, confirmY, 70, BUTTON_HEIGHT)) {
                confirmAddFriend();
                return true;
            }
            if (isHovering(mx, my, left + PADDING + 76, confirmY, 60, BUTTON_HEIGHT)) {
                addingFriend = false;
                addFriendInput = "";
                setStatus("Add friend cancelled", false);
                return true;
            }
        }

        // Action buttons
        int buttonsY = this.height - STATUS_HEIGHT - PADDING - 18;
        int btnW = 70;
        if (isHovering(mx, my, left + PADDING, buttonsY, btnW, BUTTON_HEIGHT)) {
            addingFriend = !addingFriend;
            if (addingFriend) {
                addFriendInput = "";
                setStatus("Masukkan nama teman, lalu Confirm", false);
            } else {
                setStatus("Add friend cancelled", false);
            }
            return true;
        }
        if (isHovering(mx, my, left + PADDING + btnW + 6, buttonsY, 44, BUTTON_HEIGHT)) {
            handleJoin();
            return true;
        }
        if (isHovering(mx, my, left + PADDING + btnW + 56, buttonsY, 56, BUTTON_HEIGHT)) {
            loadDummyFriends();
            addingFriend = false;
            addFriendInput = "";
            setStatus("Refreshed", false);
            return true;
        }

        return false;
    }

    private void handleJoin() {
        if (selectedIndex < 0 || selectedIndex >= friends.size()) {
            setStatus("Pilih teman terlebih dahulu", true);
            return;
        }
        FriendEntry friend = friends.get(selectedIndex);
        if (!friend.isOnline()) {
            setStatus("Teman sedang offline", true);
            return;
        }
        setStatus("Connecting to " + friend.getName() + "...", false);
    }

    private void confirmAddFriend() {
        String name = addFriendInput.trim();
        if (name.isEmpty()) {
            setStatus("Nama teman tidak boleh kosong", true);
            return;
        }
        for (FriendEntry friend : friends) {
            if (friend.getName().equalsIgnoreCase(name)) {
                setStatus("Nama teman sudah ada", true);
                return;
            }
        }
        friends.add(new FriendEntry(name, false));
        selectedIndex = friends.size() - 1;
        addFriendInput = "";
        addingFriend = false;
        setStatus("Teman ditambahkan: " + name, false);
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
        if (addingFriend) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                addingFriend = false;
                addFriendInput = "";
                setStatus("Add friend cancelled", false);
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
        if (addingFriend) {
            if (addFriendInput.length() < 24 && isAllowedNameChar(chr)) {
                addFriendInput += chr;
                return true;
            }
            return true;
        }
        return false;
    }

    private boolean isAllowedNameChar(char chr) {
        return Character.isLetterOrDigit(chr) || chr == '_' || chr == '-' || chr == ' ';
    }

    @Override
    public void onClose() {
        if (this.minecraft != null) {
            this.minecraft.setScreen(this.parent);
        }
    }
}
