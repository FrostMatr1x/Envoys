package com.frost.envoys.gui.graph;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

class GraphEditBox extends EditBox {

    private int hitPadX;
    private int hitPadY;

    GraphEditBox(Font font, int x, int y, int width, int height, Component message) {
        super(font, x, y, width, height, message);
    }

    void setHitPadding(int x, int y) {
        this.hitPadX = Math.max(0, x);
        this.hitPadY = Math.max(0, y);
    }

    @Override
    public boolean isMouseOver(double mouseX, double mouseY) {
        return this.active && this.visible
                && mouseX >= this.getX() - this.hitPadX
                && mouseX <= this.getX() + this.getWidth() + this.hitPadX
                && mouseY >= this.getY() - this.hitPadY
                && mouseY <= this.getY() + this.getHeight() + this.hitPadY;
    }
}
