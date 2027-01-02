package com.roguezyvorix.joinify.ui;

import net.minecraft.network.chat.MutableComponent;

//? if >=1.19 {
import net.minecraft.network.chat.Component;
//?} else {
/*import net.minecraft.network.chat.TextComponent;
import net.minecraft.network.chat.TranslatableComponent;*/
//?}

public final class JoinifyTexts {
    private JoinifyTexts() {
    }

    public static MutableComponent tr(String key, Object... args) {
        //? if >=1.19 {
        return Component.translatable(key, args);
        //?} else {
        /*return new TranslatableComponent(key, args);*/
        //?}
    }

    public static MutableComponent literal(String text) {
        //? if >=1.19 {
        return Component.literal(text);
        //?} else {
        /*return new TextComponent(text);*/
        //?}
    }
}
