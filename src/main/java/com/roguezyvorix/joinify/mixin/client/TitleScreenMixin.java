package com.roguezyvorix.joinify.mixin.client;

import com.roguezyvorix.joinify.net.JoinifySocketClient;
import com.roguezyvorix.joinify.ui.render.PlayerPreviewRenderer;
import com.roguezyvorix.joinify.ui.screen.JoinifyScreen;
import com.roguezyvorix.joinify.ui.screen.JoinifyTitleHostModalScreen;
import com.roguezyvorix.joinify.ui.screen.JoinifyWardrobeScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TitleScreen.class)
public abstract class TitleScreenMixin extends Screen {
    @Unique
    private float joinify$previewYaw = 0.0f;
    @Unique
    private boolean joinify$draggingPreview = false;
    @Unique
    private double joinify$dragStartX = 0.0;
    @Unique
    private float joinify$yawAtDrag = 0.0f;

    protected TitleScreenMixin(Component title) {
        super(title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void joinify$addJoinifyUi(CallbackInfo ci) {
        int centerX = this.width / 2;
        int menuLeft = centerX - 100;
        int menuRight = centerX + 100;

        // Find a reference Y from vanilla buttons (multiplayer / singleplayer area)
        int refY = this.height / 4 + 48;
        int maxY = refY;
        for (var child : this.children()) {
            if (child instanceof Button button) {
                if (button.getY() >= refY - 40 && button.getY() <= refY + 120) {
                    if (button.getY() < refY) refY = button.getY();
                    if (button.getY() > maxY) maxY = button.getY();
                }
            }
        }

        // Vertical quick bar on the right side of main menu buttons
        int barX = menuRight + 6;
        // Keep inside screen
        if (barX + 20 > this.width - 4) {
            barX = this.width - 24;
        }
        int barY = refY;
        int btnSize = 20;
        int gap = 4;

        this.addRenderableWidget(Button.builder(Component.literal("J"), button -> {
            if (this.minecraft != null) {
                this.minecraft.setScreen(new JoinifyScreen(this));
            }
        }).bounds(barX, barY, btnSize, btnSize)
          .tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable("joinify.ui.quick.friends")))
          .build());

        this.addRenderableWidget(Button.builder(Component.literal("H"), button -> {
            if (this.minecraft != null) {
                this.minecraft.setScreen(new JoinifyTitleHostModalScreen(this));
            }
        }).bounds(barX, barY + (btnSize + gap), btnSize, btnSize)
          .tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable("joinify.ui.quick.host")))
          .build());

        // Wardrobe/Skin button below the left preview area
        int previewCenterX = joinify$previewCenterX();
        int previewTop = joinify$previewTop();
        int previewSize = joinify$previewSize();
        int wardrobeBtnW = Math.min(90, previewSize * 2);
        int wardrobeBtnX = previewCenterX - wardrobeBtnW / 2;
        int wardrobeBtnY = previewTop + previewSize * 2 + 14;
        // Only add if it fits on screen
        if (wardrobeBtnX >= 2 && wardrobeBtnY + 20 < this.height - 2) {
            this.addRenderableWidget(Button.builder(Component.translatable("joinify.ui.quick.wardrobe"), button -> {
                if (this.minecraft != null) {
                    this.minecraft.setScreen(new JoinifyWardrobeScreen(this));
                }
            }).bounds(wardrobeBtnX, wardrobeBtnY, wardrobeBtnW, 20).build());
        }
    }

    //? if >=1.21.9 {
    @Inject(method = "render", at = @At("TAIL"))
    private void joinify$renderPreview(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        joinify$drawPreview(guiGraphics, mouseX, mouseY);
    }
    //?} else {
    /*@Inject(method = "render", at = @At("TAIL"))
    private void joinify$renderPreview(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        joinify$drawPreview(guiGraphics, mouseX, mouseY);
    }*/
    //?}

    @Unique
    private void joinify$drawPreview(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        int previewCenterX = joinify$previewCenterX();
        int previewTop = joinify$previewTop();
        int previewSize = joinify$previewSize();

        // Don't draw if it would overlap the menu too much (very small window)
        if (previewCenterX - previewSize < 0 || previewCenterX + previewSize > this.width / 2 - 110) {
            // try a more compact position
            previewCenterX = Math.max(previewSize + 6, this.width / 2 - 160);
        }
        if (previewCenterX - previewSize < 2) {
            return;
        }

        // label
        Component name = Component.literal(joinify$displayName());
        int nameW = this.font.width(name);
        guiGraphics.drawString(this.font, name, previewCenterX - nameW / 2, previewTop - 12, 0xFFE6EDF3, true);

        // 3D if player exists, else 2D
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            // Follow the cursor (InventoryScreen helper makes the model look at the mouse)
            //? if >=1.21.1 {
            int x1 = previewCenterX - previewSize;
            int y1 = previewTop;
            int x2 = previewCenterX + previewSize;
            int y2 = previewTop + previewSize * 2 + 10;
            net.minecraft.client.gui.screens.inventory.InventoryScreen.renderEntityInInventoryFollowsMouse(
                    guiGraphics, x1, y1, x2, y2, previewSize, 0.0625f, (float) mouseX, (float) mouseY, mc.player);
            //?} else {
            /*float lookX = (float) previewCenterX - mouseX;
            float lookY = (float) (previewTop + previewSize * 0.9f) - mouseY;
            net.minecraft.client.gui.screens.inventory.InventoryScreen.renderEntityInInventoryFollowsMouse(
                    guiGraphics, previewCenterX, previewTop + previewSize * 2, previewSize, lookX, lookY, mc.player);*/
            //?}
        } else {
            PlayerPreviewRenderer.render(guiGraphics, previewCenterX, previewTop, previewSize, mouseX, mouseY, joinify$previewYaw);
        }
    }

    @Unique
    private String joinify$displayName() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getUser() != null && mc.getUser().getName() != null && !mc.getUser().getName().isBlank()) {
            return mc.getUser().getName();
        }
        return "Player";
    }

    @Unique
    private int joinify$previewCenterX() {
        int menuLeft = this.width / 2 - 100;
        int center = menuLeft / 2;
        return Math.max(60, Math.min(center, menuLeft - 70));
    }

    @Unique
    private int joinify$previewTop() {
        return Math.max(40, this.height / 4 + 10);
    }

    @Unique
    private int joinify$previewSize() {
        // scale with screen height
        int s = Math.min(45, Math.max(28, this.height / 10));
        // also make sure it fits horizontally
        int maxByWidth = (this.width / 2 - 120) / 2;
        return Math.max(24, Math.min(s, maxByWidth));
    }
}
