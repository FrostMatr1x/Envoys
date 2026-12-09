package com.frost.envoys.gui.graph;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

class GraphCanvasRenderer {

    private static final int GRID = 24;
    private static final double TEXT_LOD_ZOOM = 0.30;

    private final GraphEditorScreen host;

    GraphCanvasRenderer(GraphEditorScreen host) {
        this.host = host;
    }

    void renderGrid(GuiGraphics guiGraphics, int canvasW) {
        double step = GRID * this.host.camera.zoom;
        while (step < 8.0) {
            step *= 2.0;
        }
        double ox = this.host.camera.panX % step;
        if (ox < 0) {
            ox += step;
        }
        double oy = this.host.camera.panY % step;
        if (oy < 0) {
            oy += step;
        }

        for (double x = ox; x < canvasW; x += step) {
            long index = Math.round((x - this.host.camera.panX) / step);
            int color = Math.floorMod(index, 5L) == 0L ? 0xFF303030 : 0xFF242424;
            guiGraphics.fill((int) x, 0, (int) x + 1, this.host.height, color);
        }
        for (double y = oy; y < this.host.height; y += step) {
            long index = Math.round((y - this.host.camera.panY) / step);
            int color = Math.floorMod(index, 5L) == 0L ? 0xFF303030 : 0xFF242424;
            guiGraphics.fill(0, (int) y, canvasW, (int) y + 1, color);
        }
    }

    void renderConnections(GuiGraphics guiGraphics, GraphConnection hovered) {
        for (GraphConnection connection : this.host.connections) {
            Curve curve = GraphGeometry.connectionCurve(connection, this.host.nodes, this.host.camera);
            if (curve == null) {
                continue;
            }
            boolean hover = connection == hovered;
            GraphDraw.drawCurve(guiGraphics, curve,
                    GraphGeometry.connectionThickness(this.host.camera, hover),
                    hover ? GraphTheme.COLOR_EDGE_HOVER : GraphTheme.COLOR_EDGE,
                    GraphGeometry.arrowLength(this.host.camera),
                    GraphGeometry.arrowHalfWidth(this.host.camera));
        }
    }

    void renderNodes(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        double worldX = this.host.camera.screenToWorldX(mouseX);
        double worldY = this.host.camera.screenToWorldY(mouseY);
        for (GraphViewNode node : this.host.nodes) {
            this.renderNode(guiGraphics, node, worldX, worldY);
        }
    }

    private void renderNode(GuiGraphics guiGraphics, GraphViewNode node, double worldX, double worldY) {
        boolean hover = worldX >= node.x && worldX <= node.x + node.width
                && worldY >= node.y && worldY <= node.y + node.height;
        boolean selected = node == this.host.selectedNode;
        int border = selected ? GraphTheme.COLOR_FOCUS : (hover ? 0xFF8A8A8A : GraphTheme.COLOR_PANEL_BORDER);

        GraphDraw.fillRoundedRect(guiGraphics, node.x + 3, node.y + 4, node.width, node.height, 5, 0x50000000);
        GraphDraw.fillPanelBox(guiGraphics, node.x, node.y, node.width, node.height, 5, 0xFF262626, border);
        GraphDraw.fillRoundedRect(guiGraphics, node.x + 1, node.y + 1, node.width - 2,
                GraphViewNode.HEADER_HEIGHT - 1, 4, node.kind.color());
        guiGraphics.fill(node.x + 1, node.y + GraphViewNode.HEADER_HEIGHT - 4, node.x + node.width - 1,
                node.y + GraphViewNode.HEADER_HEIGHT, node.kind.color());
        guiGraphics.fill(node.x + 1, node.y + GraphViewNode.HEADER_HEIGHT - 1, node.x + node.width - 1,
                node.y + GraphViewNode.HEADER_HEIGHT, 0x40000000);

        if (this.host.camera.zoom >= TEXT_LOD_ZOOM) {
            Component idText = Component.literal(node.id);
            int idWidth = this.host.font().width(idText);
            int badgeWidth = idWidth + 8;
            int badgeX = node.x + node.width - 6 - badgeWidth;
            String title = GraphDraw.trimToWidth(this.host.font(), node.kind.display().getString(),
                    badgeX - (node.x + 8) - 4);
            guiGraphics.drawString(this.host.font(), title, node.x + 8, node.y + 6, 0xFFFFFF, false);
            GraphDraw.fillPanelBox(guiGraphics, badgeX, node.y + 4, badgeWidth, 12, 3, 0xCC111111, 0xFF444444);
            guiGraphics.drawString(this.host.font(), idText, badgeX + 4, node.y + 6, GraphTheme.COLOR_TEXT, false);
            if (selected && !node.expanded) {
                guiGraphics.drawString(this.host.font(),
                        Component.translatable("envoys.gui.graph.inline.zoom_hint"),
                        node.x + 8, node.y + GraphViewNode.HEADER_HEIGHT + 2, GraphTheme.COLOR_TEXT_DIM, false);
            }
        }
    }

    void renderPins(GuiGraphics guiGraphics, int mouseX, int mouseY, boolean overCanvas) {
        if (this.host.camera.zoom < GraphGeometry.PIN_LOD_ZOOM) {
            return;
        }
        int radius = GraphGeometry.pinScreenRadius(this.host.camera);
        for (GraphViewNode node : this.host.nodes) {
            if (node.acceptsIncoming()) {
                double inputX = GraphGeometry.inputPinScreenX(this.host.camera, node);
                double inputY = GraphGeometry.inputPinScreenY(this.host.camera, node);
                boolean inputHover = overCanvas
                        && GraphGeometry.distanceSq(mouseX, mouseY, inputX, inputY)
                        <= GraphGeometry.PIN_HIT_RADIUS * GraphGeometry.PIN_HIT_RADIUS;
                boolean inputTarget = this.host.linkSourceNode != null && this.host.linkTargetNode == node
                        && node != this.host.linkSourceNode;
                int inputColor = inputHover || inputTarget ? 0xFFFFFFFF : 0xFFB0B0B0;
                GraphDraw.drawPin(guiGraphics, inputX, inputY, radius, inputColor);
            }

            for (int pin = 0; pin < node.outputPinCount(); pin++) {
                double outputX = GraphGeometry.outputPinScreenX(this.host.camera, node);
                double outputY = GraphGeometry.outputPinScreenY(this.host.camera, node, pin);
                boolean outputHover = overCanvas
                        && GraphGeometry.distanceSq(mouseX, mouseY, outputX, outputY)
                        <= GraphGeometry.PIN_HIT_RADIUS * GraphGeometry.PIN_HIT_RADIUS;
                boolean outputSource = this.host.linkSourceNode == node && this.host.linkSourcePin == pin;
                int outputColor = outputHover || outputSource ? 0xFFFFFFFF : 0xFF7FC8FF;
                GraphDraw.drawPin(guiGraphics, outputX, outputY, radius, outputColor);
            }
        }
    }

    void renderLinkPreview(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        if (this.host.linkSourceNode == null) {
            return;
        }
        double x1 = GraphGeometry.outputPinScreenX(this.host.camera, this.host.linkSourceNode);
        double y1 = GraphGeometry.outputPinScreenY(this.host.camera, this.host.linkSourceNode,
                this.host.linkSourcePin);
        boolean validTarget = this.host.linkTargetNode != null
                && this.host.linkTargetNode != this.host.linkSourceNode;
        double x2 = validTarget ? GraphGeometry.inputPinScreenX(this.host.camera, this.host.linkTargetNode) : mouseX;
        double y2 = validTarget ? GraphGeometry.inputPinScreenY(this.host.camera, this.host.linkTargetNode) : mouseY;
        int color = validTarget ? GraphTheme.COLOR_EDGE_PREVIEW_VALID : GraphTheme.COLOR_EDGE_PREVIEW;
        GraphDraw.drawCurve(guiGraphics,
                Curve.between(x1, y1, x2, y2, GraphGeometry.connectionControlOffset(this.host.camera)),
                GraphGeometry.connectionThickness(this.host.camera, false), color,
                GraphGeometry.arrowLength(this.host.camera),
                GraphGeometry.arrowHalfWidth(this.host.camera));
    }

    void renderPaletteGhost(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        GraphNodeKind kind = this.host.palette.dragKind();
        if (kind == null || !this.host.palette.dragMoved()
                || !this.host.isOverCanvas(mouseX, mouseY)) {
            return;
        }
        int ghostX = (int) Math.round(this.host.camera.screenToWorldX(mouseX)
                - GraphViewNode.BASE_WIDTH / 2.0);
        int ghostY = (int) Math.round(this.host.camera.screenToWorldY(mouseY)
                - GraphViewNode.BASE_HEIGHT / 2.0);

        guiGraphics.enableScissor(0, 0, this.host.palette.panelLeft(), this.host.height);
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(this.host.camera.panX, this.host.camera.panY, 0);
        guiGraphics.pose().scale((float) this.host.camera.zoom, (float) this.host.camera.zoom, 1);
        GraphDraw.fillRoundedRect(guiGraphics, ghostX, ghostY, GraphViewNode.BASE_WIDTH,
                GraphViewNode.BASE_HEIGHT, 4, 0x802A2A2A);
        GraphDraw.fillRoundedRect(guiGraphics, ghostX, ghostY, GraphViewNode.BASE_WIDTH, 20, 4,
                (kind.color() & 0x00FFFFFF) | 0x80000000);
        guiGraphics.pose().popPose();
        guiGraphics.disableScissor();
    }
}
