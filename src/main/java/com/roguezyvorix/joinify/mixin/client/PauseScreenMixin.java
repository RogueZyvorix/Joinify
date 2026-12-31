package com.roguezyvorix.joinify.mixin.client;

import com.roguezyvorix.joinify.ui.screen.JoinifyScreen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PauseScreen.class)
public abstract class PauseScreenMixin extends Screen {
    protected PauseScreenMixin(Component title) {
        super(title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void joinify$addOpenButton(CallbackInfo ci) {
        int y = this.height / 4 + 120;
        for (var child : this.children()) {
            if (child instanceof Button button) {
                if (button.getY() > y) {
                    y = button.getY();
                }
            }
        }
        y = y + 24;
        this.addRenderableWidget(Button.builder(Component.translatable("joinify.ui.title"), button -> {
            if (this.minecraft != null) {
                this.minecraft.setScreen(new JoinifyScreen(this));
            }
        }).bounds(this.width / 2 - 102, y, 204, 20).build());
    }
}
