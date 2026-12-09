package com.frost.envoys.gui.graph;

import org.lwjgl.glfw.GLFW;

class GraphInputController {

    private final GraphEditorScreen host;

    private GraphViewNode draggedNode;
    private double dragOffsetX;
    private double dragOffsetY;

    private boolean panning;
    private double lastMouseX;
    private double lastMouseY;

    GraphInputController(GraphEditorScreen host) {
        this.host = host;
    }

    boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (this.host.palette.isOverPanel(mouseX, mouseY)) {
            this.host.palette.scroll(scrollY);
            return true;
        }
        if (scrollY == 0 || !this.host.isOverCanvas(mouseX, mouseY)) {
            return false;
        }
        this.host.camera.zoomAt(mouseX, mouseY, scrollY);
        this.host.inlineEditor.onZoomChanged(this.host.camera.zoom);
        return true;
    }

    boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (this.host.contextMenu.isOpen()) {
            return this.host.contextMenu.handleClick(mouseX, mouseY, button);
        }

        if (button == 0 && this.host.palette.isOverResizeHandle(mouseX, mouseY)) {
            this.host.palette.beginResize();
            return true;
        }

        if (button == 1) {
            if (this.host.isOverCanvas(mouseX, mouseY)) {
                GraphViewNode node = GraphGeometry.findNodeAt(this.host.nodes,
                        this.host.camera.screenToWorldX(mouseX), this.host.camera.screenToWorldY(mouseY));
                if (node != null) {
                    this.host.contextMenu.open(node, mouseX, mouseY);
                    return true;
                }
                GraphConnection connection = GraphGeometry.findConnectionAt(this.host.connections,
                        this.host.nodes, this.host.camera, mouseX, mouseY);
                if (connection != null) {
                    this.host.connections.remove(connection);
                    return true;
                }
            }
            return false;
        }

        if (button == 2) {
            if (this.host.isOverCanvas(mouseX, mouseY)) {
                this.panning = true;
                this.lastMouseX = mouseX;
                this.lastMouseY = mouseY;
                return true;
            }
            return false;
        }

        if (button == 0) {
            if (this.host.isOverCanvas(mouseX, mouseY)) {
                if (this.host.inlineEditor.dispatchClick(mouseX, mouseY, button)) {
                    return true;
                }
                this.host.clearSearchFocus();
                if (this.host.camera.zoom >= GraphGeometry.PIN_LOD_ZOOM) {
                    GraphGeometry.PinRef outputPin = GraphGeometry.findOutputPinAt(this.host.nodes,
                            this.host.camera, mouseX, mouseY);
                    if (outputPin != null) {
                        this.host.linkSourceNode = outputPin.node();
                        this.host.linkSourcePin = outputPin.pin();
                        this.host.linkTargetNode = null;
                        return true;
                    }
                    if (GraphGeometry.findInputPinAt(this.host.nodes, this.host.camera, mouseX, mouseY) != null) {
                        return true;
                    }
                }
                double worldX = this.host.camera.screenToWorldX(mouseX);
                double worldY = this.host.camera.screenToWorldY(mouseY);
                GraphViewNode node = GraphGeometry.findNodeAt(this.host.nodes, worldX, worldY);
                if (node != null) {
                    if (node == this.host.selectedNode && this.host.inlineEditor.hasFocus()) {
                        this.host.setFocused(null);
                        this.host.inlineEditor.clearFocus();
                    }
                    this.host.selectNode(node);
                    this.host.bringToFront(node);
                    this.draggedNode = node;
                    this.dragOffsetX = worldX - node.x;
                    this.dragOffsetY = worldY - node.y;
                } else {
                    this.host.deselectNode();
                }
                return true;
            }
            if (this.host.palette.isOverPanel(mouseX, mouseY)) {
                if (this.host.palette.isOverScrollbarThumb(mouseX, mouseY)) {
                    this.host.palette.beginScrollbarDrag(mouseY);
                    return true;
                }
                GraphNodeKind kind = this.host.palette.paletteKindAt(mouseX, mouseY);
                if (kind != null) {
                    this.host.inlineEditor.clearFocus();
                    this.host.clearSearchFocus();
                    this.host.palette.beginPaletteDrag(kind, mouseX, mouseY);
                    return true;
                }
                return false;
            }
        }

        return false;
    }

    boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (this.host.inlineEditor.dragPointer(mouseX, mouseY, button, dragX, dragY)) {
            return true;
        }
        if (this.host.palette.isResizing() && button == 0) {
            this.host.palette.dragResize(mouseX);
            return true;
        }
        if (this.host.linkSourceNode != null && button == 0) {
            return true;
        }
        if (this.host.palette.isScrollbarDragging() && button == 0) {
            this.host.palette.dragScrollbar(mouseY);
            return true;
        }
        if (this.host.palette.dragKind() != null && button == 0) {
            this.host.palette.updatePaletteDrag(mouseX, mouseY);
            return true;
        }
        if (this.draggedNode != null && button == 0) {
            this.draggedNode.x = (int) Math.round(this.host.camera.screenToWorldX(mouseX) - this.dragOffsetX);
            this.draggedNode.y = (int) Math.round(this.host.camera.screenToWorldY(mouseY) - this.dragOffsetY);
            return true;
        }
        if (this.panning && button == 2) {
            this.host.camera.panX += mouseX - this.lastMouseX;
            this.host.camera.panY += mouseY - this.lastMouseY;
            this.lastMouseX = mouseX;
            this.lastMouseY = mouseY;
            return true;
        }
        return false;
    }

    boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (this.host.inlineEditor.releasePointer(mouseX, mouseY, button)) {
            return true;
        }
        if (this.host.palette.isResizing() && button == 0) {
            this.host.palette.endResize();
            return true;
        }
        if (this.host.linkSourceNode != null && button == 0) {
            GraphViewNode target = this.host.isOverCanvas(mouseX, mouseY)
                    ? GraphGeometry.findInputPinAt(this.host.nodes, this.host.camera, mouseX, mouseY) : null;
            if (target != null && target != this.host.linkSourceNode && target.acceptsIncoming()) {
                String fromId = this.host.linkSourceNode.id;
                int fromPin = this.host.linkSourcePin;
                this.host.connections.removeIf(connection ->
                        connection.fromId.equals(fromId) && connection.fromPin == fromPin);
                this.host.connections.add(new GraphConnection(fromId, fromPin, target.id));
            }
            this.host.linkSourceNode = null;
            this.host.linkSourcePin = 0;
            this.host.linkTargetNode = null;
            return true;
        }
        if (this.host.palette.isScrollbarDragging() && button == 0) {
            this.host.palette.endScrollbarDrag();
            return true;
        }
        if (this.host.palette.dragKind() != null && button == 0) {
            GraphNodeKind kind = this.host.palette.dragKind();
            if (this.host.palette.dragMoved()) {
                if (this.host.isOverCanvas(mouseX, mouseY)) {
                    this.host.addNodeAt(kind,
                            this.host.camera.screenToWorldX(mouseX) - GraphViewNode.BASE_WIDTH / 2.0,
                            this.host.camera.screenToWorldY(mouseY) - GraphViewNode.BASE_HEIGHT / 2.0);
                }
            } else {
                double centerX = this.host.camera.screenToWorldX(this.host.palette.panelLeft() / 2.0);
                double centerY = this.host.camera.screenToWorldY(this.host.height / 2.0);
                this.host.addNodeAt(kind, centerX - GraphViewNode.BASE_WIDTH / 2.0,
                        centerY - GraphViewNode.BASE_HEIGHT / 2.0);
            }
            this.host.palette.endPaletteDrag();
            return true;
        }
        if (this.draggedNode != null && button == 0) {
            this.draggedNode = null;
            return true;
        }
        if (this.panning && button == 2) {
            this.panning = false;
            return true;
        }
        return false;
    }

    boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (this.host.contextMenu.isOpen()) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                this.host.contextMenu.close();
            }
            return true;
        }
        return this.host.inlineEditor.keyPressed(keyCode, scanCode, modifiers);
    }
}
