package com.frost.envoys.gui.graph;

import java.util.ArrayList;
import java.util.List;

import com.frost.envoys.client.gui.script.GraphNode;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class GraphEditorScreen extends Screen {

    private static final int NODE_WIDTH = GraphViewNode.BASE_WIDTH;
    private static final int NODE_HEIGHT = GraphViewNode.BASE_HEIGHT;

    private final Screen parentScreen;

    final List<GraphViewNode> nodes = new ArrayList<>();
    final List<GraphConnection> connections = new ArrayList<>();
    private int nextNodeId = 1;

    GraphViewNode selectedNode;

    final GraphCamera camera;
    final GraphPalettePanel palette;
    final GraphInlineEditor inlineEditor;
    final GraphContextMenu contextMenu;
    final GraphCanvasRenderer canvas;
    final GraphInputController input;

    GraphViewNode linkSourceNode;
    int linkSourcePin;
    GraphViewNode linkTargetNode;

    Button exitButton;
    GraphEditBox searchBox;

    public GraphEditorScreen(Screen parentScreen) {
        super(Component.translatable("envoys.gui.graph.title"));
        this.parentScreen = parentScreen;
        this.camera = new GraphCamera();
        this.palette = new GraphPalettePanel(this);
        this.inlineEditor = new GraphInlineEditor(this);
        this.contextMenu = new GraphContextMenu(this);
        this.canvas = new GraphCanvasRenderer(this);
        this.input = new GraphInputController(this);
    }

    @Override
    protected void init() {
        super.init();
        this.palette.clampPanelWidth();
        this.inlineEditor.clear();
        this.ensureStartNode();

        if (this.selectedNode != null && !this.nodes.contains(this.selectedNode)) {
            this.selectedNode = null;
            this.inlineEditor.resetExpandedOffers();
        }

        this.searchBox = new GraphEditBox(this.font, 0, 0, 100, 8,
                Component.translatable("envoys.gui.graph.search"));
        this.searchBox.setHint(Component.translatable("envoys.gui.graph.search"));
        this.searchBox.setBordered(false);
        this.searchBox.setTextColor(GraphTheme.COLOR_TEXT);
        this.searchBox.setHitPadding(5, 4);
        this.searchBox.setResponder(text -> this.palette.onSearchChanged());
        this.addRenderableWidget(this.searchBox);

        this.exitButton = new GraphFlatButton(0, 0, 100, 20,
                Component.translatable("envoys.gui.graph.exit"), GraphTheme.COLOR_DANGER,
                button -> this.onClose());
        this.addRenderableWidget(this.exitButton);
        this.palette.updateWidgetBounds();
        this.palette.clampPaletteScroll();

        if (this.selectedNode != null) {
            this.inlineEditor.refresh(this.camera.zoom);
        }
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(guiGraphics, mouseX, mouseY, partialTick);

        int canvasW = this.palette.panelLeft();
        guiGraphics.fill(0, 0, canvasW, this.height, 0xFF1A1A1A);
        this.canvas.renderGrid(guiGraphics, canvasW);

        guiGraphics.enableScissor(0, 0, canvasW, this.height);
        boolean overCanvas = this.isOverCanvas(mouseX, mouseY);
        GraphConnection hovered = overCanvas
                ? GraphGeometry.findConnectionAt(this.connections, this.nodes, this.camera, mouseX, mouseY)
                : null;
        this.canvas.renderConnections(guiGraphics, hovered);

        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(this.camera.panX, this.camera.panY, 0);
        guiGraphics.pose().scale((float) this.camera.zoom, (float) this.camera.zoom, 1);
        this.canvas.renderNodes(guiGraphics, mouseX, mouseY);
        guiGraphics.pose().popPose();

        this.inlineEditor.render(guiGraphics, mouseX, mouseY, partialTick);

        this.linkTargetNode = this.linkSourceNode != null && overCanvas
                ? GraphGeometry.findInputPinAt(this.nodes, this.camera, mouseX, mouseY) : null;
        this.canvas.renderPins(guiGraphics, mouseX, mouseY, overCanvas);
        if (this.linkSourceNode != null) {
            this.canvas.renderLinkPreview(guiGraphics, mouseX, mouseY);
        }
        guiGraphics.disableScissor();

        this.palette.render(guiGraphics, mouseX, mouseY);

        this.renderWidgets(guiGraphics, mouseX, mouseY, partialTick);

        this.canvas.renderPaletteGhost(guiGraphics, mouseX, mouseY);
        this.contextMenu.render(guiGraphics, mouseX, mouseY);
    }

    private void renderWidgets(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        for (GuiEventListener listener : this.children()) {
            if (listener instanceof Renderable renderable) {
                renderable.render(guiGraphics, mouseX, mouseY, partialTick);
            }
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        return this.input.mouseScrolled(mouseX, mouseY, scrollX, scrollY)
                || super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return this.input.mouseClicked(mouseX, mouseY, button)
                || super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        return this.input.mouseDragged(mouseX, mouseY, button, dragX, dragY)
                || super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        return this.input.mouseReleased(mouseX, mouseY, button)
                || super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        return this.input.keyPressed(keyCode, scanCode, modifiers)
                || super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char codePoint, int modifiers) {
        if (this.inlineEditor.isFocusedByScreen()) {
            return this.inlineEditor.charTyped(codePoint, modifiers);
        }
        return super.charTyped(codePoint, modifiers);
    }

    @Override
    public void onClose() {
        if (this.selectedNode != null) {
            GraphNodeNormalizer.normalize(this.selectedNode.kind, this.selectedNode.data);
            this.inlineEditor.clear();
        }
        this.contextMenu.close();
        if (this.parentScreen != null) {
            Minecraft.getInstance().setScreen(this.parentScreen);
        } else {
            super.onClose();
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private void ensureStartNode() {
        GraphViewNode start = null;
        List<String> removed = new ArrayList<>();
        for (int i = 0; i < this.nodes.size(); ) {
            GraphViewNode node = this.nodes.get(i);
            if (!node.isStart()) {
                i++;
                continue;
            }
            if (start == null) {
                start = node;
                i++;
            } else {
                removed.add(node.id);
                this.nodes.remove(i);
            }
        }
        for (String id : removed) {
            this.removeConnectionsFor(id);
        }
        if (start == null) {
            int x = (int) Math.round(
                    this.camera.screenToWorldX(this.palette.panelLeft() / 2.0) - NODE_WIDTH / 2.0);
            int y = (int) Math.round(
                    this.camera.screenToWorldY(this.height / 2.0) - NODE_HEIGHT / 2.0);
            this.nodes.add(0, new GraphViewNode("n" + this.nextNodeId++, GraphNodeKind.START, x, y));
        }
    }

    private void removeConnectionsFor(String id) {
        this.connections.removeIf(connection ->
                connection.fromId.equals(id) || connection.toId.equals(id));
    }

    void deleteNode(GraphViewNode node) {
        if (node == null || node.isStart()) {
            return;
        }
        if (node == this.selectedNode) {
            this.selectedNode = null;
            this.inlineEditor.resetExpandedOffers();
            this.inlineEditor.clear();
        }
        this.nodes.remove(node);
        this.removeConnectionsFor(node.id);
    }

    GraphViewNode duplicateNode(GraphViewNode node) {
        if (node == null || node.isStart()) {
            return null;
        }
        String newId = "n" + this.nextNodeId++;
        GraphNode dataCopy = new GraphNode(newId, node.kind.typeId());
        dataCopy.params.putAll(node.data.params);
        for (GraphNode.BranchOption option : node.data.options) {
            dataCopy.options.add(new GraphNode.BranchOption(option.key, option.label, null));
        }
        for (GraphNode.TradeOffer source : node.data.offers) {
            GraphNode.TradeOffer target = new GraphNode.TradeOffer();
            target.in1 = source.in1;
            target.in1count = source.in1count;
            target.in2 = source.in2;
            target.in2count = source.in2count;
            target.out = source.out;
            target.outcount = source.outcount;
            target.priceMultiplier = source.priceMultiplier;
            target.demand = source.demand;
            target.maxTrades = source.maxTrades;
            target.resetTime = source.resetTime;
            target.requiredLevel = source.requiredLevel;
            dataCopy.offers.add(target);
        }
        GraphViewNode copy = new GraphViewNode(newId, node.kind, node.x + 24, node.y + 24, dataCopy);
        this.nodes.add(copy);
        return copy;
    }

    void bringToFront(GraphViewNode node) {
        if (this.nodes.remove(node)) {
            this.nodes.add(node);
        }
    }

    void selectNode(GraphViewNode node) {
        if (node == null || node == this.selectedNode) {
            return;
        }
        if (this.selectedNode != null) {
            GraphNodeNormalizer.normalize(this.selectedNode.kind, this.selectedNode.data);
            this.inlineEditor.clear();
            this.selectedNode.expanded = false;
            this.selectedNode.updateHeight();
        }
        this.selectedNode = node;
        this.bringToFront(node);
        this.inlineEditor.onSelect(node, this.camera.zoom);
    }

    void deselectNode() {
        if (this.selectedNode == null) {
            return;
        }
        GraphNodeNormalizer.normalize(this.selectedNode.kind, this.selectedNode.data);
        this.inlineEditor.clear();
        this.selectedNode.expanded = false;
        this.selectedNode.updateHeight();
        this.selectedNode = null;
        this.inlineEditor.resetExpandedOffers();
    }

    void addNodeAt(GraphNodeKind kind, double worldX, double worldY) {
        if (kind == GraphNodeKind.START) {
            return;
        }
        this.nodes.add(new GraphViewNode("n" + this.nextNodeId++, kind,
                (int) Math.round(worldX), (int) Math.round(worldY)));
    }

    boolean isOverCanvas(double mouseX, double mouseY) {
        return mouseX >= 0 && mouseX < this.palette.panelLeft()
                && mouseY >= 0 && mouseY < this.height;
    }

    net.minecraft.client.gui.Font font() {
        return this.font;
    }

    void clearSearchFocus() {
        if (this.searchBox != null && this.getFocused() == this.searchBox) {
            this.setFocused(null);
        }
    }
}
