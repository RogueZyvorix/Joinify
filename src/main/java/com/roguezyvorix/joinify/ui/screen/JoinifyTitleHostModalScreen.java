package com.roguezyvorix.joinify.ui.screen;

import com.roguezyvorix.joinify.ui.JoinifyTexts;
import com.mojang.blaze3d.platform.NativeImage;
import com.roguezyvorix.joinify.Joinify;
import com.roguezyvorix.joinify.net.JoinifyAutoHost;
import net.minecraft.client.Minecraft;
//? if >=1.20.1 {
import net.minecraft.client.gui.GuiGraphics;
//?} else {
/*import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.GuiComponent;*/
//?}
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import com.roguezyvorix.joinify.ui.render.Draw;
import org.lwjgl.glfw.GLFW;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

//? if >=1.21.9 {
import net.minecraft.resources.Identifier;
//?} else {
/*import net.minecraft.resources.ResourceLocation;*/
//?}

import net.minecraft.world.level.storage.LevelSummary;

public class JoinifyTitleHostModalScreen extends Screen {
    private static final int STEP1_W = 320;
    private static final int STEP1_H = 260;
    private static final int STEP2_W = 280;
    private static final int STEP2_H = 195;
    private static final int ROW_H = 32;
    private static final int ICON_SIZE = 24;

    private final Screen parent;
    private final List<WorldEntry> worlds = new ArrayList<>();
    private final Map<String, Object> iconTextures = new HashMap<>();
    private int selectedWorld = -1;
    private int scroll = 0;
    private int step = 1;

    private int hostGameModeIndex = 0;
    private boolean hostAllowCheats = false;
    private boolean hostOnlineMode = false;
    private String hostPort = "25565";
    private boolean portFocused = false;
    private String status = "";
    private boolean statusError = false;
    private boolean loadingWorlds = true;

    private static final class WorldEntry {
        final String id;
        final String name;
        final String modeLabel;
        final Object iconId; // Identifier/ResourceLocation or null
        WorldEntry(String id, String name, String modeLabel, Object iconId) {
            this.id = id; this.name = name; this.modeLabel = modeLabel; this.iconId = iconId;
        }
    }

    public JoinifyTitleHostModalScreen(Screen parent) {
        super(JoinifyTexts.tr("joinify.title_host.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        loadWorlds();
    }

    private void loadWorlds() {
        worlds.clear();
        loadingWorlds = true;
        status = "";
        statusError = false;
        try {
            Minecraft mc = Minecraft.getInstance();
            var source = mc.getLevelSource();
            //? if <=1.18.2 {
            /*List<LevelSummary> summaries = source.getLevelList();*/
            //?} else {
            var candidates = source.findLevelCandidates();
            List<LevelSummary> summaries = source.loadLevelSummaries(candidates).join();
            //?}
            for (LevelSummary s : summaries) {
                String id = s.getLevelId();
                String name = s.getLevelName();
                if (id == null || id.isBlank()) continue;
                if (name == null || name.isBlank()) name = id;
                String mode = safeGameModeName(s);
                Object iconId = loadWorldIcon(mc, s, id);
                worlds.add(new WorldEntry(id, name, mode, iconId));
            }
            if (!worlds.isEmpty() && selectedWorld < 0) {
                selectedWorld = 0;
            }
        } catch (Exception e) {
            status = JoinifyTexts.tr("joinify.title_host.load_failed").getString();
            statusError = true;
        }
        loadingWorlds = false;
    }

    private String safeGameModeName(LevelSummary s) {
        try {
            //? if >=1.21.1 {
            return s.getGameMode().getLongDisplayName().getString();
            //?} else {
            /*return s.getGameMode().getLongDisplayName().getString();*/
            //?}
        } catch (Exception e) {
            return "";
        }
    }

    private Object loadWorldIcon(Minecraft mc, LevelSummary summary, String levelId) {
        try {
            if (iconTextures.containsKey(levelId)) {
                return iconTextures.get(levelId);
            }

            Path iconPath = null;
            try {
                // LevelSummary.getIcon() (path/icon.png for this world) across supported versions.
                //? if <=1.18.2 {
                /*iconPath = summary.getIcon().toPath();*/
                //?} else {
                iconPath = summary.getIcon();
                //?}
            } catch (Throwable ignored) {
            }

            if (iconPath == null) {
                //? if >=1.21.1 {
                Path baseDir = mc.getLevelSource().getBaseDir();
                //?} else {
                /*Path baseDir = mc.getLevelSource().getBaseDir();*/
                //?}
                iconPath = baseDir.resolve(levelId).resolve("icon.png");
            }

            if (!Files.isRegularFile(iconPath)) {
                return null;
            }

            try (InputStream in = Files.newInputStream(iconPath)) {
                NativeImage img = NativeImage.read(in);
                String safe = levelId.replaceAll("[^a-zA-Z0-9_.-]", "_").toLowerCase();
                //? if >=1.21.9 {
                Identifier id = Identifier.fromNamespaceAndPath(Joinify.MOD_ID, "worldicons/" + safe);
                DynamicTexture tex = new DynamicTexture(() -> "joinify-world-icon-" + safe, img);
                mc.getTextureManager().register(id, tex);
                iconTextures.put(levelId, id);
                return id;
                //?} else if <=1.18.2 {
                /*ResourceLocation id = new ResourceLocation(Joinify.MOD_ID, "worldicons/" + safe);
                DynamicTexture tex = new DynamicTexture(img);
                mc.getTextureManager().register(id, tex);
                iconTextures.put(levelId, id);
                return id;*/
                //?} else {
                /*ResourceLocation id = ResourceLocation.tryBuild(Joinify.MOD_ID, "worldicons/" + safe);
                if (id == null) {
                    img.close();
                    return null;
                }
                DynamicTexture tex = new DynamicTexture(img);
                mc.getTextureManager().register(id, tex);
                iconTextures.put(levelId, id);
                return id;*/
                //?}
            }
        } catch (Exception e) {
            return null;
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

        int modalW = Math.min(step == 1 ? STEP1_W : STEP2_W, this.width - 40);
        int modalH = Math.min(step == 1 ? STEP1_H : STEP2_H, this.height - 40);
        int x = (this.width - modalW) / 2;
        int y = (this.height - modalH) / 2;

        // 2) modal box
        drawPanel(g, x, y, modalW, modalH);

        // 3) widgets (none)
        super.render(g, mouseX, mouseY, delta);

        // 4) labels/content on top
        if (step == 1) {
            renderStep1(g, mouseX, mouseY, x, y, modalW, modalH);
        } else {
            renderStep2(g, mouseX, mouseY, x, y, modalW, modalH);
        }
    }

    //? if >=1.20.1 {
    private void renderStep1(GuiGraphics g, int mouseX, int mouseY, int x, int y, int modalW, int modalH) {
    //?} else {
    /*private void renderStep1(PoseStack g, int mouseX, int mouseY, int x, int y, int modalW, int modalH) {*/
    //?}
        Draw.drawString(g, this.font, JoinifyTexts.tr("joinify.title_host.select_world_title"), x + 10, y + 10, 0xFF2DD4A8, true);
        Draw.drawString(g, this.font, JoinifyTexts.tr("joinify.title_host.step1_sub"), x + 10, y + 22, 0xFF9AA7B2, true);

        int listTop = y + 38;
        int listBottom = y + modalH - 34;
        int listH = listBottom - listTop;
        Draw.fill(g, x + 10, listTop, x + modalW - 10, listBottom, 0xFF0D1117);
        drawBorder(g, x + 10, listTop, modalW - 20, listH, 0xFF2A3440);

        if (loadingWorlds) {
            Draw.drawString(g, this.font, JoinifyTexts.tr("joinify.title_host.loading"), x + 16, listTop + 10, 0xFF9AA7B2, true);
        } else if (worlds.isEmpty()) {
            Draw.drawString(g, this.font, JoinifyTexts.tr("joinify.title_host.no_worlds"), x + 16, listTop + 10, 0xFF9AA7B2, true);
        } else {
            int rowY = listTop + 4 - scroll;
            for (int i = 0; i < worlds.size(); i++) {
                WorldEntry w = worlds.get(i);
                if (rowY + ROW_H < listTop) { rowY += ROW_H; continue; }
                if (rowY > listBottom - 4) break;
                boolean selected = i == selectedWorld;
                boolean hover = mouseX >= x + 12 && mouseX < x + modalW - 12 && mouseY >= rowY && mouseY < rowY + ROW_H - 2;
                int bg = selected ? 0xFF1F3A3A : (hover ? 0xFF1F2D36 : 0x00000000);
                if (bg != 0) Draw.fill(g, x + 12, rowY, x + modalW - 12, rowY + ROW_H - 2, bg);
                if (selected) Draw.fill(g, x + 12, rowY, x + 14, rowY + ROW_H - 2, 0xFF2DD4A8);

                int iconX = x + 18;
                int iconY = rowY + (ROW_H - 2 - ICON_SIZE) / 2;
                drawWorldIcon(g, w, iconX, iconY, ICON_SIZE);

                int textX = iconX + ICON_SIZE + 8;
                int nameY = rowY + 4;
                int subY = rowY + 16;
                Draw.drawString(g, this.font, trim(w.name, modalW - (textX - x) - 18), textX, nameY, 0xFFFFFFFF, true);
                String sub = w.id + (w.modeLabel == null || w.modeLabel.isBlank() ? "" : " • " + w.modeLabel);
                Draw.drawString(g, this.font, trim(sub, modalW - (textX - x) - 18), textX, subY, 0xFFAAAAAA, true);

                rowY += ROW_H;
            }
        }

        if (status != null && !status.isEmpty()) {
            Draw.drawString(g, this.font, trim(status, modalW - 24), x + 10, y + modalH - 30, statusError ? 0xFFFF6B6B : 0xFF9AA7B2, true);
        }

        int btnY = y + modalH - 24;
        drawButton(g, mouseX, mouseY, x + 10, btnY, 80, 18, JoinifyTexts.tr("joinify.ui.cancel"), false);
        drawButton(g, mouseX, mouseY, x + modalW - 10 - 80, btnY, 80, 18, JoinifyTexts.tr("joinify.title_host.next"), false);
    }

    //? if >=1.20.1 {
    private void renderStep2(GuiGraphics g, int mouseX, int mouseY, int x, int y, int modalW, int modalH) {
    //?} else {
    /*private void renderStep2(PoseStack g, int mouseX, int mouseY, int x, int y, int modalW, int modalH) {*/
    //?}
        Draw.drawString(g, this.font, JoinifyTexts.tr("joinify.title_host.settings_title"), x + 10, y + 10, 0xFF2DD4A8, true);
        String selectedName = (selectedWorld >= 0 && selectedWorld < worlds.size()) ? worlds.get(selectedWorld).name : "";
        Draw.drawString(g, this.font, trim(selectedName, modalW - 20), x + 10, y + 22, 0xFF9AA7B2, true);

        int rowY = y + 42;
        int labelX = x + 12;
        int valueX = x + 118;
        int valueW = modalW - (valueX - x) - 12;

        Draw.drawString(g, this.font, JoinifyTexts.tr("joinify.ui.host_world.game_mode"), labelX, rowY + 5, 0xFF9AA7B2, true);
        drawButton(g, mouseX, mouseY, valueX, rowY, valueW, 18, JoinifyTexts.tr(gameModeKey(hostGameModeIndex)), false);
        rowY += 24;
        Draw.drawString(g, this.font, JoinifyTexts.tr("joinify.ui.host_world.allow_cheats"), labelX, rowY + 5, 0xFF9AA7B2, true);
        drawButton(g, mouseX, mouseY, valueX, rowY, valueW, 18, hostAllowCheats ? JoinifyTexts.tr("joinify.ui.on") : JoinifyTexts.tr("joinify.ui.off"), false);
        rowY += 24;
        Draw.drawString(g, this.font, JoinifyTexts.tr("joinify.ui.host_world.online_mode"), labelX, rowY + 5, 0xFF9AA7B2, true);
        drawButton(g, mouseX, mouseY, valueX, rowY, valueW, 18, hostOnlineMode ? JoinifyTexts.tr("joinify.ui.online_mode.premium") : JoinifyTexts.tr("joinify.ui.online_mode.offline"), false);
        rowY += 24;
        Draw.drawString(g, this.font, JoinifyTexts.tr("joinify.ui.host_world.port"), labelX, rowY + 5, 0xFF9AA7B2, true);
        drawInput(g, valueX, rowY, valueW, 18, hostPort, portFocused);

        if (status != null && !status.isEmpty()) {
            Draw.drawString(g, this.font, trim(status, modalW - 24), x + 10, y + modalH - 42, statusError ? 0xFFFF6B6B : 0xFF9AA7B2, true);
        }

        int btnY = y + modalH - 28;
        drawButton(g, mouseX, mouseY, x + 10, btnY, 80, 18, JoinifyTexts.tr("joinify.title_host.back"), false);
        drawButton(g, mouseX, mouseY, x + modalW - 10 - 100, btnY, 100, 18, JoinifyTexts.tr("joinify.title_host.host_world"), false);
    }

    //? if >=1.20.1 {
    private void drawWorldIcon(GuiGraphics g, WorldEntry w, int x, int y, int size) {
    //?} else {
    /*private void drawWorldIcon(PoseStack g, WorldEntry w, int x, int y, int size) {*/
    //?}
        Object iconId = w.iconId;
        if (iconId != null) {
            //? if >=1.21.9 {
            Identifier tex = (Identifier) iconId;
            g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, tex, x, y, 0.0f, 0.0f, size, size, 64, 64, 64, 64);
            //?} else if >=1.20.1 {
            /*ResourceLocation tex = (ResourceLocation) iconId;
            g.blit(tex, x, y, size, size, 0.0f, 0.0f, 64, 64, 64, 64);*/
            //?} else {
            /*ResourceLocation tex = (ResourceLocation) iconId;
            com.mojang.blaze3d.systems.RenderSystem.setShaderTexture(0, tex);
            GuiComponent.blit(g, x, y, 0, 0, size, size, 64, 64);*/
            //?}
            return;
        }
        // default icon
        //? if >=1.21.9 {
        Identifier def = Identifier.withDefaultNamespace("textures/misc/unknown_server.png");
        g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, def, x, y, 0.0f, 0.0f, size, size, 64, 64, 64, 64);
        //?} else if >=1.20.1 {
        /*ResourceLocation def = ResourceLocation.tryBuild("minecraft", "textures/misc/unknown_server.png");
        if (def != null) {
            g.blit(def, x, y, size, size, 0.0f, 0.0f, 64, 64, 64, 64);
        }*/
        //?} else {
        /*ResourceLocation def = new ResourceLocation("minecraft", "textures/misc/unknown_server.png");
        com.mojang.blaze3d.systems.RenderSystem.setShaderTexture(0, def);
        GuiComponent.blit(g, x, y, 0, 0, size, size, 64, 64);*/
        //?}
    }

    //? if >=1.21.9 {
    @Override
    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        if (handleMouseClicked(event.x(), event.y(), event.button())) return true;
        return super.mouseClicked(event, doubleClick);
    }
    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        if (handleKeyPressed(event.key())) return true;
        return super.keyPressed(event);
    }
    @Override
    public boolean charTyped(net.minecraft.client.input.CharacterEvent event) {
        if (handleCharTyped((char) event.codepoint())) return true;
        return super.charTyped(event);
    }
    //?} else {
    /*@Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (handleMouseClicked(mouseX, mouseY, button)) return true;
        return super.mouseClicked(mouseX, mouseY, button);
    }
    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (handleKeyPressed(keyCode)) return true;
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
    @Override
    public boolean charTyped(char chr, int modifiers) {
        if (handleCharTyped(chr)) return true;
        return super.charTyped(chr, modifiers);
    }*/
    //?}

    //? if >=1.21.1 {
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (handleScroll(mouseX, mouseY, verticalAmount)) return true;
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }
    //?} else {
    /*@Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (handleScroll(mouseX, mouseY, delta)) return true;
        return super.mouseScrolled(mouseX, mouseY, delta);
    }*/
    //?}

    private boolean handleScroll(double mouseX, double mouseY, double delta) {
        if (step != 1) return false;
        int modalW = Math.min(STEP1_W, this.width - 40);
        int modalH = Math.min(STEP1_H, this.height - 40);
        int x = (this.width - modalW) / 2;
        int y = (this.height - modalH) / 2;
        int listTop = y + 38;
        int listBottom = y + modalH - 34;
        int listH = listBottom - listTop;
        if (mouseX >= x + 10 && mouseX <= x + modalW - 10 && mouseY >= listTop && mouseY <= listBottom) {
            scroll -= (int) (delta * 12);
            int max = Math.max(0, worlds.size() * ROW_H - listH + 6);
            if (scroll < 0) scroll = 0;
            if (scroll > max) scroll = max;
            return true;
        }
        return false;
    }

    private boolean handleMouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) return false;
        int mx = (int) mouseX;
        int my = (int) mouseY;
        if (step == 1) return handleStep1Click(mx, my);
        return handleStep2Click(mx, my);
    }

    private boolean handleStep1Click(int mx, int my) {
        int modalW = Math.min(STEP1_W, this.width - 40);
        int modalH = Math.min(STEP1_H, this.height - 40);
        int x = (this.width - modalW) / 2;
        int y = (this.height - modalH) / 2;
        int listTop = y + 38;
        int listBottom = y + modalH - 34;

        // list selection
        if (isHover(mx, my, x + 10, listTop, modalW - 20, listBottom - listTop)) {
            int rowY = listTop + 4 - scroll;
            for (int i = 0; i < worlds.size(); i++) {
                if (my >= rowY && my < rowY + ROW_H - 2 && rowY + ROW_H - 2 > listTop && rowY < listBottom) {
                    selectedWorld = i;
                    status = "";
                    statusError = false;
                    return true;
                }
                rowY += ROW_H;
            }
            return true;
        }

        int btnY = y + modalH - 24;
        if (isHover(mx, my, x + 10, btnY, 80, 18)) { onClose(); return true; }
        if (isHover(mx, my, x + modalW - 10 - 80, btnY, 80, 18)) {
            if (selectedWorld < 0 || selectedWorld >= worlds.size()) {
                status = JoinifyTexts.tr("joinify.title_host.select_world").getString();
                statusError = true;
                return true;
            }
            step = 2;
            status = "";
            statusError = false;
            portFocused = false;
            return true;
        }
        return false;
    }

    private boolean handleStep2Click(int mx, int my) {
        int modalW = Math.min(STEP2_W, this.width - 40);
        int modalH = Math.min(STEP2_H, this.height - 40);
        int x = (this.width - modalW) / 2;
        int y = (this.height - modalH) / 2;

        int rowY = y + 42;
        int valueX = x + 118;
        int valueW = modalW - (valueX - x) - 12;

        if (isHover(mx, my, valueX, rowY, valueW, 18)) { hostGameModeIndex = (hostGameModeIndex + 1) % 4; return true; }
        rowY += 24;
        if (isHover(mx, my, valueX, rowY, valueW, 18)) { hostAllowCheats = !hostAllowCheats; return true; }
        rowY += 24;
        if (isHover(mx, my, valueX, rowY, valueW, 18)) { hostOnlineMode = !hostOnlineMode; return true; }
        rowY += 24;
        if (isHover(mx, my, valueX, rowY, valueW, 18)) { portFocused = true; return true; } else { portFocused = false; }

        int btnY = y + modalH - 28;
        if (isHover(mx, my, x + 10, btnY, 80, 18)) { step = 1; status = ""; statusError = false; return true; }
        if (isHover(mx, my, x + modalW - 10 - 100, btnY, 100, 18)) { hostSelectedWorld(); return true; }
        return false;
    }

    private void hostSelectedWorld() {
        if (selectedWorld < 0 || selectedWorld >= worlds.size()) {
            status = JoinifyTexts.tr("joinify.title_host.select_world").getString();
            statusError = true;
            return;
        }
        int portNum;
        try {
            portNum = Integer.parseInt(hostPort == null ? "" : hostPort.trim());
        } catch (NumberFormatException e) {
            status = JoinifyTexts.tr("joinify.status.host_port_invalid").getString();
            statusError = true;
            return;
        }
        if (portNum < 1024 || portNum > 65535) {
            status = JoinifyTexts.tr("joinify.status.host_port_range").getString();
            statusError = true;
            return;
        }

        WorldEntry entry = worlds.get(selectedWorld);
        JoinifyAutoHost.setPending(hostGameModeIndex, hostAllowCheats, hostOnlineMode, portNum, true);

        Minecraft mc = Minecraft.getInstance();
        try {
            //? if >=1.21.1 {
            mc.createWorldOpenFlows().openWorld(entry.id, () -> mc.setScreen(this));
            //?} else if <=1.18.2 {
            /*mc.loadLevel(entry.id);*/
            //?} else {
            /*mc.createWorldOpenFlows().loadLevel(this, entry.id);*/
            //?}
        } catch (Exception e) {
            JoinifyAutoHost.clear();
            status = JoinifyTexts.tr("joinify.title_host.open_failed", String.valueOf(e.getMessage())).getString();
            statusError = true;
        }
    }

    private boolean handleKeyPressed(int keyCode) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            if (step == 2) { step = 1; status = ""; statusError = false; return true; }
            onClose();
            return true;
        }
        if (step == 2 && portFocused) {
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) { hostSelectedWorld(); return true; }
            if (keyCode == GLFW.GLFW_KEY_BACKSPACE && hostPort != null && !hostPort.isEmpty()) { hostPort = hostPort.substring(0, hostPort.length() - 1); return true; }
        }
        return false;
    }

    private boolean handleCharTyped(char chr) {
        if (step == 2 && portFocused) {
            if (hostPort == null) hostPort = "";
            if (hostPort.length() < 5 && chr >= '0' && chr <= '9') { hostPort += chr; return true; }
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
    private void drawButton(GuiGraphics g, int mouseX, int mouseY, int x, int y, int w, int h, Component label, boolean active) {
    //?} else {
    /*private void drawButton(PoseStack g, int mouseX, int mouseY, int x, int y, int w, int h, Component label, boolean active) {*/
    //?}
        boolean hover = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
        int bg = active ? 0xFF1E3A3A : (hover ? 0xFF2C3E4A : 0xFF22303A);
        Draw.fill(g, x, y, x + w, y + h, bg);
        drawBorder(g, x, y, w, h, active ? 0xFF2DD4A8 : 0xFF3A4552);
        int tw = this.font.width(label);
        Draw.drawString(g, this.font, label, x + (w - tw) / 2, y + (h - 8) / 2, hover ? 0xFF2DD4A8 : 0xFFE6EDF3, true);
    }

    //? if >=1.20.1 {
    private void drawInput(GuiGraphics g, int x, int y, int w, int h, String value, boolean focused) {
    //?} else {
    /*private void drawInput(PoseStack g, int x, int y, int w, int h, String value, boolean focused) {*/
    //?}
        int border = focused ? 0xFF2DD4A8 : 0xFF3A4552;
        Draw.fill(g, x, y, x + w, y + h, 0xFF0D1117);
        drawBorder(g, x, y, w, h, border);
        String shown = value == null ? "" : value;
        if (focused && System.currentTimeMillis() / 500 % 2 == 0) shown = shown + "_";
        Draw.drawString(g, this.font, trim(shown, w - 8), x + 4, y + (h - 8) / 2, 0xFFE6EDF3, true);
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
