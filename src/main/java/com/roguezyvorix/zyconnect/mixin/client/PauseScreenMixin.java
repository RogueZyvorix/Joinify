package com.roguezyvorix.zyconnect.mixin.client;

import com.roguezyvorix.zyconnect.ui.screen.ZyconnectScreen;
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
    private void zyconnect$addOpenButton(CallbackInfo ci) {
        this.addRenderableWidget(Button.builder(Component.literal("Zyconnect"), button -> {
            if (this.minecraft != null) {
                this.minecraft.setScreen(new ZyconnectScreen(this));
            }
        }).bounds(8, 8, 72, 20).build());
    }
}
