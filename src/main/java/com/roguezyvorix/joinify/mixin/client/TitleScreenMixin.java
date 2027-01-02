package com.roguezyvorix.joinify.mixin.client;

import com.roguezyvorix.joinify.ui.JoinifyTexts;
import com.roguezyvorix.joinify.net.JoinifySocketClient;
import com.roguezyvorix.joinify.ui.render.PlayerPreviewRenderer;
import com.roguezyvorix.joinify.ui.render.Draw;
import com.roguezyvorix.joinify.ui.screen.JoinifyScreen;
import com.roguezyvorix.joinify.ui.screen.JoinifyTitleHostModalScreen;
import com.roguezyvorix.joinify.ui.screen.JoinifyWardrobeScreen;
import net.minecraft.client.Minecraft;
//? if >=1.20.1 {
import net.minecraft.client.gui.GuiGraphics;
//?} else {
/*import com.mojang.blaze3d.vertex.PoseStack;*/
//?}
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
                //? if <=1.18.2 {
                /*if (button.y >= refY - 40 && button.y <= refY + 120) {
                    if (button.y < refY) refY = button.y;
                    if (button.y > maxY) maxY = button.y;
                }*/
                //?} else {
                if (button.getY() >= refY - 40 && button.getY() <= refY + 120) {
                    if (button.getY() < refY) refY = button.getY();
                    if (button.getY() > maxY) maxY = button.getY();
                }
                //?}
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

        //? if >=1.20.1 {
        this.addRenderableWidget(Button.builder(JoinifyTexts.literal("J"), button -> {
            if (this.minecraft != null) {
                this.minecraft.setScreen(new JoinifyScreen(this));
            }
        }).bounds(barX, barY, btnSize, btnSize)
          .tooltip(net.minecraft.client.gui.components.Tooltip.create(JoinifyTexts.tr("joinify.ui.quick.friends")))
          .build());

        this.addRenderableWidget(Button.builder(JoinifyTexts.literal("H"), button -> {
            if (this.minecraft != null) {
                this.minecraft.setScreen(new JoinifyTitleHostModalScreen(this));
            }
        }).bounds(barX, barY + (btnSize + gap), btnSize, btnSize)
          .tooltip(net.minecraft.client.gui.components.Tooltip.create(JoinifyTexts.tr("joinify.ui.quick.host")))
          .build());
        //?} else {
        /*this.addRenderableWidget(new Button(barX, barY, btnSize, btnSize, JoinifyTexts.literal("J"), button -> {
            if (this.minecraft != null) {
                this.minecraft.setScreen(new JoinifyScreen(this));
            }
        }));

        this.addRenderableWidget(new Button(barX, barY + (btnSize + gap), btnSize, btnSize, JoinifyTexts.literal("H"), button -> {
            if (this.minecraft != null) {
                this.minecraft.setScreen(new JoinifyTitleHostModalScreen(this));
            }
        }));*/
        //?}

        // Wardrobe/Skin button below the left preview area
        int previewCenterX = joinify$previewCenterX();
        int previewTop = joinify$previewTop();
        int previewSize = joinify$previewSize();
        int wardrobeBtnW = Math.min(90, previewSize * 2);
        int wardrobeBtnX = previewCenterX - wardrobeBtnW / 2;
        int nameY = previewTop - 12;
        int renderTop = nameY + this.font.lineHeight + 14;
        int wardrobeBtnY = renderTop + previewSize * 2 + 12 - 5;
        // Only add if it fits on screen
        if (wardrobeBtnX >= 2 && wardrobeBtnY + 20 < this.height - 2) {
            //? if >=1.20.1 {
            this.addRenderableWidget(Button.builder(JoinifyTexts.tr("joinify.ui.quick.wardrobe"), button -> {
                if (this.minecraft != null) {
                    this.minecraft.setScreen(new JoinifyWardrobeScreen(this));
                }
            }).bounds(wardrobeBtnX, wardrobeBtnY, wardrobeBtnW, 20).build());
            //?} else {
            /*this.addRenderableWidget(new Button(wardrobeBtnX, wardrobeBtnY, wardrobeBtnW, 20, JoinifyTexts.tr("joinify.ui.quick.wardrobe"), button -> {
                if (this.minecraft != null) {
                    this.minecraft.setScreen(new JoinifyWardrobeScreen(this));
                }
            }));*/
            //?}
        }
    }

    //? if >=1.20.1 {
    @Inject(method = "render", at = @At("TAIL"))
    private void joinify$renderPreview(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        joinify$drawPreview(guiGraphics, mouseX, mouseY);
    }
    //?} else {
    /*@Inject(method = "render", at = @At("TAIL"))
    private void joinify$renderPreview(PoseStack guiGraphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        joinify$drawPreview(guiGraphics, mouseX, mouseY);
    }*/
    //?}

    @Unique
    //? if >=1.20.1 {
    private void joinify$drawPreview(GuiGraphics guiGraphics, int mouseX, int mouseY) {
    //?} else {
    /*private void joinify$drawPreview(PoseStack guiGraphics, int mouseX, int mouseY) {*/
    //?}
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
        Component name = JoinifyTexts.literal(joinify$displayName());
        int nameW = this.font.width(name);
        int nameY = previewTop - 12;
        Draw.drawString(guiGraphics, this.font, name, previewCenterX - nameW / 2, nameY, 0xFFE6EDF3, true);

        // Front-facing, locked pose (no mouse follow). >=14px below username.
        int renderTop = nameY + this.font.lineHeight + 14;
        PlayerPreviewRenderer.renderTitlePreview(guiGraphics, previewCenterX, renderTop, previewSize);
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
