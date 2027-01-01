package com.roguezyvorix.joinify.mixin.client;

import com.roguezyvorix.joinify.ui.render.PlayerPreviewRenderer;
import com.roguezyvorix.joinify.ui.screen.JoinifyHostModalScreen;
import com.roguezyvorix.joinify.ui.screen.JoinifyScreen;
import com.roguezyvorix.joinify.ui.screen.JoinifyWardrobeScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PauseScreen.class)
public abstract class PauseScreenMixin extends Screen {
    protected PauseScreenMixin(Component title) {
        super(title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void joinify$addJoinifyUi(CallbackInfo ci) {
        int centerX = this.width / 2;
        int menuRight = centerX + 100;

        int refY = this.height / 4 + 48;
        for (var child : this.children()) {
            if (child instanceof Button button) {
                if (button.getX() >= centerX - 130 && button.getX() <= centerX + 130) {
                    if (button.getY() < refY) refY = button.getY();
                }
            }
        }

        // Vertical quick bar on the right side of main menu buttons (J and H only)
        int barX = menuRight + 6;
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
                this.minecraft.setScreen(new JoinifyHostModalScreen(this));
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
        int nameY = previewTop - 12;
        int renderTop = nameY + this.font.lineHeight + 14;
        int wardrobeBtnY = renderTop + previewSize * 2 + 12 - 5;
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

        if (previewCenterX - previewSize < 0 || previewCenterX + previewSize > this.width / 2 - 110) {
            previewCenterX = Math.max(previewSize + 6, this.width / 2 - 160);
        }
        if (previewCenterX - previewSize < 2) {
            return;
        }

        Component name = Component.literal(joinify$displayName());
        int nameW = this.font.width(name);
        int nameY = previewTop - 12;
        guiGraphics.drawString(this.font, name, previewCenterX - nameW / 2, nameY, 0xFFE6EDF3, true);

        // 3D vanilla-like preview following the mouse, positioned between username and Wardrobe button.
        int renderTop = nameY + this.font.lineHeight + 14;
        PlayerPreviewRenderer.renderPausePreview(guiGraphics, previewCenterX, renderTop, previewSize, mouseX, mouseY);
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
        return Math.max(36, this.height / 4);
    }

    @Unique
    private int joinify$previewSize() {
        int s = Math.min(40, Math.max(24, this.height / 11));
        int maxByWidth = (this.width / 2 - 120) / 2;
        return Math.max(22, Math.min(s, maxByWidth));
    }
}
