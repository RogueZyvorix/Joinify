package com.roguezyvorix.joinify.ui.screen;

import com.roguezyvorix.joinify.ui.JoinifyTexts;
import com.roguezyvorix.joinify.auth.AuthManager;
import com.roguezyvorix.joinify.net.JoinifySocketClient;
import com.roguezyvorix.joinify.skin.JoinifySkinLibrary;
import com.roguezyvorix.joinify.skin.JoinifySkinLibrary.SkinEntry;
import com.roguezyvorix.joinify.skin.JoinifySkinManager;
import com.roguezyvorix.joinify.skin.SkinFilePicker;
import com.roguezyvorix.joinify.ui.render.PlayerPreviewRenderer;
import net.minecraft.client.Minecraft;
//? if >=1.20.1 {
import net.minecraft.client.gui.GuiGraphics;
//?} else {
/*import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.GuiComponent;*/
//?}
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import com.roguezyvorix.joinify.ui.render.Draw;
import org.lwjgl.glfw.GLFW;

//? if >=1.21.9 {
import net.minecraft.resources.Identifier;
//?} else {
/*import net.minecraft.resources.ResourceLocation;*/
//?}

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class JoinifyWardrobeScreen extends Screen {
    private static final int PADDING = 10;
    private static final int HEADER_H = 28;
    private static final int CARD_W = 88;
    private static final int CARD_H = 110;
    private static final int CARD_GAP = 8;

    private static final int COLOR_BG = 0xFF0F141A;
    private static final int COLOR_PANEL = 0xFF151C24;
    private static final int COLOR_PANEL_BORDER = 0xFF2DD4A8;
    private static final int COLOR_TEXT = 0xFFE6EDF3;
    private static final int COLOR_MUTED = 0xFF9AA7B2;
    private static final int COLOR_ACCENT = 0xFF2DD4A8;
    private static final int COLOR_BUTTON = 0xFF22303A;
    private static final int COLOR_BUTTON_HOVER = 0xFF2C3E4A;
    private static final int COLOR_DANGER = 0xFFFF6B6B;
    private static final int COLOR_CARD = 0xFF1A232C;
    private static final int COLOR_CARD_HOVER = 0xFF22303A;
    private static final int COLOR_CARD_SELECTED = 0xFF1F3A3A;

    private final Screen parent;
    private final List<SkinEntry> skins = new ArrayList<>();
    private String selectedId = "";
    private String statusText = "";
    private boolean statusError = false;

    // preview drag
    private boolean draggingPreview = false;
    private double dragStartX = 0;
    private float previewYaw = 0f;
    private float previewYawAtDrag = 0f;

    // original skin (to revert on close if not applied)
    private String originalBase64 = "";
    private String originalModel = "default";
    private boolean originalHadSkin = false;
    private boolean appliedToServer = false;
    private boolean previewChanged = false;

    // scroll for grid
    private int scroll = 0;

    // name edit
    private String skinNameInput = "";
    private boolean nameFocused = false;

    public JoinifyWardrobeScreen(Screen parent) {
        super(JoinifyTexts.tr("joinify.wardrobe.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        reloadSkins();
        JoinifySocketClient.connectIfNeeded();
        captureOriginalSkin();

        // Auto-select active skin (persisted) so the wardrobe reopens on the equipped skin.
        String activeId = JoinifySkinLibrary.getActiveSkinId();
        if (activeId != null && !activeId.isEmpty() && JoinifySkinLibrary.getById(activeId) != null) {
            selectedId = activeId;
        }

        // Fallback: select first skin so the preview is not empty
        if ((selectedId == null || selectedId.isEmpty()) && !skins.isEmpty()) {
            SkinEntry first = skins.get(0);
            if (first != null && first.id != null) {
                selectedId = first.id;
            }
        }

        if (selectedId != null && !selectedId.isEmpty()) {
            SkinEntry sel = JoinifySkinLibrary.getById(selectedId);
            if (sel != null) {
                skinNameInput = sel.name == null ? "" : sel.name;
                previewSelectedSkin();
                // Don't spam status on open; keep hint unless user acts.
            }
        }
    }

    private void captureOriginalSkin() {
        String username = AuthManager.getUsername();
        originalHadSkin = username != null && JoinifySkinManager.hasSkin(username);
        originalBase64 = originalHadSkin ? JoinifySkinManager.getSkinBase64(username) : "";
        originalModel = originalHadSkin ? JoinifySkinManager.getSkinModel(username) : "default";
        previewChanged = false;
        appliedToServer = false;
    }

    private void reloadSkins() {
        JoinifySkinLibrary.reload();
        skins.clear();
        skins.addAll(JoinifySkinLibrary.list());
        if (selectedId != null && !selectedId.isEmpty() && JoinifySkinLibrary.getById(selectedId) == null) {
            selectedId = "";
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    //? if >=1.20.1 {
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
    //?} else {
    /*public void render(PoseStack g, int mouseX, int mouseY, float delta) {*/
    //?}
        Draw.fill(g, 0, 0, this.width, this.height, COLOR_BG);

        // header
        Draw.fill(g, 0, 0, this.width, HEADER_H, 0xFF162028);
        Draw.fill(g, 0, HEADER_H - 1, this.width, HEADER_H, COLOR_PANEL_BORDER);
        Draw.drawString(g, this.font, JoinifyTexts.tr("joinify.wardrobe.title"), PADDING, 9, COLOR_ACCENT, true);

        String account = AuthManager.getUsername();
        Component acct = JoinifyTexts.tr("joinify.ui.account", account, AuthManager.getStatusLabel());
        int acctW = this.font.width(acct);
        Draw.drawString(g, this.font, acct, Math.max(PADDING + 100, this.width - PADDING - 18 - acctW - 8), 9, COLOR_MUTED, true);

        // close button
        int closeX = this.width - PADDING - 12;
        boolean closeHover = isHovering(mouseX, mouseY, closeX - 2, 4, 16, 16);
        Draw.drawString(g, this.font, "X", closeX, 9, closeHover ? COLOR_DANGER : COLOR_TEXT, true);

        int contentTop = HEADER_H + PADDING;
        int contentBottom = this.height - PADDING - 18;
        int leftW = Math.max(180, Math.min(320, this.width / 3));
        int leftX = PADDING;
        int rightX = leftX + leftW + PADDING;
        int rightW = this.width - rightX - PADDING;

        renderLeftPanel(g, mouseX, mouseY, leftX, contentTop, leftW, contentBottom - contentTop);
        renderRightPanel(g, mouseX, mouseY, rightX, contentTop, rightW, contentBottom - contentTop);

        // status bar
        int statusColor = statusError ? COLOR_DANGER : COLOR_MUTED;
        String st = statusText == null || statusText.isEmpty() ? JoinifyTexts.tr("joinify.wardrobe.hint").getString() : statusText;
        Draw.drawString(g, this.font, trim(st, this.width - PADDING * 2), PADDING, this.height - PADDING - 10, statusColor, true);
    }

    //? if >=1.20.1 {
    private void renderLeftPanel(GuiGraphics g, int mouseX, int mouseY, int x, int y, int w, int h) {
    //?} else {
    /*private void renderLeftPanel(PoseStack g, int mouseX, int mouseY, int x, int y, int w, int h) {*/
    //?}
        Draw.fill(g, x, y, x + w, y + h, COLOR_PANEL);
        drawBorder(g, x, y, w, h, 0xFF2A3440);

        Draw.drawString(g, this.font, JoinifyTexts.tr("joinify.wardrobe.preview"), x + 8, y + 8, COLOR_MUTED, true);

        SkinEntry selected = getSelected();
        String modelLabel = selected != null ? selected.safeModel() : originalModel;
        boolean slim = "slim".equalsIgnoreCase(modelLabel);

        // preview area
        int previewTop = y + 24;
        int previewBottom = y + h - 132;
        int previewH = Math.max(70, previewBottom - previewTop);
        int centerX = x + w / 2;
        int previewSize = Math.max(24, Math.min(w / 4, previewH / 3));

        // preview background
        Draw.fill(g, x + 6, previewTop, x + w - 6, previewTop + previewH, 0xFF0D1117);
        drawBorder(g, x + 6, previewTop, w - 12, previewH, 0xFF2A3440);

        int previewModelTop = previewTop + Math.max(4, (previewH - (previewSize * 2 + 12)) / 2);
        PlayerPreviewRenderer.renderWardrobePreview(g, centerX, previewModelTop, previewSize, mouseX, mouseY, previewYaw, draggingPreview);

        // selected name
        String name = selected != null ? selected.name : JoinifyTexts.tr("joinify.wardrobe.none_selected").getString();
        Draw.drawString(g, this.font, trim(name, w - 16), x + 8, previewTop + previewH + 6, COLOR_TEXT, true);
        Component modelText = JoinifyTexts.tr(slim ? "joinify.ui.skin.model.slim" : "joinify.ui.skin.model.classic");
        Draw.drawString(g, this.font, JoinifyTexts.tr("joinify.wardrobe.model_label", modelText), x + 8, previewTop + previewH + 18, COLOR_MUTED, true);

        // name input + rename
        int nameLabelY = previewTop + previewH + 32;
        Draw.drawString(g, this.font, "Nama Skin", x + 8, nameLabelY, COLOR_MUTED, true);
        int nameInputY = nameLabelY + 10;
        int renameW = 52;
        int inputW = w - 16 - renameW - 4;
        drawInputBox(g, x + 8, nameInputY, inputW, 16, skinNameInput, nameFocused);
        drawButton(g, mouseX, mouseY, x + 8 + inputW + 4, nameInputY - 1, renameW, 18, JoinifyTexts.literal("Rename"), false);

        // controls
        int btnY = nameInputY + 22;
        int btnW = (w - 24) / 2;
        drawButton(g, mouseX, mouseY, x + 8, btnY, btnW, 18, JoinifyTexts.tr("joinify.ui.skin.model.classic"), !slim);
        drawButton(g, mouseX, mouseY, x + 8 + btnW + 8, btnY, btnW, 18, JoinifyTexts.tr("joinify.ui.skin.model.slim"), slim);

        int btnY2 = btnY + 24;
        drawButton(g, mouseX, mouseY, x + 8, btnY2, btnW, 18, JoinifyTexts.tr("joinify.wardrobe.apply"), false);
        drawDangerButton(g, mouseX, mouseY, x + 8 + btnW + 8, btnY2, btnW, 18, JoinifyTexts.tr("joinify.wardrobe.delete"));

        int btnY3 = btnY2 + 24;
        drawButton(g, mouseX, mouseY, x + 8, btnY3, w - 16, 18, JoinifyTexts.tr("joinify.wardrobe.open_folder"), false);
    }

    //? if >=1.20.1 {
    private void render2DSelectedPreview(GuiGraphics g, int centerX, int topY, int size, SkinEntry entry) {
    //?} else {
    /*private void render2DSelectedPreview(PoseStack g, int centerX, int topY, int size, SkinEntry entry) {*/
    //?}
        // Draw a larger 2D skin preview
        int scale = Math.max(4, size / 8);
        int head = 8 * scale;
        int bodyW = 8 * scale;
        int bodyH = 12 * scale;
        int armW = 4 * scale;
        int legH = 12 * scale;
        int headX = centerX - head / 2;
        int headY = topY;
        int bodyY = headY + head;
        int totalH = head + bodyH + legH;

        // subtle frame
        int pad = 6;
        Draw.fill(g, centerX - bodyW / 2 - armW - pad, topY - pad, centerX + bodyW / 2 + armW + pad, topY + totalH + pad, 0x33202A33);

        if (entry != null) {
            File file = JoinifySkinLibrary.resolveFile(entry);
            // Ensure this specific skin is registered as a texture for preview
            String previewKey = "_wardrobe_preview";
            boolean registered = false;
            if (file != null && file.isFile()) {
                JoinifySkinManager.ValidationResult vr = JoinifySkinManager.validateAndEncodeFile(file);
                if (vr.valid) {
                    registered = JoinifySkinManager.applySkin(previewKey, vr.base64, entry.safeModel());
                }
            }
            if (registered) {
                //? if >=1.21.9 {
                Identifier tex = JoinifySkinManager.getTextureId(previewKey);
                //?} else {
                /*ResourceLocation tex = JoinifySkinManager.getTextureId(previewKey);*/
                //?}
                if (tex != null) {
                    blitSkin(g, tex, headX, headY, head, head, 8, 8, 8, 8, 64, 64);
                    blitSkin(g, tex, headX - scale, headY - scale, head + scale * 2, head + scale * 2, 40, 8, 8, 8, 64, 64);
                    blitSkin(g, tex, centerX - bodyW / 2, bodyY, bodyW, bodyH, 20, 20, 8, 12, 64, 64);
                    blitSkin(g, tex, centerX - bodyW / 2 - armW, bodyY, armW, bodyH, 44, 20, 4, 12, 64, 64);
                    blitSkin(g, tex, centerX + bodyW / 2, bodyY, armW, bodyH, 36, 52, 4, 12, 64, 64);
                    blitSkin(g, tex, centerX - bodyW / 2, bodyY + bodyH, bodyW / 2, legH, 4, 20, 4, 12, 64, 64);
                    blitSkin(g, tex, centerX, bodyY + bodyH, bodyW / 2, legH, 20, 52, 4, 12, 64, 64);
                    return;
                }
            }
        }

        // Placeholder
        int c = 0xFF8B949E;
        int c2 = 0xFF6E7681;
        Draw.fill(g, headX + scale, headY + scale, headX + head - scale, headY + head - scale, c);
        Draw.fill(g, centerX - bodyW / 2, bodyY, centerX + bodyW / 2, bodyY + bodyH, c2);
        Draw.fill(g, centerX - bodyW / 2 - armW, bodyY, centerX - bodyW / 2, bodyY + bodyH, c);
        Draw.fill(g, centerX + bodyW / 2, bodyY, centerX + bodyW / 2 + armW, bodyY + bodyH, c);
        Draw.fill(g, centerX - bodyW / 2, bodyY + bodyH, centerX, bodyY + bodyH + legH, c);
        Draw.fill(g, centerX, bodyY + bodyH, centerX + bodyW / 2, bodyY + bodyH + legH, c2);
    }

    //? if >=1.20.1 {
    private void renderRightPanel(GuiGraphics g, int mouseX, int mouseY, int x, int y, int w, int h) {
    //?} else {
    /*private void renderRightPanel(PoseStack g, int mouseX, int mouseY, int x, int y, int w, int h) {*/
    //?}
        Draw.fill(g, x, y, x + w, y + h, COLOR_PANEL);
        drawBorder(g, x, y, w, h, 0xFF2A3440);

        Draw.drawString(g, this.font, JoinifyTexts.tr("joinify.wardrobe.skins"), x + 8, y + 8, COLOR_MUTED, true);
        String count = skins.size() + " " + JoinifyTexts.tr("joinify.wardrobe.count").getString();
        Draw.drawString(g, this.font, count, x + w - 8 - this.font.width(count), y + 8, COLOR_MUTED, true);

        int gridTop = y + 24;
        int gridBottom = y + h - 30;
        int gridH = Math.max(40, gridBottom - gridTop);
        int cols = Math.max(1, (w - 16 + CARD_GAP) / (CARD_W + CARD_GAP));
        int totalRows = (int) Math.ceil((skins.size() + 1) / (double) cols); // +1 for Add card
        int contentH = totalRows * (CARD_H + CARD_GAP);
        int maxScroll = Math.max(0, contentH - gridH);
        if (scroll > maxScroll) scroll = maxScroll;
        if (scroll < 0) scroll = 0;

        // clip-ish: just don't render outside
        int startIndex = 0;
        for (int i = 0; i < skins.size() + 1; i++) {
            int row = i / cols;
            int col = i % cols;
            int cardX = x + 8 + col * (CARD_W + CARD_GAP);
            int cardY = gridTop + row * (CARD_H + CARD_GAP) - scroll;
            if (cardY + CARD_H < gridTop || cardY > gridBottom) {
                continue;
            }
            if (i == skins.size()) {
                renderAddCard(g, mouseX, mouseY, cardX, cardY);
            } else {
                renderSkinCard(g, mouseX, mouseY, cardX, cardY, skins.get(i));
            }
        }

        // scroll hint
        if (maxScroll > 0) {
            String hint = JoinifyTexts.tr("joinify.wardrobe.scroll").getString();
            Draw.drawString(g, this.font, hint, x + 8, y + h - 14, 0xFF6E7681, true);
        }

        // Add Skin button bottom
        drawButton(g, mouseX, mouseY, x + 8, y + h - 24, 100, 18, JoinifyTexts.tr("joinify.wardrobe.add_skin"), false);
        drawButton(g, mouseX, mouseY, x + 114, y + h - 24, 80, 18, JoinifyTexts.tr("joinify.ui.refresh"), false);
    }

    //? if >=1.20.1 {
    private void renderAddCard(GuiGraphics g, int mouseX, int mouseY, int x, int y) {
    //?} else {
    /*private void renderAddCard(PoseStack g, int mouseX, int mouseY, int x, int y) {*/
    //?}
        boolean hover = isHovering(mouseX, mouseY, x, y, CARD_W, CARD_H);
        Draw.fill(g, x, y, x + CARD_W, y + CARD_H, hover ? COLOR_CARD_HOVER : 0xFF141B22);
        drawBorder(g, x, y, CARD_W, CARD_H, hover ? COLOR_ACCENT : 0xFF3A4552);
        String plus = "+";
        Draw.drawString(g, this.font, plus, x + (CARD_W - this.font.width(plus)) / 2, y + 38, hover ? COLOR_ACCENT : COLOR_MUTED, true);
        Component label = JoinifyTexts.tr("joinify.wardrobe.add_skin");
        String t = trim(label.getString(), CARD_W - 8);
        Draw.drawString(g, this.font, t, x + (CARD_W - this.font.width(t)) / 2, y + 56, hover ? COLOR_ACCENT : COLOR_MUTED, true);
    }

    //? if >=1.20.1 {
    private void renderSkinCard(GuiGraphics g, int mouseX, int mouseY, int x, int y, SkinEntry entry) {
    //?} else {
    /*private void renderSkinCard(PoseStack g, int mouseX, int mouseY, int x, int y, SkinEntry entry) {*/
    //?}
        boolean hover = isHovering(mouseX, mouseY, x, y, CARD_W, CARD_H);
        boolean selected = entry.id != null && entry.id.equals(selectedId);
        String activeId = JoinifySkinLibrary.getActiveSkinId();
        boolean active = entry.id != null && entry.id.equals(activeId);
        int bg = selected ? COLOR_CARD_SELECTED : (hover ? COLOR_CARD_HOVER : COLOR_CARD);
        Draw.fill(g, x, y, x + CARD_W, y + CARD_H, bg);
        drawBorder(g, x, y, CARD_W, CARD_H, selected ? COLOR_ACCENT : (hover ? 0xFF5A6A78 : 0xFF2A3440));

        // thumbnail (head)
        int thumbSize = 40;
        int thumbX = x + (CARD_W - thumbSize) / 2;
        int thumbY = y + 8;
        Draw.fill(g, thumbX - 2, thumbY - 2, thumbX + thumbSize + 2, thumbY + thumbSize + 2, 0xFF0D1117);
        renderThumbnail(g, thumbX, thumbY, thumbSize, entry);

        // name
        String name = trim(entry.name == null ? "Skin" : entry.name, CARD_W - 8);
        Draw.drawString(g, this.font, name, x + (CARD_W - this.font.width(name)) / 2, y + 56, COLOR_TEXT, true);

        // model tag
        String model = entry.isSlim() ? "Slim" : "Classic";
        int tagW = this.font.width(model) + 6;
        int tagX = x + (CARD_W - tagW) / 2;
        int tagY = y + 70;
        Draw.fill(g, tagX, tagY, tagX + tagW, tagY + 12, entry.isSlim() ? 0xFF3B2F5C : 0xFF2F4A3B);
        Draw.drawString(g, this.font, model, tagX + 3, tagY + 2, 0xFFE6EDF3, true);

        if (active) {
            String sel = "✓";
            Draw.drawString(g, this.font, sel, x + CARD_W - 10, y + 4, 0xFF4ADE80, true);
        }
    }

    //? if >=1.20.1 {
    private void renderThumbnail(GuiGraphics g, int x, int y, int size, SkinEntry entry) {
    //?} else {
    /*private void renderThumbnail(PoseStack g, int x, int y, int size, SkinEntry entry) {*/
    //?}
        // try to render head from skin texture
        File file = JoinifySkinLibrary.resolveFile(entry);
        String key = "lib_" + (entry.id == null ? "unknown" : entry.id);
        boolean ok = false;
        if (file != null && file.isFile()) {
            // only register if not already cached
            if (!JoinifySkinManager.hasSkin(key)) {
                JoinifySkinManager.ValidationResult vr = JoinifySkinManager.validateAndEncodeFile(file);
                if (vr.valid) {
                    ok = JoinifySkinManager.applySkin(key, vr.base64, entry.safeModel());
                }
            } else {
                ok = true;
            }
        }
        if (ok) {
            //? if >=1.21.9 {
            Identifier tex = JoinifySkinManager.getTextureId(key);
            //?} else {
            /*ResourceLocation tex = JoinifySkinManager.getTextureId(key);*/
            //?}
            if (tex != null) {
                blitSkin(g, tex, x, y, size, size, 8, 8, 8, 8, 64, 64);
                blitSkin(g, tex, x - 2, y - 2, size + 4, size + 4, 40, 8, 8, 8, 64, 64);
                return;
            }
        }
        // fallback
        Draw.fill(g, x + 6, y + 6, x + size - 6, y + size - 6, 0xFF6E7681);
    }

    //? if >=1.21.9 {
    private void blitSkin(GuiGraphics g, Identifier tex, int x, int y, int w, int h,
                          int u, int v, int regionW, int regionH, int texW, int texH) {
        try {
            g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, tex, x, y, (float) u, (float) v, w, h, regionW, regionH, texW, texH);
        } catch (Throwable t) {
        }
    }
    //?} elif >=1.20.1 {
    /*private void blitSkin(GuiGraphics g, ResourceLocation tex, int x, int y, int w, int h,
                          int u, int v, int regionW, int regionH, int texW, int texH) {
        g.blit(tex, x, y, w, h, (float) u, (float) v, regionW, regionH, texW, texH);
    }*/
    //?} else {
    /*private void blitSkin(PoseStack g, ResourceLocation tex, int x, int y, int w, int h,
                          int u, int v, int regionW, int regionH, int texW, int texH) {
        com.mojang.blaze3d.systems.RenderSystem.setShaderTexture(0, tex);
        GuiComponent.blit(g, x, y, (int) u, (int) v, w, h, regionW, regionH, texW, texH);
    }*/
    //?}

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
    private void drawInputBox(GuiGraphics g, int x, int y, int w, int h, String value, boolean focused) {
    //?} else {
    /*private void drawInputBox(PoseStack g, int x, int y, int w, int h, String value, boolean focused) {*/
    //?}
        int border = focused ? COLOR_ACCENT : 0xFF3A4552;
        Draw.fill(g, x, y, x + w, y + h, 0xFF0D1117);
        Draw.fill(g, x, y, x + w, y + 1, border);
        Draw.fill(g, x, y + h - 1, x + w, y + h, border);
        Draw.fill(g, x, y, x + 1, y + h, border);
        Draw.fill(g, x + w - 1, y, x + w, y + h, border);
        String shown = value == null ? "" : value;
        if (focused && (System.currentTimeMillis() / 500L) % 2L == 0L) {
            shown = shown + "_";
        }
        Draw.drawString(g, this.font, trim(shown, w - 8), x + 4, y + (h - 8) / 2, COLOR_TEXT, true);
    }

    //? if >=1.20.1 {
    private void drawButton(GuiGraphics g, int mouseX, int mouseY, int x, int y, int w, int h, Component label, boolean active) {
    //?} else {
    /*private void drawButton(PoseStack g, int mouseX, int mouseY, int x, int y, int w, int h, Component label, boolean active) {*/
    //?}
        boolean hover = isHovering(mouseX, mouseY, x, y, w, h);
        int bg = active ? 0xFF1E3A3A : (hover ? COLOR_BUTTON_HOVER : COLOR_BUTTON);
        Draw.fill(g, x, y, x + w, y + h, bg);
        drawBorder(g, x, y, w, h, active ? COLOR_ACCENT : 0xFF3A4552);
        int tw = this.font.width(label);
        Draw.drawString(g, this.font, label, x + (w - tw) / 2, y + (h - 8) / 2, active ? COLOR_ACCENT : (hover ? COLOR_ACCENT : COLOR_TEXT), true);
    }

    //? if >=1.20.1 {
    private void drawDangerButton(GuiGraphics g, int mouseX, int mouseY, int x, int y, int w, int h, Component label) {
    //?} else {
    /*private void drawDangerButton(PoseStack g, int mouseX, int mouseY, int x, int y, int w, int h, Component label) {*/
    //?}
        boolean hover = isHovering(mouseX, mouseY, x, y, w, h);
        int bg = hover ? 0xFF4A2323 : COLOR_BUTTON;
        Draw.fill(g, x, y, x + w, y + h, bg);
        drawBorder(g, x, y, w, h, hover ? COLOR_DANGER : 0xFF3A4552);
        int tw = this.font.width(label);
        Draw.drawString(g, this.font, label, x + (w - tw) / 2, y + (h - 8) / 2, hover ? COLOR_DANGER : COLOR_TEXT, true);
    }

    private boolean isHovering(int mouseX, int mouseY, int x, int y, int w, int h) {
        return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
    }

    private String trim(String text, int maxWidth) {
        if (text == null) return "";
        if (maxWidth <= 0) return "";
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

    private SkinEntry getSelected() {
        if (selectedId == null || selectedId.isEmpty()) return null;
        return JoinifySkinLibrary.getById(selectedId);
    }

    //? if >=1.21.9 {
    @Override
    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        if (handleMouseClicked(event.x(), event.y(), event.button())) {
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
        if (event.button() == 0) {
            draggingPreview = false;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double dragX, double dragY) {
        if (draggingPreview && event.button() == 0) {
            previewYaw = previewYawAtDrag + (float) (event.x() - dragStartX) * 1.5f;
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }
    //?} else {
    /*@Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (handleMouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0) {
            draggingPreview = false;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (draggingPreview && button == 0) {
            previewYaw = previewYawAtDrag + (float) (mouseX - dragStartX) * 1.5f;
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }*/
    //?}

    //? if >=1.21.1 {
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (handleMouseScrolled(mouseX, mouseY, verticalAmount)) {
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }
    //?} else {
    /*@Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (handleMouseScrolled(mouseX, mouseY, delta)) {
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }*/
    //?}

    private boolean handleMouseScrolled(double mouseX, double mouseY, double delta) {
        int contentTop = HEADER_H + PADDING;
        int contentBottom = this.height - PADDING - 18;
        int leftW = Math.max(180, Math.min(320, this.width / 3));
        int rightX = PADDING + leftW + PADDING;
        int rightW = this.width - rightX - PADDING;
        int panelH = contentBottom - contentTop;
        if (mouseX >= rightX && mouseX < rightX + rightW && mouseY >= contentTop && mouseY < contentTop + panelH) {
            scroll -= (int) (delta * 20);
            if (scroll < 0) scroll = 0;
            return true;
        }
        return false;
    }

    private boolean handleMouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) return false;
        int mx = (int) mouseX;
        int my = (int) mouseY;

        // close
        int closeX = this.width - PADDING - 12;
        if (isHovering(mx, my, closeX - 2, 4, 16, 16)) {
            onClose();
            return true;
        }

        int contentTop = HEADER_H + PADDING;
        int contentBottom = this.height - PADDING - 18;
        int leftW = Math.max(180, Math.min(320, this.width / 3));
        int leftX = PADDING;
        int rightX = leftX + leftW + PADDING;
        int rightW = this.width - rightX - PADDING;
        int panelH = contentBottom - contentTop;

        // Left panel controls
        if (mx >= leftX && mx < leftX + leftW && my >= contentTop && my < contentTop + panelH) {
            if (handleLeftPanelClick(mx, my, leftX, contentTop, leftW, panelH)) {
                return true;
            }
        }

        // Right panel
        if (mx >= rightX && mx < rightX + rightW && my >= contentTop && my < contentTop + panelH) {
            if (handleRightPanelClick(mx, my, rightX, contentTop, rightW, panelH)) {
                return true;
            }
        }
        return false;
    }

    private boolean handleLeftPanelClick(int mx, int my, int x, int y, int w, int h) {
        // preview drag area
        int previewTop = y + 24;
        int previewBottom = y + h - 132;
        int previewH = Math.max(70, previewBottom - previewTop);
        if (isHovering(mx, my, x + 6, previewTop, w - 12, previewH)) {
            draggingPreview = true;
            dragStartX = mx;
            previewYawAtDrag = previewYaw;
            nameFocused = false;
            return true;
        }

        // name input + rename
        int nameLabelY = previewTop + previewH + 32;
        int nameInputY = nameLabelY + 10;
        int renameW = 52;
        int inputW = w - 16 - renameW - 4;
        if (isHovering(mx, my, x + 8, nameInputY, inputW, 16)) {
            nameFocused = true;
            return true;
        }
        if (isHovering(mx, my, x + 8 + inputW + 4, nameInputY - 1, renameW, 18)) {
            renameSelectedSkin();
            return true;
        }

        int btnY = nameInputY + 22;
        int btnW = (w - 24) / 2;
        // Classic
        if (isHovering(mx, my, x + 8, btnY, btnW, 18)) {
            setSelectedModel("default");
            return true;
        }
        // Slim
        if (isHovering(mx, my, x + 8 + btnW + 8, btnY, btnW, 18)) {
            setSelectedModel("slim");
            return true;
        }

        int btnY2 = btnY + 24;
        // Apply / Equip
        if (isHovering(mx, my, x + 8, btnY2, btnW, 18)) {
            applySelectedSkin();
            return true;
        }
        // Delete
        if (isHovering(mx, my, x + 8 + btnW + 8, btnY2, btnW, 18)) {
            deleteSelectedSkin();
            return true;
        }

        int btnY3 = btnY2 + 24;
        // Open folder
        if (isHovering(mx, my, x + 8, btnY3, w - 16, 18)) {
            openSkinsFolder();
            return true;
        }

        nameFocused = false;
        return false;
    }

    private boolean handleRightPanelClick(int mx, int my, int x, int y, int w, int h) {
        int gridTop = y + 24;
        int gridBottom = y + h - 30;
        int gridH = Math.max(40, gridBottom - gridTop);
        int cols = Math.max(1, (w - 16 + CARD_GAP) / (CARD_W + CARD_GAP));

        for (int i = 0; i < skins.size() + 1; i++) {
            int row = i / cols;
            int col = i % cols;
            int cardX = x + 8 + col * (CARD_W + CARD_GAP);
            int cardY = gridTop + row * (CARD_H + CARD_GAP) - scroll;
            if (cardY + CARD_H < gridTop || cardY > gridBottom) continue;
            if (!isHovering(mx, my, cardX, cardY, CARD_W, CARD_H)) continue;

            if (i == skins.size()) {
                addSkinFromPicker();
            } else {
                selectSkin(skins.get(i));
            }
            return true;
        }

        // bottom buttons
        if (isHovering(mx, my, x + 8, y + h - 24, 100, 18)) {
            addSkinFromPicker();
            return true;
        }
        if (isHovering(mx, my, x + 114, y + h - 24, 80, 18)) {
            reloadSkins();
            setStatus(JoinifyTexts.tr("joinify.wardrobe.refreshed").getString(), false);
            return true;
        }
        return false;
    }

    private void selectSkin(SkinEntry entry) {
        if (entry == null || entry.id == null) return;
        selectedId = entry.id;
        skinNameInput = entry.name == null ? "" : entry.name;
        nameFocused = false;
        setStatus(JoinifyTexts.tr("joinify.wardrobe.selected", entry.name).getString(), false);
        // Preview: apply locally (so 3D player model reflects it in-game)
        previewSelectedSkin();
    }

    private void previewSelectedSkin() {
        SkinEntry entry = getSelected();
        if (entry == null) return;
        File file = JoinifySkinLibrary.resolveFile(entry);
        if (file == null || !file.isFile()) {
            setStatus(JoinifyTexts.tr("joinify.skin.error.file").getString(), true);
            return;
        }
        JoinifySkinManager.ValidationResult vr = JoinifySkinManager.validateAndEncodeFile(file);
        if (!vr.valid) {
            setStatus(JoinifyTexts.tr(vr.errorKey).getString(), true);
            return;
        }
        String username = AuthManager.getUsername();
        if (username != null && !username.isBlank()) {
            JoinifySkinManager.applySkin(username, vr.base64, entry.safeModel());
            previewChanged = true;
        }
    }

    private void setSelectedModel(String model) {
        SkinEntry entry = getSelected();
        if (entry == null) {
            // no selection; just toggle local preference for next add
            setStatus(JoinifyTexts.tr("joinify.wardrobe.select_first").getString(), true);
            return;
        }
        String normalized = "slim".equalsIgnoreCase(model) ? "slim" : "default";
        JoinifySkinLibrary.updateModel(entry.id, normalized);
        entry.model = normalized;
        setStatus(JoinifyTexts.tr("joinify.status.skin_model",
                JoinifyTexts.tr("slim".equals(normalized) ? "joinify.ui.skin.model.slim" : "joinify.ui.skin.model.classic")).getString(), false);
        previewSelectedSkin();
    }

    private void applySelectedSkin() {
        SkinEntry entry = getSelected();
        if (entry == null) {
            setStatus(JoinifyTexts.tr("joinify.wardrobe.select_first").getString(), true);
            return;
        }
        File file = JoinifySkinLibrary.resolveFile(entry);
        if (file == null || !file.isFile()) {
            setStatus(JoinifyTexts.tr("joinify.skin.error.file").getString(), true);
            return;
        }
        JoinifySkinManager.ValidationResult vr = JoinifySkinManager.validateAndEncodeFile(file);
        if (!vr.valid) {
            setStatus(JoinifyTexts.tr(vr.errorKey).getString(), true);
            return;
        }
        String username = AuthManager.getUsername();
        String model = entry.safeModel();
        String name = skinNameInput == null || skinNameInput.trim().isEmpty() ? entry.name : skinNameInput.trim();
        if (!name.equals(entry.name)) {
            JoinifySkinLibrary.rename(entry.id, name);
            entry.name = name;
        }
        if (username != null && !username.isBlank()) {
            JoinifySkinManager.applySkin(username, vr.base64, model);
        }
        boolean sent = JoinifySocketClient.sendUpdateSkin(entry.id, entry.name, vr.base64, model);
        appliedToServer = true;
        previewChanged = false;
        // Persist active skin selection
        JoinifySkinLibrary.setActiveSkinIdAndSave(entry.id);
        // update original so closing doesn't revert
        originalHadSkin = true;
        originalBase64 = vr.base64;
        originalModel = model;
        if (sent) {
            setStatus(JoinifyTexts.tr("joinify.wardrobe.applied", entry.name).getString(), false);
        } else {
            setStatus(JoinifyTexts.tr("joinify.status.skin_local_only", entry.name).getString(), true);
        }
    }

    private void renameSelectedSkin() {
        SkinEntry entry = getSelected();
        if (entry == null) {
            setStatus(JoinifyTexts.tr("joinify.wardrobe.select_first").getString(), true);
            return;
        }
        String name = skinNameInput == null ? "" : skinNameInput.trim();
        if (name.isEmpty()) {
            setStatus("Nama skin tidak boleh kosong", true);
            return;
        }
        JoinifySkinLibrary.rename(entry.id, name);
        entry.name = name;
        JoinifySocketClient.sendWardrobeRename(entry.id, name);
        reloadSkins();
        selectedId = entry.id;
        skinNameInput = name;
        setStatus("Nama skin diperbarui: " + name, false);
    }

    private void deleteSelectedSkin() {
        SkinEntry entry = getSelected();
        if (entry == null) {
            setStatus(JoinifyTexts.tr("joinify.wardrobe.select_first").getString(), true);
            return;
        }
        String name = entry.name;
        boolean ok = JoinifySkinLibrary.deleteSkin(entry.id);
        if (ok) {
            JoinifySocketClient.sendWardrobeDelete(entry.id);
            JoinifySkinManager.clearSkin("lib_" + entry.id);
            selectedId = "";
            skinNameInput = "";
            reloadSkins();
            // revert preview to original if we had previewed the deleted one
            revertToOriginal();
            setStatus(JoinifyTexts.tr("joinify.wardrobe.deleted", name).getString(), false);
        } else {
            setStatus(JoinifyTexts.tr("joinify.wardrobe.delete_failed").getString(), true);
        }
    }

    private void addSkinFromPicker() {
        File picked = SkinFilePicker.pickSkinFile(this.minecraft);
        if (picked == null) {
            setStatus(JoinifyTexts.tr("joinify.status.skin_pick_cancelled").getString(), false);
            return;
        }
        JoinifySkinManager.ValidationResult vr = JoinifySkinManager.validateAndEncodeFile(picked);
        if (!vr.valid) {
            setStatus(JoinifyTexts.tr(vr.errorKey).getString(), true);
            return;
        }
        // Default to current selected model or "default"
        String model = "default";
        SkinEntry current = getSelected();
        if (current != null) {
            model = current.safeModel();
        }
        SkinEntry added = JoinifySkinLibrary.addSkin(picked, model);
        if (added == null) {
            setStatus(JoinifyTexts.tr("joinify.wardrobe.add_failed").getString(), true);
            return;
        }
        String desiredName = skinNameInput == null ? "" : skinNameInput.trim();
        if (!desiredName.isEmpty()) {
            JoinifySkinLibrary.rename(added.id, desiredName);
            added.name = desiredName;
        }
        reloadSkins();
        selectedId = added.id;
        skinNameInput = added.name == null ? "" : added.name;
        previewSelectedSkin();
        JoinifySocketClient.sendWardrobeAdd(added.id, added.name, vr.base64, added.safeModel());
        setStatus(JoinifyTexts.tr("joinify.wardrobe.added", added.name).getString(), false);
    }

    private void openSkinsFolder() {
        File dir = JoinifySkinLibrary.getSkinsDirectory();
        try {
            if (!dir.exists()) {
                //noinspection ResultOfMethodCallIgnored
                dir.mkdirs();
            }
            if (java.awt.Desktop.isDesktopSupported()) {
                java.awt.Desktop.getDesktop().open(dir);
            }
            setStatus(JoinifyTexts.tr("joinify.wardrobe.opened_folder").getString(), false);
        } catch (Exception e) {
            setStatus(JoinifyTexts.tr("joinify.wardrobe.open_folder_failed").getString(), true);
        }
    }

    private void revertToOriginal() {
        String username = AuthManager.getUsername();
        if (username == null || username.isBlank()) return;
        if (originalHadSkin && originalBase64 != null && !originalBase64.isEmpty()) {
            JoinifySkinManager.applySkin(username, originalBase64, originalModel);
        } else {
            JoinifySkinManager.clearSkin(username);
        }
        previewChanged = false;
    }

    private void setStatus(String text, boolean error) {
        this.statusText = text;
        this.statusError = error;
    }

    //? if >=1.21.9 {
    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        if (handleKeyPressed(event.key())) {
            return true;
        }
        return super.keyPressed(event);
    }
    //?} else {
    /*@Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (handleKeyPressed(keyCode)) {
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }*/
    //?}

    private boolean handleKeyPressed(int keyCode) {
        if (nameFocused) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                nameFocused = false;
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                renameSelectedSkin();
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_BACKSPACE && !skinNameInput.isEmpty()) {
                skinNameInput = skinNameInput.substring(0, skinNameInput.length() - 1);
                return true;
            }
            return keyCode != GLFW.GLFW_KEY_ESCAPE;
        }
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            onClose();
            return true;
        }
        return false;
    }

    //? if >=1.21.9 {
    @Override
    public boolean charTyped(net.minecraft.client.input.CharacterEvent event) {
        if (handleCharTyped((char) event.codepoint())) {
            return true;
        }
        return super.charTyped(event);
    }
    //?} else {
    /*@Override
    public boolean charTyped(char chr, int modifiers) {
        if (handleCharTyped(chr)) {
            return true;
        }
        return super.charTyped(chr, modifiers);
    }*/
    //?}

    private boolean handleCharTyped(char chr) {
        if (!nameFocused) return false;
        if (skinNameInput.length() >= 32) return true;
        if (Character.isISOControl(chr)) return true;
        skinNameInput += chr;
        return true;
    }

    @Override
    public void onClose() {
        if (previewChanged && !appliedToServer) {
            revertToOriginal();
        }
        if (this.minecraft != null) {
            this.minecraft.setScreen(this.parent);
        }
    }
}
