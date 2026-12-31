package com.roguezyvorix.joinify.ui.render;

import com.roguezyvorix.joinify.auth.AuthManager;
import com.roguezyvorix.joinify.skin.JoinifySkinManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.DefaultPlayerSkin;

//? if >=1.21.9 {
import net.minecraft.core.ClientAsset;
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
     * Renders a 3D player preview when a local player entity exists.
     * Otherwise renders a textured 2D full-body skin preview (all layers).
     */
    public static void render(GuiGraphics g, int centerX, int topY, int size, int mouseX, int mouseY, float yawOffset) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player != null) {
            renderLivePlayer(g, centerX, topY, size, mouseX, mouseY, yawOffset, player);
            return;
        }
        render2DFullSkin(g, centerX, topY, size);
    }

    /**
     * Render the actual in-world player entity (3D, follows mouse, includes all layers).
     */
    public static void renderLivePlayer(GuiGraphics g, int centerX, int topY, int size, int mouseX, int mouseY, float yawOffset, LocalPlayer player) {
        float yawRadians = yawOffset * ((float) Math.PI / 180.0f);
        float lookTargetX = (float) mouseX - (float) Math.sin(yawRadians) * 40.0f;
        float lookTargetY = (float) mouseY;

        //? if >=1.21.1 {
        int x1 = centerX - size;
        int y1 = topY;
        int x2 = centerX + size;
        int y2 = topY + size * 2 + 12;
        InventoryScreen.renderEntityInInventoryFollowsMouse(g, x1, y1, x2, y2, size, 0.0625f, lookTargetX, lookTargetY, player);
        //?} else {
        /*float lookX = (float) centerX - lookTargetX;
        float lookY = (float) (topY + size * 0.9f) - lookTargetY;
        InventoryScreen.renderEntityInInventoryFollowsMouse(g, centerX, topY + size * 2, size, lookX, lookY, player);*/
        //?}
    }

    /**
     * Full 2D textured skin preview (front view) with outer layers.
     * Used when no player entity exists (e.g. TitleScreen).
     */
    public static void render2DFullSkin(GuiGraphics g, int centerX, int topY, int size) {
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

        // subtle backdrop
        int pad = 4;
        g.fill(centerX - bodyW / 2 - armW - pad, topY - pad, centerX + bodyW / 2 + armW + pad, topY + totalH + pad, 0x33202A33);

        // Head
        blitSkin(g, texInfo, headX, headY, head, head, 8, 8, 8, 8, 64, 64);
        // Hat overlay
        blitSkin(g, texInfo, headX - scale / 2, headY - scale / 2, head + scale, head + scale, 40, 8, 8, 8, 64, 64);

        // Body
        blitSkin(g, texInfo, centerX - bodyW / 2, bodyY, bodyW, bodyH, 20, 20, 8, 12, 64, 64);
        // Jacket overlay
        blitSkin(g, texInfo, centerX - bodyW / 2 - scale / 2, bodyY - scale / 2, bodyW + scale, bodyH + scale, 20, 36, 8, 12, 64, 64);

        // Right arm
        blitSkin(g, texInfo, centerX - bodyW / 2 - armW, bodyY, armW, bodyH, 44, 20, 4, 12, 64, 64);
        // Right arm overlay
        blitSkin(g, texInfo, centerX - bodyW / 2 - armW - scale / 2, bodyY - scale / 2, armW + scale, bodyH + scale, 44, 36, 4, 12, 64, 64);

        // Left arm
        blitSkin(g, texInfo, centerX + bodyW / 2, bodyY, armW, bodyH, 36, 52, 4, 12, 64, 64);
        // Left arm overlay
        blitSkin(g, texInfo, centerX + bodyW / 2 - scale / 2, bodyY - scale / 2, armW + scale, bodyH + scale, 52, 52, 4, 12, 64, 64);

        // Right leg
        blitSkin(g, texInfo, centerX - bodyW / 2, bodyY + bodyH, bodyW / 2, legH, 4, 20, 4, 12, 64, 64);
        // Right leg overlay
        blitSkin(g, texInfo, centerX - bodyW / 2 - scale / 2, bodyY + bodyH - scale / 2, bodyW / 2 + scale, legH + scale, 4, 36, 4, 12, 64, 64);

        // Left leg
        blitSkin(g, texInfo, centerX, bodyY + bodyH, bodyW / 2, legH, 20, 52, 4, 12, 64, 64);
        // Left leg overlay
        blitSkin(g, texInfo, centerX - scale / 2, bodyY + bodyH - scale / 2, bodyW / 2 + scale, legH + scale, 4, 52, 4, 12, 64, 64);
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

        // Prefer Joinify-applied custom skin (active Joinify skin)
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

        // Fallback: default Minecraft skin texture (Steve/Alex) so preview is never a gray silhouette.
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

        // Last resort: default skin
        try {
            //? if >=1.21.9 {
            return new TextureInfo(DefaultPlayerSkin.getDefaultTexture());
            //?} elif >=1.21.1 {
            /*return new TextureInfo(DefaultPlayerSkin.getDefaultTexture());*/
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

    private static void renderPlaceholder(GuiGraphics g, int centerX, int topY, int size) {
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
        g.fill(headX + scale, headY + scale, headX + head - scale, headY + head - scale, c);
        g.fill(centerX - bodyW / 2, bodyY, centerX + bodyW / 2, bodyY + bodyH, c2);
        g.fill(centerX - bodyW / 2 - armW, bodyY, centerX - bodyW / 2, bodyY + bodyH, c);
        g.fill(centerX + bodyW / 2, bodyY, centerX + bodyW / 2 + armW, bodyY + bodyH, c);
        g.fill(centerX - bodyW / 2, bodyY + bodyH, centerX, bodyY + bodyH + legH, c);
        g.fill(centerX, bodyY + bodyH, centerX + bodyW / 2, bodyY + bodyH + legH, c2);
    }

    //? if >=1.21.9 {
    private static void blitSkin(GuiGraphics g, TextureInfo info, int x, int y, int w, int h,
                                 int u, int v, int regionW, int regionH, int texW, int texH) {
        g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, info.texture, x, y, (float) u, (float) v, w, h, regionW, regionH, texW, texH);
    }
    //?} elif >=1.21.1 {
    /*private static void blitSkin(GuiGraphics g, TextureInfo info, int x, int y, int w, int h,
                                 int u, int v, int regionW, int regionH, int texW, int texH) {
        g.blit(info.texture, x, y, w, h, (float) u, (float) v, regionW, regionH, texW, texH);
    }*/
    //?} else {
    /*private static void blitSkin(GuiGraphics g, TextureInfo info, int x, int y, int w, int h,
                                 int u, int v, int regionW, int regionH, int texW, int texH) {
        g.blit(info.texture, x, y, w, h, (float) u, (float) v, regionW, regionH, texW, texH);
    }*/
    //?}
}
