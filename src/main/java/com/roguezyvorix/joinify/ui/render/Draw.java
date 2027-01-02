package com.roguezyvorix.joinify.ui.render;

import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

//? if >=1.20.1 {
import net.minecraft.client.gui.GuiGraphics;
//?} else {
/*import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.GuiComponent;*/
//?}

public final class Draw {
    private Draw() {
    }

    //? if >=1.20.1 {
    public static void fill(GuiGraphics g, int x1, int y1, int x2, int y2, int color) {
        g.fill(x1, y1, x2, y2, color);
    }

    public static void drawString(GuiGraphics g, Font font, String text, int x, int y, int color, boolean shadow) {
        g.drawString(font, text, x, y, color, shadow);
    }

    public static void drawString(GuiGraphics g, Font font, Component text, int x, int y, int color, boolean shadow) {
        g.drawString(font, text, x, y, color, shadow);
    }

    public static void drawCenteredString(GuiGraphics g, Font font, Component text, int x, int y, int color) {
        g.drawCenteredString(font, text, x, y, color);
    }
    //?} else {
    /*public static void fill(PoseStack g, int x1, int y1, int x2, int y2, int color) {
        GuiComponent.fill(g, x1, y1, x2, y2, color);
    }

    public static void drawString(PoseStack g, Font font, String text, int x, int y, int color, boolean shadow) {
        if (shadow) font.drawShadow(g, text, (float) x, (float) y, color);
        else font.draw(g, text, (float) x, (float) y, color);
    }

    public static void drawString(PoseStack g, Font font, Component text, int x, int y, int color, boolean shadow) {
        if (shadow) font.drawShadow(g, text, (float) x, (float) y, color);
        else font.draw(g, text, (float) x, (float) y, color);
    }

    public static void drawCenteredString(PoseStack g, Font font, Component text, int x, int y, int color) {
        GuiComponent.drawCenteredString(g, font, text, x, y, color);
    }*/
    //?}
}
