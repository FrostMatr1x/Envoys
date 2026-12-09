package com.frost.envoys.gui.graph;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

class GraphContextMenu {

    private static final int CONTEXT_WIDTH = 132;
    private static final int CONTEXT_ITEM_HEIGHT = 20;
    private static final int CONTEXT_PADDING = 4;

    private final GraphEditorScreen host;

    private GraphViewNode contextMenuNode;
    private int contextMenuX;
    private int contextMenuY;

    GraphContextMenu(GraphEditorScreen host) {
        this.host = host;
    }

    boolean isOpen() {
        return this.contextMenuNode != null;
    }

    void open(GraphViewNode node, double mouseX, double mouseY) {
        this.contextMenuNode = node;
        int height = 2 * CONTEXT_ITEM_HEIGHT + 2 * CONTEXT_PADDING;
        int x = (int) Math.round(mouseX) + 2;
        int y = (int) Math.round(mouseY) + 2;
        x = (int) GraphGeometry.clamp(x, 4, Math.max(4, this.host.width - CONTEXT_WIDTH - 4));
        y = (int) GraphGeometry.clamp(y, 4, Math.max(4, this.host.height - height - 4));
        this.contextMenuX = x;
        this.contextMenuY = y;
    }

    void close() {
        this.contextMenuNode = null;
    }

    boolean handleClick(double mouseX, double mouseY, int button) {
        int height = 2 * CONTEXT_ITEM_HEIGHT + 2 * CONTEXT_PADDING;
        boolean inside = mouseX >= this.contextMenuX && mouseX <= this.contextMenuX + CONTEXT_WIDTH
                && mouseY >= this.contextMenuY && mouseY <= this.contextMenuY + height;
        if (inside) {
            if (button == 0) {
                int item = -1;
                int firstTop = this.contextMenuY + CONTEXT_PADDING;
                if (mouseY >= firstTop && mouseY < firstTop + CONTEXT_ITEM_HEIGHT) {
                    item = 0;
                } else if (mouseY >= firstTop + CONTEXT_ITEM_HEIGHT
                        && mouseY < firstTop + 2 * CONTEXT_ITEM_HEIGHT) {
                    item = 1;
                }
                if (item >= 0) {
                    this.activate(item);
                }
            }
            return true;
        }
        this.contextMenuNode = null;
        return true;
    }

    private void activate(int item) {
        GraphViewNode node = this.contextMenuNode;
        if (node == null || node.isStart()) {
            return;
        }
        if (item == 0) {
            if (node == this.host.selectedNode) {
                this.host.deselectNode();
            }
            this.host.deleteNode(node);
            this.contextMenuNode = null;
        } else if (item == 1) {
            GraphNodeNormalizer.normalize(node.kind, node.data);
            GraphViewNode copy = this.host.duplicateNode(node);
            if (copy != null) {
                this.host.selectNode(copy);
            }
            this.contextMenuNode = null;
        }
    }

    void render(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        GraphViewNode node = this.contextMenuNode;
        if (node == null) {
            return;
        }
        int x = this.contextMenuX;
        int y = this.contextMenuY;
        int height = 2 * CONTEXT_ITEM_HEIGHT + 2 * CONTEXT_PADDING;
        guiGraphics.fill(x + 2, y + 2, x + CONTEXT_WIDTH + 2, y + height + 2, 0x80000000);
        guiGraphics.fill(x, y, x + CONTEXT_WIDTH, y + height, 0xFF1E1E1E);
        guiGraphics.renderOutline(x, y, CONTEXT_WIDTH, height, 0xFF555555);

        boolean disabled = node.isStart();
        for (int i = 0; i < 2; i++) {
            int itemY = y + CONTEXT_PADDING + i * CONTEXT_ITEM_HEIGHT;
            boolean hover = !disabled && mouseX >= x && mouseX < x + CONTEXT_WIDTH
                    && mouseY >= itemY && mouseY < itemY + CONTEXT_ITEM_HEIGHT;
            if (hover) {
                guiGraphics.fill(x + 1, itemY, x + CONTEXT_WIDTH - 1, itemY + CONTEXT_ITEM_HEIGHT, 0xFF3A3A3A);
            }
            Component label = i == 0 ? Component.translatable("envoys.gui.common.delete")
                    : Component.translatable("envoys.gui.graph.context.duplicate");
            int color = disabled ? 0xFF777777 : (hover ? 0xFFFFFFFF : 0xFFDDDDDD);
            guiGraphics.drawString(this.host.font(), label, x + CONTEXT_PADDING + 4, itemY + 6, color, false);
        }
    }
}
