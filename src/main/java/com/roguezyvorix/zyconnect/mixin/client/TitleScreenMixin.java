package com.roguezyvorix.zyconnect.mixin.client;

import com.roguezyvorix.zyconnect.ui.screen.ZyconnectScreen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TitleScreen.class)
public abstract class TitleScreenMixin extends Screen {
    protected TitleScreenMixin(Component title) {
        super(title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void zyconnect$addOpenButton(CallbackInfo ci) {
        int y = this.height / 4 + 48 + 24;
        for (var child : this.children()) {
            if (child instanceof Button button) {
                String msg = button.getMessage().getString();
                if (msg != null && msg.toLowerCase().contains("multiplayer")) {
                    y = button.getY();
                    break;
                }
            }
        }
        this.addRenderableWidget(Button.builder(Component.translatable("zyconnect.ui.title"), button -> {
            if (this.minecraft != null) {
                this.minecraft.setScreen(new ZyconnectScreen(this));
            }
        }).bounds(this.width / 2 + 104 + 12, y, 80, 20).build());
    }
}
