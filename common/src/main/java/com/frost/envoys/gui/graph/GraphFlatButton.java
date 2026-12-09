package com.frost.envoys.gui.graph;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

class GraphFlatButton extends Button {

    private final int accent;

    GraphFlatButton(int x, int y, int width, int height, Component message, int accent,
                    Button.OnPress onPress) {
        super(x, y, width, height, message, onPress, DEFAULT_NARRATION);
        this.accent = accent;
    }

    @Override
    protected void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        boolean hover = this.active && this.isHoveredOrFocused();
        int background = hover
                ? GraphDraw.blend(GraphTheme.COLOR_CARD_BG, this.accent, 0.18f)
                : GraphTheme.COLOR_CONTROL_BG;
        int border = hover ? this.accent : GraphTheme.COLOR_CONTROL_BORDER;
        GraphDraw.fillPanelBox(guiGraphics, this.getX(), this.getY(), this.getWidth(), this.getHeight(),
                3, background, border);
        int color = this.active ? (hover ? 0xFFFFFFFF : 0xFFDADADA) : 0xFF777777;
        this.renderString(guiGraphics, Minecraft.getInstance().font, color);
    }
}
