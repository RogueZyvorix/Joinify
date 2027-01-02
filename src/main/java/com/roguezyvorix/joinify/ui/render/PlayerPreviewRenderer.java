package com.roguezyvorix.joinify.ui.render;

import com.roguezyvorix.joinify.auth.AuthManager;
import com.roguezyvorix.joinify.skin.JoinifySkinManager;
import net.minecraft.client.Minecraft;
//? if >=1.20.1 {
import net.minecraft.client.gui.GuiGraphics;
//?} else {
/*import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.GuiComponent;*/
//?}
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.world.entity.LivingEntity;

//? if >=1.21.9 {
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerSkin;
//?} elif >=1.21.1 {
/*import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;*/
//?} else {
/*import net.minecraft.resources.ResourceLocation;*/
//?}

public final class PlayerPreviewRenderer {
    private PlayerPreviewRenderer() {
    }

    /**
     * Title screen: front-facing preview, no mouse follow.
     * Uses standard InventoryScreen entity rendering when a local player exists.
     * Falls back to a flat 2D front skin when no player entity is available.
     */
    //? if >=1.20.1 {
    public static void renderTitlePreview(GuiGraphics g, int centerX, int topY, int size) {
    //?} else {
    /*public static void renderTitlePreview(PoseStack g, int centerX, int topY, int size) {*/
    //?}
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player != null) {
            renderLivePlayer(g, centerX, topY, size, centerX, topY + (int) (size * 0.9f), 0.0f, player);
            return;
        }
        renderFlatFront(g, centerX, topY, size);
    }

    /**
     * Pause screen: 3D vanilla-like preview following the mouse.
     */
    //? if >=1.20.1 {
    public static void renderPausePreview(GuiGraphics g, int centerX, int topY, int size, int mouseX, int mouseY) {
    //?} else {
    /*public static void renderPausePreview(PoseStack g, int centerX, int topY, int size, int mouseX, int mouseY) {*/
    //?}
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player != null) {
            renderLivePlayer(g, centerX, topY, size, mouseX, mouseY, 0.0f, player);
            return;
        }
        renderFlatFront(g, centerX, topY, size);
    }

    /**
     * Wardrobe: 3D full preview, rotatable with drag yaw.
     */
    //? if >=1.20.1 {
    public static void renderWardrobePreview(GuiGraphics g, int centerX, int topY, int size, int mouseX, int mouseY, float yawOffset, boolean dragging) {
    //?} else {
    /*public static void renderWardrobePreview(PoseStack g, int centerX, int topY, int size, int mouseX, int mouseY, float yawOffset, boolean dragging) {*/
    //?}
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player != null) {
            float lookX = mouseX;
            float lookY = mouseY;
            if (dragging) {
                float yawRadians = yawOffset * ((float) Math.PI / 180.0f);
                lookX = centerX - (float) Math.sin(yawRadians) * 120.0f;
                lookY = topY + size;
            } else if (yawOffset != 0.0f) {
                float yawRadians = yawOffset * ((float) Math.PI / 180.0f);
                lookX = centerX - (float) Math.sin(yawRadians) * 120.0f;
                lookY = mouseY;
            }
            renderLivePlayer(g, centerX, topY, size, (int) lookX, (int) lookY, 0.0f, player);
            return;
        }
        renderFlatFront(g, centerX, topY, size);
    }

    /**
     * Generic render entry point.
     * When a local player exists, uses standard InventoryScreen entity rendering.
     * When no local player exists, falls back to a flat 2D front skin.
     */
    //? if >=1.20.1 {
    public static void render(GuiGraphics g, int centerX, int topY, int size, int mouseX, int mouseY, float yawOffset) {
    //?} else {
    /*public static void render(PoseStack g, int centerX, int topY, int size, int mouseX, int mouseY, float yawOffset) {*/
    //?}
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player != null) {
            renderLivePlayer(g, centerX, topY, size, mouseX, mouseY, yawOffset, player);
            return;
        }
        renderFlatFront(g, centerX, topY, size);
    }

    /**
     * Flat 2D front-facing skin preview (no mouse follow, no 3D rotation).
     * Used as a safe fallback when no live player entity is available.
     */
    //? if >=1.20.1 {
    public static void renderFlatFront(GuiGraphics g, int centerX, int topY, int size) {
    //?} else {
    /*public static void renderFlatFront(PoseStack g, int centerX, int topY, int size) {*/
    //?}
        TextureInfo texInfo = resolveSkinTexture();
        if (texInfo == null) {
            renderPlaceholder(g, centerX, topY, size);
            return;
        }

        int scale = Math.max(2, size / 16);
        int head = 8 * scale;
        int bodyW = 8 * scale;
        int bodyH = 12 * scale;
        int armW = 4 * scale;
        int legH = 12 * scale;
        int headX = centerX - head / 2;
        int headY = topY;
        int bodyY = headY + head;
        int totalH = head + bodyH + legH;

        int pad = 4;
        Draw.fill(g, centerX - bodyW / 2 - armW - pad, topY - pad, centerX + bodyW / 2 + armW + pad, topY + totalH + pad, 0x33202A33);

        blitSkinAny(g, texInfo, headX, headY, head, head, 8, 8, 8, 8, 64, 64);
        blitSkinAny(g, texInfo, headX - scale / 2, headY - scale / 2, head + scale, head + scale, 40, 8, 8, 8, 64, 64);
        blitSkinAny(g, texInfo, centerX - bodyW / 2, bodyY, bodyW, bodyH, 20, 20, 8, 12, 64, 64);
        blitSkinAny(g, texInfo, centerX - bodyW / 2 - scale / 2, bodyY - scale / 2, bodyW + scale, bodyH + scale, 20, 36, 8, 12, 64, 64);
        blitSkinAny(g, texInfo, centerX - bodyW / 2 - armW, bodyY, armW, bodyH, 44, 20, 4, 12, 64, 64);
        blitSkinAny(g, texInfo, centerX - bodyW / 2 - armW - scale / 2, bodyY - scale / 2, armW + scale, bodyH + scale, 44, 36, 4, 12, 64, 64);
        blitSkinAny(g, texInfo, centerX + bodyW / 2, bodyY, armW, bodyH, 36, 52, 4, 12, 64, 64);
        blitSkinAny(g, texInfo, centerX + bodyW / 2 - scale / 2, bodyY - scale / 2, armW + scale, bodyH + scale, 52, 52, 4, 12, 64, 64);
        blitSkinAny(g, texInfo, centerX - bodyW / 2, bodyY + bodyH, bodyW / 2, legH, 4, 20, 4, 12, 64, 64);
        blitSkinAny(g, texInfo, centerX - bodyW / 2 - scale / 2, bodyY + bodyH - scale / 2, bodyW / 2 + scale, legH + scale, 4, 36, 4, 12, 64, 64);
        blitSkinAny(g, texInfo, centerX, bodyY + bodyH, bodyW / 2, legH, 20, 52, 4, 12, 64, 64);
        blitSkinAny(g, texInfo, centerX - scale / 2, bodyY + bodyH - scale / 2, bodyW / 2 + scale, legH + scale, 4, 52, 4, 12, 64, 64);
    }

    //? if >=1.21.9 {
    private static void blitSkinAny(GuiGraphics g, TextureInfo info, int x, int y, int w, int h,
                                    int u, int v, int regionW, int regionH, int texW, int texH) {
        g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, info.texture, x, y, (float) u, (float) v, w, h, regionW, regionH, texW, texH);
    }
    //?} else if >=1.20.1 {
    /*private static void blitSkinAny(GuiGraphics g, TextureInfo info, int x, int y, int w, int h,
                                    int u, int v, int regionW, int regionH, int texW, int texH) {
        g.blit(info.texture, x, y, w, h, (float) u, (float) v, regionW, regionH, texW, texH);
    }*/
    //?} else {
    /*private static void blitSkinAny(PoseStack g, TextureInfo info, int x, int y, int w, int h,
                                    int u, int v, int regionW, int regionH, int texW, int texH) {
        com.mojang.blaze3d.systems.RenderSystem.setShaderTexture(0, info.texture);
        GuiComponent.blit(g, x, y, u, v, w, h, regionW, regionH, texW, texH);
    }*/
    //?}

    /**
     * Render the actual in-world player entity (3D, follows mouse) using the standard vanilla pipeline.
     */
    //? if >=1.20.1 {
    public static void renderLivePlayer(GuiGraphics g, int centerX, int topY, int size, int mouseX, int mouseY, float yawOffset, LocalPlayer player) {
    //?} else {
    /*public static void renderLivePlayer(PoseStack g, int centerX, int topY, int size, int mouseX, int mouseY, float yawOffset, LocalPlayer player) {*/
    //?}
        float yawRadians = yawOffset * ((float) Math.PI / 180.0f);
        float lookTargetX = (float) mouseX - (float) Math.sin(yawRadians) * 40.0f;
        float lookTargetY = (float) mouseY;

        //? if >=1.21.1 {
        int x1 = centerX - size;
        int y1 = topY;
        int x2 = centerX + size;
        int y2 = topY + size * 2 + 12;
        InventoryScreen.renderEntityInInventoryFollowsMouse(g, x1, y1, x2, y2, size, 0.0625f, lookTargetX, lookTargetY, player);
        //?} else if <=1.18.2 {
        /*float lookX = (float) centerX - lookTargetX;
        float lookY = (float) (topY + size * 0.9f) - lookTargetY;
        InventoryScreen.renderEntityInInventory(centerX, topY + size * 2, size, lookX, lookY, player);*/
        //?} else {
        /*float lookX = (float) centerX - lookTargetX;
        float lookY = (float) (topY + size * 0.9f) - lookTargetY;
        InventoryScreen.renderEntityInInventoryFollowsMouse(g, centerX, topY + size * 2, size, lookX, lookY, player);*/
        //?}
    }

    private static final class TextureInfo {
        //? if >=1.21.9 {
        final Identifier texture;
        TextureInfo(Identifier texture) { this.texture = texture; }
        //?} else {
        /*final ResourceLocation texture;
        TextureInfo(ResourceLocation texture) { this.texture = texture; }*/
        //?}
    }

    private static TextureInfo resolveSkinTexture() {
        Minecraft mc = Minecraft.getInstance();
        String username = AuthManager.getUsername();

        if (username != null && !username.isBlank() && JoinifySkinManager.hasSkin(username)) {
            //? if >=1.21.9 {
            Identifier tex = JoinifySkinManager.getTextureId(username);
            //?} else {
            /*ResourceLocation tex = JoinifySkinManager.getTextureId(username);*/
            //?}
            if (tex != null) {
                return new TextureInfo(tex);
            }
        }

        try {
            //? if >=1.21.9 {
            if (mc.player != null) {
                PlayerSkin skin = mc.player.getSkin();
                if (skin != null && skin.body() != null && skin.body().texturePath() != null) {
                    return new TextureInfo(skin.body().texturePath());
                }
            }
            //?} elif >=1.21.1 {
            /*if (mc.player != null) {
                PlayerSkin skin = mc.player.getSkin();
                if (skin != null && skin.texture() != null) {
                    return new TextureInfo(skin.texture());
                }
            }*/
            //?} else {
            /*if (mc.player != null) {
                ResourceLocation loc = mc.player.getSkinTextureLocation();
                if (loc != null) {
                    return new TextureInfo(loc);
                }
            }*/
            //?}
        } catch (Exception ignored) {
        }

        try {
            //? if >=1.21.9 {
            return new TextureInfo(DefaultPlayerSkin.getDefaultTexture());
            //?} elif >=1.21.1 {
            /*return new TextureInfo(DefaultPlayerSkin.getDefaultTexture());*/
            //?} else if <=1.18.2 {
            /*if (mc.getUser() != null && mc.getUser().getGameProfile() != null && mc.getUser().getGameProfile().getId() != null) {
                return new TextureInfo(DefaultPlayerSkin.getDefaultSkin(mc.getUser().getGameProfile().getId()));
            }
            return new TextureInfo(DefaultPlayerSkin.getDefaultSkin());*/
            //?} else {
            /*if (mc.getUser() != null && mc.getUser().getProfileId() != null) {
                return new TextureInfo(DefaultPlayerSkin.getDefaultSkin(mc.getUser().getProfileId()));
            }
            return new TextureInfo(DefaultPlayerSkin.getDefaultSkin());*/
            //?}
        } catch (Exception ignored) {
        }
        return null;
    }

    //? if >=1.20.1 {
    private static void renderPlaceholder(GuiGraphics g, int centerX, int topY, int size) {
    //?} else {
    /*private static void renderPlaceholder(PoseStack g, int centerX, int topY, int size) {*/
    //?}
        int scale = Math.max(2, size / 16);
        int head = 8 * scale;
        int bodyW = 8 * scale;
        int bodyH = 12 * scale;
        int armW = 4 * scale;
        int legH = 12 * scale;
        int headX = centerX - head / 2;
        int headY = topY;
        int bodyY = headY + head;
        int c = 0xFF8B949E;
        int c2 = 0xFF6E7681;
        Draw.fill(g, headX + scale, headY + scale, headX + head - scale, headY + head - scale, c);
        Draw.fill(g, centerX - bodyW / 2, bodyY, centerX + bodyW / 2, bodyY + bodyH, c2);
        Draw.fill(g, centerX - bodyW / 2 - armW, bodyY, centerX - bodyW / 2, bodyY + bodyH, c);
        Draw.fill(g, centerX + bodyW / 2, bodyY, centerX + bodyW / 2 + armW, bodyY + bodyH, c);
        Draw.fill(g, centerX - bodyW / 2, bodyY + bodyH, centerX, bodyY + bodyH + legH, c);
        Draw.fill(g, centerX, bodyY + bodyH, centerX + bodyW / 2, bodyY + bodyH + legH, c2);
    }
}
