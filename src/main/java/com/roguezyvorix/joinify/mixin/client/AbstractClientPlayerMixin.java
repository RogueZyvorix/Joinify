package com.roguezyvorix.joinify.mixin.client;

import com.roguezyvorix.joinify.skin.JoinifySkinManager;
import net.minecraft.client.player.AbstractClientPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

//? if >=1.21.9 {
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
//?} elif >=1.21.1 {
/*import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;*/
//?} else {
/*import net.minecraft.resources.ResourceLocation;*/
//?}

@Mixin(AbstractClientPlayer.class)
public abstract class AbstractClientPlayerMixin {
    private String joinify$getPlayerName() {
        AbstractClientPlayer self = (AbstractClientPlayer) (Object) this;
        //? if >=1.21.11 {
        return self.getGameProfile().name();
        //?} else {
        /*return self.getGameProfile().getName();
        *///?}
    }

    //? if >=1.21.9 {
    @Inject(method = "getSkin", at = @At("RETURN"), cancellable = true)
    private void joinify$applyCustomSkin(CallbackInfoReturnable<PlayerSkin> cir) {
        String playerName = this.joinify$getPlayerName();
        if (playerName == null || !JoinifySkinManager.hasSkin(playerName)) {
            return;
        }
        Identifier textureId = JoinifySkinManager.getTextureId(playerName);
        PlayerSkin original = cir.getReturnValue();
        if (textureId == null || original == null) {
            return;
        }
        PlayerModelType model = "slim".equals(JoinifySkinManager.getSkinModel(playerName))
                ? PlayerModelType.SLIM : PlayerModelType.WIDE;
        ClientAsset.Texture body = new ClientAsset.ResourceTexture(textureId, textureId);
        cir.setReturnValue(new PlayerSkin(body, original.cape(), original.elytra(), model, original.secure()));
    }
    //?} elif >=1.21.1 {
    /*@Inject(method = "getSkin", at = @At("RETURN"), cancellable = true)
    private void joinify$applyCustomSkin(CallbackInfoReturnable<PlayerSkin> cir) {
        String playerName = this.joinify$getPlayerName();
        if (playerName == null || !JoinifySkinManager.hasSkin(playerName)) {
            return;
        }
        ResourceLocation textureId = JoinifySkinManager.getTextureId(playerName);
        PlayerSkin original = cir.getReturnValue();
        if (textureId == null || original == null) {
            return;
        }
        PlayerSkin.Model model = "slim".equals(JoinifySkinManager.getSkinModel(playerName))
                ? PlayerSkin.Model.SLIM : PlayerSkin.Model.WIDE;
        cir.setReturnValue(new PlayerSkin(textureId, original.textureUrl(), original.capeTexture(),
                original.elytraTexture(), model, original.secure()));
    }*/
    //?} else {
    /*@Inject(method = "getSkinTextureLocation", at = @At("RETURN"), cancellable = true)
    private void joinify$applyCustomSkinTexture(CallbackInfoReturnable<ResourceLocation> cir) {
        String playerName = this.joinify$getPlayerName();
        if (playerName == null || !JoinifySkinManager.hasSkin(playerName)) {
            return;
        }
        ResourceLocation textureId = JoinifySkinManager.getTextureId(playerName);
        if (textureId != null) {
            cir.setReturnValue(textureId);
        }
    }

    @Inject(method = "getModelName", at = @At("RETURN"), cancellable = true)
    private void joinify$applyCustomSkinModel(CallbackInfoReturnable<String> cir) {
        String playerName = this.joinify$getPlayerName();
        if (playerName == null || !JoinifySkinManager.hasSkin(playerName)) {
            return;
        }
        cir.setReturnValue("slim".equals(JoinifySkinManager.getSkinModel(playerName)) ? "slim" : "default");
    }*/
    //?}
}
