package com.frost.envoys.gui.graph;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

import com.frost.envoys.client.gui.script.GraphNode;
import com.mojang.math.Axis;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import org.lwjgl.glfw.GLFW;

public class GraphEditorScreen extends Screen {

    private static final int DEFAULT_PANEL_WIDTH = 180;
    private static final int MIN_PANEL_WIDTH = 140;
    private static final int MAX_PANEL_WIDTH = 360;
    private static final int PANEL_RESIZE_GRAB = 3;
    private static final int MIN_CANVAS_WIDTH = 160;

    private static final int NODE_WIDTH = GraphViewNode.BASE_WIDTH;
    private static final int NODE_HEIGHT = GraphViewNode.BASE_HEIGHT;

    private static final GraphNodeKind[] PALETTE_KINDS = Arrays.stream(GraphNodeKind.values())
            .filter(kind -> kind != GraphNodeKind.START)
            .toArray(GraphNodeKind[]::new);

    private static final double MIN_ZOOM = 0.1;
    private static final double MAX_ZOOM = 2.0;
    private static final double ZOOM_FACTOR = 1.15;
    private static final double TEXT_LOD_ZOOM = 0.35;

    private static final int GRID = 24;
    private static final int PALETTE_ROW_HEIGHT = 22;
    private static final int PALETTE_ROW_GAP = 6;
    private static final int PALETTE_TOP = 36;
    private static final int PANEL_PADDING = 12;
    private static final int PALETTE_STRIPE_WIDTH = 4;
    private static final int PALETTE_BOTTOM_MARGIN = 44;
    private static final int SCROLLBAR_WIDTH = 6;
    private static final int SCROLLBAR_MARGIN = 8;
    private static final int SCROLLBAR_THUMB_MIN = 24;
    private static final int SCROLLBAR_RADIUS = 3;
    private static final int SCROLLBAR_HIT_PADDING = 4;

    private static final int NODE_HEADER_HEIGHT = 20;
    private static final int NODE_PADDING = 8;
    private static final int NODE_ROW_HEIGHT = 22;
    private static final int NODE_FIELD_WIDTH = 168;
    private static final int NODE_CONTROL_SIZE = 16;
    private static final double INLINE_EDIT_MIN_ZOOM = 0.75;

    private static final int CONTEXT_WIDTH = 132;
    private static final int CONTEXT_ITEM_HEIGHT = 20;
    private static final int CONTEXT_PADDING = 4;

    private static final double PIN_BASE_RADIUS = 4.0;
    private static final double PIN_MIN_RADIUS = 1.5;
    private static final double PIN_MAX_RADIUS = 5.0;
    private static final double PIN_LOD_ZOOM = 0.25;
    private static final double PIN_HIT_RADIUS = 8.0;
    private static final double EDGE_HIT_RADIUS = 6.0;
    private static final int EDGE_SEGMENTS = 40;
    private static final int ARROW_LEN = 9;
    private static final int ARROW_HALF_WIDTH = 4;

    private static final int COLOR_EDGE = 0xFF8A8A8A;
    private static final int COLOR_EDGE_HOVER = 0xFF7FC8FF;
    private static final int COLOR_EDGE_PREVIEW = 0xCC7FC8FF;
    private static final int COLOR_EDGE_PREVIEW_VALID = 0xFF6FE06F;

    private final Screen parentScreen;

    private final List<GraphViewNode> nodes = new ArrayList<>();
    private final List<GraphConnection> connections = new ArrayList<>();
    private int nextNodeId = 1;

    private double zoom = 1.0;
    private double panX = 0;
    private double panY = 0;

    private GraphViewNode draggedNode;
    private double dragOffsetX;
    private double dragOffsetY;

    private boolean panning;
    private double lastMouseX;
    private double lastMouseY;

    private GraphNodeKind paletteDragKind;
    private boolean paletteDragMoved;
    private double palettePressX;
    private double palettePressY;

    private GraphViewNode linkSourceNode;
    private int linkSourcePin;
    private GraphViewNode linkTargetNode;

    private double paletteScroll;
    private boolean scrollbarDragging;
    private double scrollbarGrabOffset;
    private int scrollbarThumbY;
    private int scrollbarThumbHeight;

    private int panelWidth = DEFAULT_PANEL_WIDTH;
    private boolean resizingPanel;
    private Button exitButton;

    private GraphViewNode selectedNode;

    private final List<GuiEventListener> inlineWidgets = new ArrayList<>();
    private final List<InlineLabel> inlineLabels = new ArrayList<>();
    private int inlineCursor;
    private int inlineContentHeight;
    private GuiEventListener inlinePointerCapture;
    private GuiEventListener inlineFocused;
    private final Set<Integer> expandedTradeOffers = new HashSet<>();

    private GraphViewNode contextMenuNode;
    private int contextMenuX;
    private int contextMenuY;

    public GraphEditorScreen(Screen parentScreen) {
        super(Component.translatable("envoys.gui.graph.title"));
        this.parentScreen = parentScreen;
    }

    @Override
    protected void init() {
        super.init();
        this.clampPanelWidth();
        this.clearInlineWidgets();
        this.ensureStartNode();

        if (this.selectedNode != null && !this.nodes.contains(this.selectedNode)) {
            this.selectedNode = null;
            this.expandedTradeOffers.clear();
        }

        this.exitButton = Button.builder(Component.translatable("envoys.gui.graph.exit"), button -> this.onClose())
                .bounds(this.width - this.panelWidth + 15, this.height - 32, this.panelWidth - 30, 20).build();
        this.addRenderableWidget(this.exitButton);
        this.clampPaletteScroll();

        if (this.selectedNode != null) {
            this.selectedNode.expanded = this.zoom >= INLINE_EDIT_MIN_ZOOM;
            this.rebuildInlineWidgets();
        }
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(guiGraphics, mouseX, mouseY, partialTick);

        int canvasW = this.panelLeft();
        guiGraphics.fill(0, 0, canvasW, this.height, 0xFF1A1A1A);
        this.renderGrid(guiGraphics, canvasW);

        guiGraphics.enableScissor(0, 0, canvasW, this.height);
        boolean overCanvas = this.isOverCanvas(mouseX, mouseY);
        GraphConnection hovered = overCanvas ? this.findConnectionAt(mouseX, mouseY) : null;
        this.renderConnections(guiGraphics, hovered);

        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(this.panX, this.panY, 0);
        guiGraphics.pose().scale((float) this.zoom, (float) this.zoom, 1);
        this.renderNodes(guiGraphics, mouseX, mouseY);
        guiGraphics.pose().popPose();

        this.renderInlineWidgets(guiGraphics, mouseX, mouseY, partialTick);

        this.linkTargetNode = this.linkSourceNode != null && overCanvas
                ? this.findInputPinAt(mouseX, mouseY) : null;
        this.renderPins(guiGraphics, mouseX, mouseY, overCanvas);
        if (this.linkSourceNode != null) {
            this.renderLinkPreview(guiGraphics, mouseX, mouseY);
        }
        guiGraphics.disableScissor();

        this.renderPanel(guiGraphics, mouseX, mouseY);

        this.renderWidgets(guiGraphics, mouseX, mouseY, partialTick);

        this.renderPaletteGhost(guiGraphics, mouseX, mouseY);
        this.renderContextMenu(guiGraphics, mouseX, mouseY);
    }

    private void renderWidgets(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        for (GuiEventListener listener : this.children()) {
            if (listener instanceof Renderable renderable) {
                renderable.render(guiGraphics, mouseX, mouseY, partialTick);
            }
        }
    }

    private void renderGrid(GuiGraphics guiGraphics, int canvasW) {
        double step = GRID * this.zoom;
        while (step < 8.0) {
            step *= 2.0;
        }
        double ox = this.panX % step;
        if (ox < 0) {
            ox += step;
        }
        double oy = this.panY % step;
        if (oy < 0) {
            oy += step;
        }

        for (double x = ox; x < canvasW; x += step) {
            long index = Math.round((x - this.panX) / step);
            int color = Math.floorMod(index, 5L) == 0L ? 0xFF303030 : 0xFF242424;
            guiGraphics.fill((int) x, 0, (int) x + 1, this.height, color);
        }
        for (double y = oy; y < this.height; y += step) {
            long index = Math.round((y - this.panY) / step);
            int color = Math.floorMod(index, 5L) == 0L ? 0xFF303030 : 0xFF242424;
            guiGraphics.fill(0, (int) y, canvasW, (int) y + 1, color);
        }
    }

    private void renderNodes(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        double worldX = this.screenToWorldX(mouseX);
        double worldY = this.screenToWorldY(mouseY);
        for (GraphViewNode node : this.nodes) {
            this.renderNode(guiGraphics, node, worldX, worldY);
        }
    }

    private void renderInlineWidgets(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        GraphViewNode node = this.selectedNode;
        if (node == null || !node.expanded) {
            return;
        }
        double localMouseX = this.screenToWorldX(mouseX) - node.x;
        double localMouseY = this.screenToWorldY(mouseY) - node.y;

        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate((float) this.worldToScreenX(node.x),
                (float) this.worldToScreenY(node.y), 0.0F);
        guiGraphics.pose().scale((float) this.zoom, (float) this.zoom, 1.0F);
        for (InlineLabel label : this.inlineLabels) {
            guiGraphics.drawString(this.font, label.text(), label.x(), label.y(), label.color(), false);
        }
        for (GuiEventListener widget : this.inlineWidgets) {
            if (widget instanceof Renderable renderable) {
                renderable.render(guiGraphics, (int) localMouseX, (int) localMouseY, partialTick);
            }
        }
        guiGraphics.pose().popPose();
    }

    private void renderNode(GuiGraphics guiGraphics, GraphViewNode node, double worldX, double worldY) {
        boolean hover = worldX >= node.x && worldX <= node.x + node.width
                && worldY >= node.y && worldY <= node.y + node.height;
        boolean selected = node == this.selectedNode;
        int border = selected ? 0xFF7FC8FF : (hover ? 0xFFAAAAAA : 0xFF555555);

        this.fillRoundedRect(guiGraphics, node.x, node.y, node.width, node.height, 4, 0xFF2A2A2A);
        this.fillRoundedRect(guiGraphics, node.x, node.y, node.width, 20, 4, node.kind.color());
        guiGraphics.renderOutline(node.x, node.y, node.width, node.height, border);

        if (this.zoom >= TEXT_LOD_ZOOM) {
            guiGraphics.drawString(this.font, node.kind.display(), node.x + 8, node.y + 6, 0xFFFFFF, false);
            if (selected && !node.expanded) {
                guiGraphics.drawString(this.font, Component.translatable("envoys.gui.graph.inline.zoom_hint"),
                        node.x + 8, node.y + NODE_HEADER_HEIGHT + 2, 0xFF9A9A9A, false);
            } else if (node.expanded) {
                Component idText = Component.literal(node.id);
                int idWidth = this.font.width(idText);
                guiGraphics.drawString(this.font, idText, node.x + node.width - 8 - idWidth,
                        node.y + 6, 0xFF9A9A9A, false);
            } else {
                guiGraphics.drawString(this.font, node.id, node.x + 8, node.y + node.height - 14,
                        0xFF9A9A9A, false);
            }
        }
    }

    private void renderConnections(GuiGraphics guiGraphics, GraphConnection hovered) {
        for (GraphConnection connection : this.connections) {
            Curve curve = this.connectionCurve(connection);
            if (curve == null) {
                continue;
            }
            boolean hover = connection == hovered;
            this.drawCurve(guiGraphics, curve, hover ? 3 : 2, hover ? COLOR_EDGE_HOVER : COLOR_EDGE);
        }
    }

    private void renderPins(GuiGraphics guiGraphics, int mouseX, int mouseY, boolean overCanvas) {
        if (this.zoom < PIN_LOD_ZOOM) {
            return;
        }
        int radius = this.pinScreenRadius();
        for (GraphViewNode node : this.nodes) {
            if (node.acceptsIncoming()) {
                double inputX = this.inputPinScreenX(node);
                double inputY = this.inputPinScreenY(node);
                boolean inputHover = overCanvas
                        && distanceSq(mouseX, mouseY, inputX, inputY) <= PIN_HIT_RADIUS * PIN_HIT_RADIUS;
                boolean inputTarget = this.linkSourceNode != null && this.linkTargetNode == node
                        && node != this.linkSourceNode;
                int inputColor = inputHover || inputTarget ? 0xFFFFFFFF : 0xFFB0B0B0;
                this.drawPin(guiGraphics, inputX, inputY, radius, inputColor);
            }

            for (int pin = 0; pin < node.outputPinCount(); pin++) {
                double outputX = this.outputPinScreenX(node);
                double outputY = this.outputPinScreenY(node, pin);
                boolean outputHover = overCanvas
                        && distanceSq(mouseX, mouseY, outputX, outputY) <= PIN_HIT_RADIUS * PIN_HIT_RADIUS;
                boolean outputSource = this.linkSourceNode == node && this.linkSourcePin == pin;
                int outputColor = outputHover || outputSource ? 0xFFFFFFFF : 0xFF7FC8FF;
                this.drawPin(guiGraphics, outputX, outputY, radius, outputColor);
            }
        }
    }

    private void renderLinkPreview(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        if (this.linkSourceNode == null) {
            return;
        }
        double x1 = this.outputPinScreenX(this.linkSourceNode);
        double y1 = this.outputPinScreenY(this.linkSourceNode, this.linkSourcePin);
        boolean validTarget = this.linkTargetNode != null && this.linkTargetNode != this.linkSourceNode;
        double x2 = validTarget ? this.inputPinScreenX(this.linkTargetNode) : mouseX;
        double y2 = validTarget ? this.inputPinScreenY(this.linkTargetNode) : mouseY;
        int color = validTarget ? COLOR_EDGE_PREVIEW_VALID : COLOR_EDGE_PREVIEW;
        this.drawCurve(guiGraphics, Curve.between(x1, y1, x2, y2), 2, color);
    }

    private void renderPanel(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        this.clampPaletteScroll();

        int panelX = this.panelLeft();
        guiGraphics.fill(panelX, 0, this.width, this.height, 0xFF232323);
        guiGraphics.fill(panelX, 0, panelX + 1, this.height, 0xFF3A3A3A);

        guiGraphics.drawString(this.font, Component.translatable("envoys.gui.graph.palette"),
                panelX + PANEL_PADDING, 12, 0xFFFFFF, false);

        int viewTop = this.paletteViewTop();
        int viewBottom = this.paletteViewBottom();
        if (viewBottom <= viewTop) {
            this.scrollbarThumbY = 0;
            this.scrollbarThumbHeight = 0;
            return;
        }

        int rowX = panelX + PANEL_PADDING;
        int rowRight = this.paletteRowRight();
        int hoveredRow = this.paletteRowAt(mouseX, mouseY);
        GraphNodeKind[] kinds = PALETTE_KINDS;

        guiGraphics.enableScissor(panelX, viewTop, this.width, viewBottom);
        for (int i = 0; i < kinds.length; i++) {
            int rowY = PALETTE_TOP + i * (PALETTE_ROW_HEIGHT + PALETTE_ROW_GAP)
                    - (int) Math.round(this.paletteScroll);
            if (rowY + PALETTE_ROW_HEIGHT < viewTop || rowY > viewBottom) {
                continue;
            }
            boolean hover = hoveredRow == i;
            guiGraphics.fill(rowX, rowY, rowRight, rowY + PALETTE_ROW_HEIGHT,
                    hover ? 0xFF3A3A3A : 0xFF2E2E2E);
            guiGraphics.fill(rowX, rowY, rowX + PALETTE_STRIPE_WIDTH, rowY + PALETTE_ROW_HEIGHT,
                    kinds[i].color());
            guiGraphics.drawString(this.font, kinds[i].display(),
                    rowX + PALETTE_STRIPE_WIDTH + 6, rowY + (PALETTE_ROW_HEIGHT - 8) / 2, 0xFFFFFF, false);
        }
        guiGraphics.disableScissor();

        this.renderScrollbar(guiGraphics, mouseX, mouseY, viewTop, viewBottom);
    }

    private void renderScrollbar(GuiGraphics guiGraphics, int mouseX, int mouseY, int viewTop, int viewBottom) {
        double maxScroll = this.paletteMaxScroll();
        int viewportHeight = viewBottom - viewTop;
        if (maxScroll <= 0 || viewportHeight <= 0) {
            this.scrollbarThumbY = 0;
            this.scrollbarThumbHeight = 0;
            return;
        }

        int trackX = this.width - SCROLLBAR_MARGIN - SCROLLBAR_WIDTH;
        this.fillRoundedRect(guiGraphics, trackX, viewTop, SCROLLBAR_WIDTH, viewportHeight,
                SCROLLBAR_RADIUS, 0xFF1B1B1B);

        int contentHeight = Math.max(1, this.paletteContentHeight());
        int thumbHeight = Math.max(SCROLLBAR_THUMB_MIN, viewportHeight * viewportHeight / contentHeight);
        thumbHeight = Math.min(thumbHeight, viewportHeight);
        int thumbY = viewTop + (int) ((viewportHeight - thumbHeight) * (this.paletteScroll / maxScroll));

        int thumbColor = this.scrollbarDragging ? 0xFFB0B0B0
                : (this.isOverScrollbarThumb(mouseX, mouseY) ? 0xFF8C8C8C : 0xFF5A5A5A);
        this.fillRoundedRect(guiGraphics, trackX + 1, thumbY, SCROLLBAR_WIDTH - 2, thumbHeight, 2, thumbColor);

        this.scrollbarThumbY = thumbY;
        this.scrollbarThumbHeight = thumbHeight;
    }

    private void renderPaletteGhost(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        if (this.paletteDragKind == null || !this.paletteDragMoved
                || !this.isOverCanvas(mouseX, mouseY)) {
            return;
        }
        int ghostX = (int) Math.round(this.screenToWorldX(mouseX) - NODE_WIDTH / 2.0);
        int ghostY = (int) Math.round(this.screenToWorldY(mouseY) - NODE_HEIGHT / 2.0);

        guiGraphics.enableScissor(0, 0, this.panelLeft(), this.height);
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(this.panX, this.panY, 0);
        guiGraphics.pose().scale((float) this.zoom, (float) this.zoom, 1);
        this.fillRoundedRect(guiGraphics, ghostX, ghostY, NODE_WIDTH, NODE_HEIGHT, 4, 0x802A2A2A);
        this.fillRoundedRect(guiGraphics, ghostX, ghostY, NODE_WIDTH, 20, 4,
                (this.paletteDragKind.color() & 0x00FFFFFF) | 0x80000000);
        guiGraphics.pose().popPose();
        guiGraphics.disableScissor();
    }

    private Curve connectionCurve(GraphConnection connection) {
        GraphViewNode from = this.findNode(connection.fromId);
        GraphViewNode to = this.findNode(connection.toId);
        if (from == null || to == null) {
            return null;
        }
        int pin = Math.max(0, Math.min(connection.fromPin, from.outputPinCount() - 1));
        return Curve.between(
                this.outputPinScreenX(from), this.outputPinScreenY(from, pin),
                this.inputPinScreenX(to), this.inputPinScreenY(to));
    }

    private void drawCurve(GuiGraphics guiGraphics, Curve curve, int thickness, int color) {
        double previousX = curve.x(0.0);
        double previousY = curve.y(0.0);
        for (int i = 1; i <= EDGE_SEGMENTS; i++) {
            double t = i / (double) EDGE_SEGMENTS;
            double x = curve.x(t);
            double y = curve.y(t);
            this.drawThickLine(guiGraphics, previousX, previousY, x, y, thickness, color);
            previousX = x;
            previousY = y;
        }
        this.drawArrow(guiGraphics, curve, color);
    }

    private void drawThickLine(GuiGraphics guiGraphics, double x1, double y1, double x2, double y2,
                               int thickness, int color) {
        double dx = x2 - x1;
        double dy = y2 - y1;
        double length = Math.hypot(dx, dy);
        if (length < 0.01) {
            return;
        }
        int half = thickness / 2;
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(x1, y1, 0.0);
        guiGraphics.pose().mulPose(Axis.ZP.rotation((float) Math.atan2(dy, dx)));
        guiGraphics.fill(0, -half, (int) Math.ceil(length) + 1, thickness - half, color);
        guiGraphics.pose().popPose();
    }

    private void drawArrow(GuiGraphics guiGraphics, Curve curve, int color) {
        double t = 0.5;
        double px = curve.x(t);
        double py = curve.y(t);
        double dx = curve.dx(t);
        double dy = curve.dy(t);
        double length = Math.hypot(dx, dy);
        if (length < 1.0E-4) {
            dx = 1.0;
            dy = 0.0;
            length = 1.0;
        }
        dx /= length;
        dy /= length;

        double half = ARROW_LEN / 2.0;
        double tipX = px + dx * half;
        double tipY = py + dy * half;
        double baseX = px - dx * half;
        double baseY = py - dy * half;
        double perpX = -dy;
        double perpY = dx;
        double leftX = baseX + perpX * ARROW_HALF_WIDTH;
        double leftY = baseY + perpY * ARROW_HALF_WIDTH;
        double rightX = baseX - perpX * ARROW_HALF_WIDTH;
        double rightY = baseY - perpY * ARROW_HALF_WIDTH;

        this.fillTriangle(guiGraphics, tipX, tipY, leftX, leftY, rightX, rightY, color);
    }

    private void fillTriangle(GuiGraphics guiGraphics, double x1, double y1, double x2, double y2,
                              double x3, double y3, int color) {
        int minY = (int) Math.floor(Math.min(y1, Math.min(y2, y3)));
        int maxY = (int) Math.ceil(Math.max(y1, Math.max(y2, y3)));
        double[] intersections = new double[3];
        for (int y = minY; y <= maxY; y++) {
            double scanY = y + 0.5;
            int count = 0;
            count = addIntersection(intersections, count, x1, y1, x2, y2, scanY);
            count = addIntersection(intersections, count, x2, y2, x3, y3, scanY);
            count = addIntersection(intersections, count, x3, y3, x1, y1, scanY);
            if (count >= 2) {
                double minX = Math.min(intersections[0], intersections[1]);
                double maxX = Math.max(intersections[0], intersections[1]);
                guiGraphics.fill((int) Math.floor(minX), y, (int) Math.ceil(maxX), y + 1, color);
            }
        }
    }

    private static int addIntersection(double[] intersections, int count, double ax, double ay,
                                       double bx, double by, double y) {
        if (count >= intersections.length) {
            return count;
        }
        if ((ay <= y && by > y) || (by <= y && ay > y)) {
            double t = (y - ay) / (by - ay);
            intersections[count] = ax + t * (bx - ax);
            return count + 1;
        }
        return count;
    }

    private GraphConnection findConnectionAt(double mouseX, double mouseY) {
        double hitSq = EDGE_HIT_RADIUS * EDGE_HIT_RADIUS;
        for (int i = this.connections.size() - 1; i >= 0; i--) {
            GraphConnection connection = this.connections.get(i);
            Curve curve = this.connectionCurve(connection);
            if (curve == null) {
                continue;
            }
            for (int step = 0; step < 96; step++) {
                double t0 = step / 96.0;
                double t1 = (step + 1) / 96.0;
                if (distanceToSegmentSq(mouseX, mouseY,
                        curve.x(t0), curve.y(t0), curve.x(t1), curve.y(t1)) <= hitSq) {
                    return connection;
                }
            }
        }
        return null;
    }

    private void fillRoundedRect(GuiGraphics guiGraphics, int x, int y, int width, int height, int radius, int color) {
        int r = Math.min(radius, Math.min(width, height) / 2);
        guiGraphics.fill(x + r, y, x + width - r, y + height, color);
        guiGraphics.fill(x, y + r, x + r, y + height - r, color);
        guiGraphics.fill(x + width - r, y + r, x + width, y + height - r, color);
    }

    private void fillCircle(GuiGraphics guiGraphics, int centerX, int centerY, int radius, int color) {
        int radiusSq = radius * radius;
        for (int dy = -radius; dy <= radius; dy++) {
            int dx = (int) Math.sqrt(radiusSq - dy * dy);
            guiGraphics.fill(centerX - dx, centerY + dy, centerX + dx + 1, centerY + dy + 1, color);
        }
    }

    private void drawPin(GuiGraphics guiGraphics, double x, double y, int radius, int color) {
        int centerX = (int) Math.round(x);
        int centerY = (int) Math.round(y);
        this.fillCircle(guiGraphics, centerX, centerY, radius, 0xFF1A1A1A);
        this.fillCircle(guiGraphics, centerX, centerY, Math.max(1, radius - 1), color);
    }

    private int pinScreenRadius() {
        return (int) Math.round(clamp(PIN_BASE_RADIUS * this.zoom, PIN_MIN_RADIUS, PIN_MAX_RADIUS));
    }

    private int panelLeft() {
        return this.width - this.panelWidth;
    }

    private boolean isOverPanel(double mouseX, double mouseY) {
        return mouseX >= this.panelLeft() && mouseX <= this.width && mouseY >= 0 && mouseY <= this.height;
    }

    private int paletteViewTop() {
        return PALETTE_TOP;
    }

    private int paletteViewBottom() {
        return this.height - PALETTE_BOTTOM_MARGIN;
    }

    private int paletteContentHeight() {
        int count = PALETTE_KINDS.length;
        return count * PALETTE_ROW_HEIGHT + Math.max(0, count - 1) * PALETTE_ROW_GAP;
    }

    private double paletteMaxScroll() {
        int viewportHeight = Math.max(0, this.paletteViewBottom() - this.paletteViewTop());
        return Math.max(0.0, this.paletteContentHeight() - viewportHeight);
    }

    private int paletteRowRight() {
        return this.width - PANEL_PADDING - (SCROLLBAR_WIDTH + SCROLLBAR_MARGIN + 4);
    }

    private void clampPaletteScroll() {
        this.paletteScroll = clamp(this.paletteScroll, 0.0, this.paletteMaxScroll());
    }

    private int paletteRowAt(double mouseX, double mouseY) {
        if (!this.isOverPanel(mouseX, mouseY)) {
            return -1;
        }
        int rowX = this.panelLeft() + PANEL_PADDING;
        int rowRight = this.paletteRowRight();
        if (mouseX < rowX || mouseX > rowRight) {
            return -1;
        }
        int viewTop = this.paletteViewTop();
        int viewBottom = this.paletteViewBottom();
        if (mouseY < viewTop || mouseY >= viewBottom) {
            return -1;
        }
        GraphNodeKind[] kinds = PALETTE_KINDS;
        for (int i = 0; i < kinds.length; i++) {
            int rowY = PALETTE_TOP + i * (PALETTE_ROW_HEIGHT + PALETTE_ROW_GAP)
                    - (int) Math.round(this.paletteScroll);
            if (mouseY >= rowY && mouseY < rowY + PALETTE_ROW_HEIGHT) {
                return i;
            }
        }
        return -1;
    }

    private boolean isOverScrollbarThumb(double mouseX, double mouseY) {
        if (this.scrollbarThumbHeight <= 0) {
            return false;
        }
        int trackX = this.width - SCROLLBAR_MARGIN - SCROLLBAR_WIDTH;
        return mouseX >= trackX - SCROLLBAR_HIT_PADDING && mouseX <= trackX + SCROLLBAR_WIDTH + SCROLLBAR_HIT_PADDING
                && mouseY >= this.scrollbarThumbY && mouseY <= this.scrollbarThumbY + this.scrollbarThumbHeight;
    }

    private boolean isOverResizeHandle(double mouseX, double mouseY) {
        int left = this.panelLeft();
        return mouseY >= 0 && mouseY <= this.height
                && mouseX >= left - PANEL_RESIZE_GRAB && mouseX <= left + PANEL_RESIZE_GRAB;
    }

    private void clampPanelWidth() {
        int max = Math.max(MIN_PANEL_WIDTH, Math.min(MAX_PANEL_WIDTH, this.width - MIN_CANVAS_WIDTH));
        this.panelWidth = (int) clamp(this.panelWidth, MIN_PANEL_WIDTH, max);
    }

    private void updateExitButtonBounds() {
        if (this.exitButton != null) {
            this.exitButton.setX(this.width - this.panelWidth + 15);
            this.exitButton.setY(this.height - 32);
            this.exitButton.setWidth(this.panelWidth - 30);
        }
    }

    private double inputPinScreenX(GraphViewNode node) {
        return this.worldToScreenX(node.x);
    }

    private double inputPinScreenY(GraphViewNode node) {
        return this.worldToScreenY(node.y + node.height / 2.0);
    }

    private double outputPinScreenX(GraphViewNode node) {
        return this.worldToScreenX(node.x + node.width);
    }

    private double outputPinScreenY(GraphViewNode node, int pin) {
        return this.worldToScreenY(this.outputPinWorldY(node, pin));
    }

    private double outputPinWorldY(GraphViewNode node, int pin) {
        double center = node.y + node.height / 2.0;
        int count = node.outputPinCount();
        if (count <= 1) {
            return center;
        }
        double topLimit = node.y + 22.0;
        double bottomLimit = node.y + node.height - 8.0;
        double symmetricSpan = Math.min(bottomLimit - center, center - topLimit) * 2.0;
        double spacing = Math.min(18.0, Math.max(4.0, symmetricSpan) / (count - 1));
        return center + (pin - (count - 1) / 2.0) * spacing;
    }

    private PinRef findOutputPinAt(double mouseX, double mouseY) {
        if (this.zoom < PIN_LOD_ZOOM) {
            return null;
        }
        double hitSq = PIN_HIT_RADIUS * PIN_HIT_RADIUS;
        for (int i = this.nodes.size() - 1; i >= 0; i--) {
            GraphViewNode node = this.nodes.get(i);
            for (int pin = 0; pin < node.outputPinCount(); pin++) {
                if (distanceSq(mouseX, mouseY, this.outputPinScreenX(node), this.outputPinScreenY(node, pin)) <= hitSq) {
                    return new PinRef(node, pin);
                }
            }
        }
        return null;
    }

    private GraphViewNode findInputPinAt(double mouseX, double mouseY) {
        if (this.zoom < PIN_LOD_ZOOM) {
            return null;
        }
        double hitSq = PIN_HIT_RADIUS * PIN_HIT_RADIUS;
        for (int i = this.nodes.size() - 1; i >= 0; i--) {
            GraphViewNode node = this.nodes.get(i);
            if (!node.acceptsIncoming()) {
                continue;
            }
            if (distanceSq(mouseX, mouseY, this.inputPinScreenX(node), this.inputPinScreenY(node)) <= hitSq) {
                return node;
            }
        }
        return null;
    }

    private GraphViewNode findNode(String id) {
        for (GraphViewNode node : this.nodes) {
            if (node.id.equals(id)) {
                return node;
            }
        }
        return null;
    }

    private double screenToWorldX(double screenX) {
        return (screenX - this.panX) / this.zoom;
    }

    private double screenToWorldY(double screenY) {
        return (screenY - this.panY) / this.zoom;
    }

    private double worldToScreenX(double worldX) {
        return worldX * this.zoom + this.panX;
    }

    private double worldToScreenY(double worldY) {
        return worldY * this.zoom + this.panY;
    }

    private boolean isOverCanvas(double mouseX, double mouseY) {
        return mouseX >= 0 && mouseX < this.panelLeft()
                && mouseY >= 0 && mouseY < this.height;
    }

    private GraphViewNode findNodeAt(double worldX, double worldY) {
        for (int i = this.nodes.size() - 1; i >= 0; i--) {
            GraphViewNode node = this.nodes.get(i);
            if (worldX >= node.x && worldX <= node.x + node.width
                    && worldY >= node.y && worldY <= node.y + node.height) {
                return node;
            }
        }
        return null;
    }

    private void addNodeAt(GraphNodeKind kind, double worldX, double worldY) {
        if (kind == GraphNodeKind.START) {
            return;
        }
        this.nodes.add(new GraphViewNode("n" + this.nextNodeId++, kind,
                (int) Math.round(worldX), (int) Math.round(worldY)));
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (this.isOverPanel(mouseX, mouseY)) {
            double maxScroll = this.paletteMaxScroll();
            if (scrollY != 0 && maxScroll > 0) {
                this.paletteScroll = clamp(
                        this.paletteScroll - scrollY * (PALETTE_ROW_HEIGHT + PALETTE_ROW_GAP), 0.0, maxScroll);
            }
            return true;
        }
        if (scrollY == 0 || !this.isOverCanvas(mouseX, mouseY)) {
            return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        }
        double worldX = this.screenToWorldX(mouseX);
        double worldY = this.screenToWorldY(mouseY);
        double factor = scrollY > 0 ? ZOOM_FACTOR : 1.0 / ZOOM_FACTOR;
        double newZoom = clamp(this.zoom * factor, MIN_ZOOM, MAX_ZOOM);
        this.panX = mouseX - worldX * newZoom;
        this.panY = mouseY - worldY * newZoom;
        this.zoom = newZoom;
        this.updateSelectedNodeExpansion();
        return true;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (this.contextMenuNode != null) {
            return this.handleContextMenuClick(mouseX, mouseY, button);
        }

        if (button == 0 && this.isOverResizeHandle(mouseX, mouseY)) {
            this.resizingPanel = true;
            return true;
        }

        if (button == 1) {
            if (this.isOverCanvas(mouseX, mouseY)) {
                GraphViewNode node = this.findNodeAt(this.screenToWorldX(mouseX), this.screenToWorldY(mouseY));
                if (node != null) {
                    this.openContextMenu(node, mouseX, mouseY);
                    return true;
                }
                GraphConnection connection = this.findConnectionAt(mouseX, mouseY);
                if (connection != null) {
                    this.connections.remove(connection);
                    return true;
                }
            }
            return super.mouseClicked(mouseX, mouseY, button);
        }

        if (button == 2) {
            if (this.isOverCanvas(mouseX, mouseY)) {
                this.panning = true;
                this.lastMouseX = mouseX;
                this.lastMouseY = mouseY;
                return true;
            }
            return super.mouseClicked(mouseX, mouseY, button);
        }

        if (button == 0) {
            if (this.isOverCanvas(mouseX, mouseY)) {
                if (this.dispatchInlineClick(mouseX, mouseY, button)) {
                    return true;
                }
                if (this.zoom >= PIN_LOD_ZOOM) {
                    PinRef outputPin = this.findOutputPinAt(mouseX, mouseY);
                    if (outputPin != null) {
                        this.linkSourceNode = outputPin.node();
                        this.linkSourcePin = outputPin.pin();
                        this.linkTargetNode = null;
                        return true;
                    }
                    if (this.findInputPinAt(mouseX, mouseY) != null) {
                        return true;
                    }
                }
                double worldX = this.screenToWorldX(mouseX);
                double worldY = this.screenToWorldY(mouseY);
                GraphViewNode node = this.findNodeAt(worldX, worldY);
                if (node != null) {
                    if (node == this.selectedNode && this.inlineFocused != null) {
                        this.setFocused(null);
                        this.inlineFocused = null;
                    }
                    this.selectNode(node);
                    this.bringToFront(node);
                    this.draggedNode = node;
                    this.dragOffsetX = worldX - node.x;
                    this.dragOffsetY = worldY - node.y;
                } else {
                    this.deselectNode();
                }
                return true;
            }
            if (this.isOverPanel(mouseX, mouseY)) {
                if (this.isOverScrollbarThumb(mouseX, mouseY)) {
                    this.scrollbarDragging = true;
                    this.scrollbarGrabOffset = mouseY - this.scrollbarThumbY;
                    return true;
                }
                int row = this.paletteRowAt(mouseX, mouseY);
                if (row >= 0) {
                    this.paletteDragKind = PALETTE_KINDS[row];
                    this.paletteDragMoved = false;
                    this.palettePressX = mouseX;
                    this.palettePressY = mouseY;
                    return true;
                }
                return super.mouseClicked(mouseX, mouseY, button);
            }
        }

        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (this.inlinePointerCapture != null && button == 0) {
            GraphViewNode node = this.selectedNode;
            if (node != null) {
                double localX = this.screenToWorldX(mouseX) - node.x;
                double localY = this.screenToWorldY(mouseY) - node.y;
                this.inlinePointerCapture.mouseDragged(localX, localY, button, dragX, dragY);
            }
            return true;
        }
        if (this.resizingPanel && button == 0) {
            int maxWidth = Math.max(MIN_PANEL_WIDTH,
                    Math.min(MAX_PANEL_WIDTH, this.width - MIN_CANVAS_WIDTH));
            this.panelWidth = (int) clamp(this.width - mouseX, MIN_PANEL_WIDTH, maxWidth);
            this.updateExitButtonBounds();
            this.clampPaletteScroll();
            return true;
        }
        if (this.linkSourceNode != null && button == 0) {
            return true;
        }
        if (this.scrollbarDragging && button == 0) {
            double maxScroll = this.paletteMaxScroll();
            int viewTop = this.paletteViewTop();
            int viewBottom = this.paletteViewBottom();
            int trackHeight = viewBottom - viewTop;
            int contentHeight = Math.max(1, this.paletteContentHeight());
            int thumbHeight = Math.min(trackHeight,
                    Math.max(SCROLLBAR_THUMB_MIN, trackHeight * trackHeight / contentHeight));
            if (maxScroll > 0 && trackHeight > thumbHeight) {
                double ratio = (mouseY - viewTop - this.scrollbarGrabOffset) / (double) (trackHeight - thumbHeight);
                this.paletteScroll = clamp(maxScroll * ratio, 0.0, maxScroll);
            }
            return true;
        }
        if (this.paletteDragKind != null && button == 0) {
            if (Math.hypot(mouseX - this.palettePressX, mouseY - this.palettePressY) > 4) {
                this.paletteDragMoved = true;
            }
            return true;
        }
        if (this.draggedNode != null && button == 0) {
            this.draggedNode.x = (int) Math.round(this.screenToWorldX(mouseX) - this.dragOffsetX);
            this.draggedNode.y = (int) Math.round(this.screenToWorldY(mouseY) - this.dragOffsetY);
            return true;
        }
        if (this.panning && button == 2) {
            this.panX += mouseX - this.lastMouseX;
            this.panY += mouseY - this.lastMouseY;
            this.lastMouseX = mouseX;
            this.lastMouseY = mouseY;
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (this.inlinePointerCapture != null && button == 0) {
            GraphViewNode node = this.selectedNode;
            if (node != null) {
                double localX = this.screenToWorldX(mouseX) - node.x;
                double localY = this.screenToWorldY(mouseY) - node.y;
                this.inlinePointerCapture.mouseReleased(localX, localY, button);
            }
            this.inlinePointerCapture = null;
            return true;
        }
        if (this.resizingPanel && button == 0) {
            this.resizingPanel = false;
            return true;
        }
        if (this.linkSourceNode != null && button == 0) {
            GraphViewNode target = this.isOverCanvas(mouseX, mouseY) ? this.findInputPinAt(mouseX, mouseY) : null;
            if (target != null && target != this.linkSourceNode && target.acceptsIncoming()) {
                String fromId = this.linkSourceNode.id;
                int fromPin = this.linkSourcePin;
                this.connections.removeIf(connection ->
                        connection.fromId.equals(fromId) && connection.fromPin == fromPin);
                this.connections.add(new GraphConnection(fromId, fromPin, target.id));
            }
            this.linkSourceNode = null;
            this.linkSourcePin = 0;
            this.linkTargetNode = null;
            return true;
        }
        if (this.scrollbarDragging && button == 0) {
            this.scrollbarDragging = false;
            return true;
        }
        if (this.paletteDragKind != null && button == 0) {
            if (this.paletteDragMoved) {
                if (this.isOverCanvas(mouseX, mouseY)) {
                    this.addNodeAt(this.paletteDragKind,
                            this.screenToWorldX(mouseX) - NODE_WIDTH / 2.0,
                            this.screenToWorldY(mouseY) - NODE_HEIGHT / 2.0);
                }
            } else {
                double centerX = this.screenToWorldX(this.panelLeft() / 2.0);
                double centerY = this.screenToWorldY(this.height / 2.0);
                this.addNodeAt(this.paletteDragKind, centerX - NODE_WIDTH / 2.0, centerY - NODE_HEIGHT / 2.0);
            }
            this.paletteDragKind = null;
            this.paletteDragMoved = false;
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
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (this.contextMenuNode != null) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                this.contextMenuNode = null;
            }
            return true;
        }
        if (this.inlineFocused != null) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                this.setFocused(null);
                this.inlineFocused = null;
                return true;
            }
            if (this.inlineFocused.keyPressed(keyCode, scanCode, modifiers)) {
                return true;
            }
            return super.keyPressed(keyCode, scanCode, modifiers);
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char codePoint, int modifiers) {
        if (this.inlineFocused != null) {
            return this.inlineFocused.charTyped(codePoint, modifiers);
        }
        return super.charTyped(codePoint, modifiers);
    }

    @Override
    public void onClose() {
        if (this.selectedNode != null) {
            this.normalizeNodeValues(this.selectedNode);
            this.clearInlineWidgets();
        }
        this.contextMenuNode = null;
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
            int x = (int) Math.round(this.screenToWorldX(this.panelLeft() / 2.0) - NODE_WIDTH / 2.0);
            int y = (int) Math.round(this.screenToWorldY(this.height / 2.0) - NODE_HEIGHT / 2.0);
            this.nodes.add(0, new GraphViewNode("n" + this.nextNodeId++, GraphNodeKind.START, x, y));
        }
    }

    private void removeConnectionsFor(String id) {
        this.connections.removeIf(connection ->
                connection.fromId.equals(id) || connection.toId.equals(id));
    }

    private void deleteNode(GraphViewNode node) {
        if (node == null || node.isStart()) {
            return;
        }
        if (node == this.selectedNode) {
            this.selectedNode = null;
            this.expandedTradeOffers.clear();
            this.clearInlineWidgets();
        }
        this.nodes.remove(node);
        this.removeConnectionsFor(node.id);
    }

    private GraphViewNode duplicateNode(GraphViewNode node) {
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

    private void bringToFront(GraphViewNode node) {
        if (this.nodes.remove(node)) {
            this.nodes.add(node);
        }
    }

    private void selectNode(GraphViewNode node) {
        if (node == null || node == this.selectedNode) {
            return;
        }
        if (this.selectedNode != null) {
            this.normalizeNodeValues(this.selectedNode);
            this.clearInlineWidgets();
            this.selectedNode.expanded = false;
            this.selectedNode.updateHeight();
        }
        this.selectedNode = node;
        this.bringToFront(node);
        node.expanded = this.zoom >= INLINE_EDIT_MIN_ZOOM;
        this.expandedTradeOffers.clear();
        if (node.kind == GraphNodeKind.TRADE && !node.data.offers.isEmpty()) {
            this.expandedTradeOffers.add(0);
        }
        this.rebuildInlineWidgets();
    }

    private void deselectNode() {
        if (this.selectedNode == null) {
            return;
        }
        this.normalizeNodeValues(this.selectedNode);
        this.clearInlineWidgets();
        this.selectedNode.expanded = false;
        this.selectedNode.updateHeight();
        this.selectedNode = null;
        this.expandedTradeOffers.clear();
    }

    private void updateSelectedNodeExpansion() {
        GraphViewNode node = this.selectedNode;
        if (node == null) {
            return;
        }
        boolean expanded = this.zoom >= INLINE_EDIT_MIN_ZOOM;
        if (node.expanded != expanded) {
            node.expanded = expanded;
            node.updateHeight();
            if (!expanded && this.inlineFocused != null) {
                this.setFocused(null);
                this.inlineFocused = null;
            }
        }
    }

    private void clearInlineWidgets() {
        if (this.inlineFocused != null) {
            this.setFocused(null);
            this.inlineFocused = null;
        }
        this.inlinePointerCapture = null;
        this.inlineWidgets.clear();
        this.inlineLabels.clear();
    }

    private void rebuildInlineWidgets() {
        this.clearInlineWidgets();
        GraphViewNode node = this.selectedNode;
        if (node == null) {
            return;
        }
        node.width = GraphViewNode.EXPANDED_WIDTH;
        this.inlineCursor = NODE_PADDING;
        GraphNode data = node.data;
        switch (node.kind) {
            case START -> this.addInlineInfo(Component.translatable("envoys.gui.graph.node_dialog.start_hint"));
            case SAY -> {
                this.addInlineField(Component.translatable("envoys.setting.chat.message_label"),
                        this.textField(data.param("text", ""), text -> data.params.put("text", text), 256));
                this.addInlineCheckbox(Component.translatable("envoys.setting.chat.global"),
                        data.boolParam("global", false),
                        value -> data.params.put("global", Boolean.toString(value)));
            }
            case WAIT -> this.addInlineField(Component.translatable("envoys.setting.delay.duration"),
                    this.intField(data.param("ticks", "20"), text -> data.params.put("ticks", text)));
            case MOVE -> {
                this.addInlineField(Component.translatable("envoys.setting.move.target_x"),
                        this.floatField(data.param("x", "0.0"), text -> data.params.put("x", text)));
                this.addInlineField(Component.translatable("envoys.setting.move.target_y"),
                        this.floatField(data.param("y", "0.0"), text -> data.params.put("y", text)));
                this.addInlineField(Component.translatable("envoys.setting.move.target_z"),
                        this.floatField(data.param("z", "0.0"), text -> data.params.put("z", text)));
            }
            case LOOK_AT -> {
                this.addLookAtModeButton(data);
                if ("coords".equals(data.param("mode", "player"))) {
                    this.addInlineField(Component.literal("X:"),
                            this.floatField(data.param("x", "0.0"), text -> data.params.put("x", text)));
                    this.addInlineField(Component.literal("Y:"),
                            this.floatField(data.param("y", "0.0"), text -> data.params.put("y", text)));
                    this.addInlineField(Component.literal("Z:"),
                            this.floatField(data.param("z", "0.0"), text -> data.params.put("z", text)));
                }
            }
            case COMMAND -> this.buildCommandFields(data);
            case TRADE -> this.buildTradeFields(data);
            case DIALOGUE -> {
                this.addInlineField(Component.translatable("envoys.setting.dialog.phrase_label"),
                        this.textField(data.param("text", ""), text -> data.params.put("text", text), 256));
                this.buildOptionFields(data, true);
            }
            case RANDOM -> this.buildOptionFields(data, false);
            case QUEST_CHECK -> {
                this.addInlineField(Component.translatable("envoys.setting.quest_give.quest_target"),
                        this.textField(data.param("quest", ""), text -> data.params.put("quest", text), 128));
                this.addInlineInfo(Component.translatable("envoys.setting.branch.completed")
                        .append(" ").append(Component.literal("completed")));
                this.addInlineInfo(Component.translatable("envoys.setting.branch.not_completed")
                        .append(" ").append(Component.literal("not_completed")));
            }
            case QUEST_START, QUEST_COMPLETE ->
                    this.addInlineField(Component.translatable("envoys.setting.quest_give.quest_target"),
                            this.textField(data.param("quest", ""), text -> data.params.put("quest", text), 128));
            case QUEST_ADVANCE -> {
                this.addInlineField(Component.translatable("envoys.setting.quest_give.quest_target"),
                        this.textField(data.param("quest", ""), text -> data.params.put("quest", text), 128));
                this.addInlineField(Component.translatable("envoys.gui.graph.node_dialog.amount"),
                        this.intField(data.param("amount", "1"), text -> data.params.put("amount", text)));
            }
            case SAVE_POINT -> {
                this.addInlineField(Component.translatable("envoys.setting.save_point.name"),
                        this.nameField(data.param("name", "checkpoint")));
                this.addInlineCheckbox(Component.translatable("envoys.gui.graph.node_dialog.exit"),
                        data.boolParam("exit", false),
                        value -> data.params.put("exit", Boolean.toString(value)));
                EditBox cpBox = this.textField(data.param("cp", ""), text -> data.params.put("cp", text), 64);
                cpBox.setEditable(false);
                this.addInlineField(Component.translatable("envoys.setting.save_point.uuid"), cpBox);
            }
            case LOAD_POINT -> this.addInlineField(Component.translatable("envoys.setting.load_point.name"),
                    this.textField(data.param("target", ""), text -> data.params.put("target", text), 64));
        }
        this.inlineContentHeight = NODE_HEADER_HEIGHT + this.inlineCursor + NODE_PADDING;
        node.expandedContentHeight = this.inlineContentHeight;
        node.updateHeight();
    }

    private int nextInlineRowTop() {
        int y = NODE_HEADER_HEIGHT + this.inlineCursor;
        this.inlineCursor += NODE_ROW_HEIGHT;
        return y;
    }

    private void addInlineLabel(Component text, int x, int y, int color) {
        this.inlineLabels.add(new InlineLabel(text, x, y, color));
    }

    private void addInlineWidget(GuiEventListener widget) {
        this.inlineWidgets.add(widget);
    }

    private int inlineWidgetX() {
        return 84;
    }

    private int inlineWidgetWidth(boolean trailing) {
        GraphViewNode node = this.selectedNode;
        if (node == null) {
            return NODE_FIELD_WIDTH;
        }
        int width = node.width - NODE_PADDING - this.inlineWidgetX();
        if (trailing) {
            width -= NODE_CONTROL_SIZE + 4;
        }
        return Math.max(40, width);
    }

    private void addInlineRowWidgets(Component label, EditBox box, Button trailing) {
        int y = this.nextInlineRowTop();
        GraphViewNode node = this.selectedNode;
        if (node == null) {
            return;
        }
        if (label != null) {
            this.addInlineLabel(label, NODE_PADDING, y + 6, 0xC0C0C0);
        }
        int right = node.width - NODE_PADDING;
        int trailingWidth = trailing == null ? 0 : NODE_CONTROL_SIZE;
        box.setX(this.inlineWidgetX());
        box.setY(y);
        box.setHeight(18);
        box.setWidth(this.inlineWidgetWidth(trailing != null));
        this.addInlineWidget(box);
        if (trailing != null) {
            trailing.setX(right - trailingWidth);
            trailing.setY(y);
            trailing.setWidth(trailingWidth);
            trailing.setHeight(18);
            this.addInlineWidget(trailing);
        }
    }

    private void addInlineField(Component label, EditBox box) {
        this.addInlineRowWidgets(label, box, null);
    }

    private void addInlineCheckbox(Component label, boolean selected, Consumer<Boolean> responder) {
        GraphViewNode node = this.selectedNode;
        if (node == null) {
            return;
        }
        int y = this.nextInlineRowTop();
        Checkbox checkbox = Checkbox.builder(label, this.font)
                .pos(this.inlineWidgetX(), y)
                .maxWidth(this.inlineWidgetWidth(false))
                .selected(selected)
                .onValueChange((widget, value) -> responder.accept(value))
                .build();
        this.addInlineWidget(checkbox);
    }

    private void addInlineInfo(Component text) {
        int y = this.nextInlineRowTop();
        this.addInlineLabel(text, NODE_PADDING, y + 6, 0xE0E0E0);
    }

    private void addInlineFullWidthButton(Button button) {
        GraphViewNode node = this.selectedNode;
        if (node == null) {
            return;
        }
        int y = this.nextInlineRowTop();
        button.setX(NODE_PADDING);
        button.setY(y);
        button.setHeight(18);
        button.setWidth(node.width - 2 * NODE_PADDING);
        this.addInlineWidget(button);
    }

    private EditBox textField(String value, Consumer<String> responder, int maxLength) {
        EditBox box = new EditBox(this.font, 0, 0, this.inlineWidgetWidth(false), 18, Component.empty());
        box.setMaxLength(maxLength);
        box.setValue(value == null ? "" : value);
        box.setResponder(responder);
        return box;
    }

    private EditBox intField(String value, Consumer<String> responder) {
        EditBox box = this.textField(value, responder, 12);
        box.setFilter(text -> text.chars().allMatch(c -> c == '-' || Character.isDigit(c)));
        return box;
    }

    private EditBox floatField(String value, Consumer<String> responder) {
        EditBox box = this.textField(value, responder, 16);
        box.setFilter(text -> text.chars().allMatch(c -> c == '-' || c == '.' || Character.isDigit(c)));
        return box;
    }

    private void addLookAtModeButton(GraphNode data) {
        GraphViewNode node = this.selectedNode;
        if (node == null) {
            return;
        }
        int y = this.nextInlineRowTop();
        Component label = Component.translatable("envoys.setting.lookat.mode",
                Component.translatable("coords".equals(data.param("mode", "player"))
                        ? "envoys.setting.lookat.mode_coords" : "envoys.setting.lookat.mode_player"));
        Button modeButton = Button.builder(label, button -> {
            boolean coords = "coords".equals(data.param("mode", "player"));
            data.params.put("mode", coords ? "player" : "coords");
            this.rebuildInlineWidgets();
        }).bounds(this.inlineWidgetX(), y, this.inlineWidgetWidth(false), 18).build();
        this.addInlineWidget(modeButton);
    }

    private EditBox nameField(String value) {
        EditBox box = this.textField(value, text -> {
            if (this.selectedNode != null) {
                this.selectedNode.data.params.put("name", text);
            }
        }, 64);
        box.setFilter(text -> text.chars().allMatch(c -> c == '_' || Character.isLetterOrDigit(c)));
        return box;
    }

    private void buildCommandFields(GraphNode data) {
        List<String> commands = splitCommands(data.param("commands", ""));
        if (commands.isEmpty()) {
            commands.add("");
        }
        for (int i = 0; i < commands.size(); i++) {
            final int index = i;
            EditBox box = this.textField(commands.get(i), text -> {
                List<String> current = splitCommands(data.param("commands", ""));
                while (current.size() <= index) {
                    current.add("");
                }
                current.set(index, text);
                data.params.put("commands", String.join("\n", current));
            }, 256);
            Button remove = Button.builder(Component.literal("×"), button -> this.removeCommand(index))
                    .bounds(0, 0, NODE_CONTROL_SIZE, 18).build();
            this.addInlineRowWidgets(null, box, remove);
        }
        Button add = Button.builder(Component.translatable("envoys.setting.command.add_command"),
                button -> this.addCommand()).bounds(0, 0, this.inlineWidgetWidth(false), 18).build();
        this.addInlineFullWidthButton(add);
    }

    private void addCommand() {
        GraphViewNode node = this.selectedNode;
        if (node == null) {
            return;
        }
        List<String> commands = splitCommands(node.data.param("commands", ""));
        commands.add("");
        node.data.params.put("commands", String.join("\n", commands));
        this.rebuildInlineWidgets();
    }

    private void removeCommand(int index) {
        GraphViewNode node = this.selectedNode;
        if (node == null) {
            return;
        }
        List<String> commands = splitCommands(node.data.param("commands", ""));
        if (index < 0 || index >= commands.size()) {
            return;
        }
        commands.remove(index);
        node.data.params.put("commands", String.join("\n", commands));
        this.rebuildInlineWidgets();
    }

    private void buildOptionFields(GraphNode data, boolean dialogue) {
        int max = dialogue ? 4 : 10;
        for (int i = 0; i < data.options.size(); i++) {
            final int index = i;
            GraphNode.BranchOption option = data.options.get(i);
            EditBox box = this.textField(option.label, text -> {
                if (index < data.options.size()) {
                    data.options.get(index).label = text;
                }
            }, 64);
            Button remove = Button.builder(Component.literal("×"), button -> this.removeOption(index))
                    .bounds(0, 0, NODE_CONTROL_SIZE, 18).build();
            this.addInlineRowWidgets(Component.translatable("envoys.setting.branch.option_n", index + 1),
                    box, remove);
        }
        Button add = Button.builder(Component.translatable("envoys.setting.dialog.add_option"),
                button -> this.addOption(dialogue)).bounds(0, 0, this.inlineWidgetWidth(false), 18).build();
        add.active = data.options.size() < max;
        this.addInlineFullWidthButton(add);
    }

    private void addOption(boolean dialogue) {
        GraphViewNode node = this.selectedNode;
        if (node == null) {
            return;
        }
        int max = dialogue ? 4 : 10;
        GraphNode data = node.data;
        if (data.options.size() >= max) {
            return;
        }
        int number = data.options.size() + 1;
        data.options.add(new GraphNode.BranchOption(String.valueOf(number), "Option " + number, null));
        this.rebuildInlineWidgets();
    }

    private void removeOption(int index) {
        GraphViewNode node = this.selectedNode;
        if (node == null) {
            return;
        }
        GraphNode data = node.data;
        if (index < 0 || index >= data.options.size() || data.options.size() <= 1) {
            return;
        }
        data.options.remove(index);
        final String nodeId = node.id;
        this.connections.removeIf(connection ->
                connection.fromId.equals(nodeId) && connection.fromPin == index);
        for (GraphConnection connection : this.connections) {
            if (connection.fromId.equals(nodeId) && connection.fromPin > index) {
                connection.fromPin--;
            }
        }
        for (int i = 0; i < data.options.size(); i++) {
            data.options.get(i).key = String.valueOf(i + 1);
        }
        this.rebuildInlineWidgets();
    }

    private void buildTradeFields(GraphNode data) {
        GraphViewNode node = this.selectedNode;
        if (node == null) {
            return;
        }
        for (int i = 0; i < data.offers.size(); i++) {
            final int index = i;
            final GraphNode.TradeOffer offer = data.offers.get(i);
            boolean expanded = this.expandedTradeOffers.contains(index);

            int headerY = this.nextInlineRowTop();
            Component header = Component.translatable("envoys.gui.graph.node_dialog.trade_n", index + 1)
                    .copy().append(Component.literal(expanded ? " ▾" : " ▸"));
            int headerWidth = node.width - this.inlineWidgetX() - NODE_PADDING - NODE_CONTROL_SIZE - 4;
            Button toggle = Button.builder(header, button -> {
                if (!this.expandedTradeOffers.remove(index)) {
                    this.expandedTradeOffers.add(index);
                }
                this.rebuildInlineWidgets();
            }).bounds(this.inlineWidgetX(), headerY, Math.max(40, headerWidth), 18).build();
            this.addInlineWidget(toggle);

            Button remove = Button.builder(Component.literal("×"), button -> this.removeOffer(index))
                    .bounds(node.width - NODE_PADDING - NODE_CONTROL_SIZE, headerY, NODE_CONTROL_SIZE, 18).build();
            this.addInlineWidget(remove);

            if (!expanded) {
                continue;
            }

            this.addInlineField(Component.translatable("envoys.gui.graph.node_dialog.trade_in1"),
                    this.textField(offer.in1, text -> offer.in1 = text, 128));
            this.addInlineField(Component.translatable("envoys.gui.graph.node_dialog.trade_in1count"),
                    this.intField(Integer.toString(offer.in1count),
                            text -> offer.in1count = parseInt(text, offer.in1count)));
            this.addInlineField(Component.translatable("envoys.gui.graph.node_dialog.trade_in2"),
                    this.textField(offer.in2, text -> offer.in2 = text, 128));
            this.addInlineField(Component.translatable("envoys.gui.graph.node_dialog.trade_in2count"),
                    this.intField(Integer.toString(offer.in2count),
                            text -> offer.in2count = parseInt(text, offer.in2count)));
            this.addInlineField(Component.translatable("envoys.gui.graph.node_dialog.trade_out"),
                    this.textField(offer.out, text -> offer.out = text, 128));
            this.addInlineField(Component.translatable("envoys.gui.graph.node_dialog.trade_outcount"),
                    this.intField(Integer.toString(offer.outcount),
                            text -> offer.outcount = parseInt(text, offer.outcount)));
            this.addInlineField(Component.translatable("envoys.gui.graph.node_dialog.trade_price"),
                    this.floatField(Float.toString(offer.priceMultiplier),
                            text -> offer.priceMultiplier = parseFloat(text, offer.priceMultiplier)));
            this.addInlineField(Component.translatable("envoys.gui.graph.node_dialog.trade_demand"),
                    this.intField(Integer.toString(offer.demand),
                            text -> offer.demand = parseInt(text, offer.demand)));
            this.addInlineField(Component.translatable("envoys.gui.graph.node_dialog.trade_max"),
                    this.intField(Integer.toString(offer.maxTrades),
                            text -> offer.maxTrades = parseInt(text, offer.maxTrades)));
            this.addInlineField(Component.translatable("envoys.gui.graph.node_dialog.trade_reset"),
                    this.intField(Integer.toString(offer.resetTime),
                            text -> offer.resetTime = parseInt(text, offer.resetTime)));
            this.addInlineField(Component.translatable("envoys.gui.graph.node_dialog.trade_level"),
                    this.intField(Integer.toString(offer.requiredLevel),
                            text -> offer.requiredLevel = parseInt(text, offer.requiredLevel)));
        }
        Button add = Button.builder(Component.translatable("envoys.gui.common.add"), button -> this.addOffer())
                .bounds(0, 0, this.inlineWidgetWidth(false), 18).build();
        this.addInlineFullWidthButton(add);
    }

    private void addOffer() {
        GraphViewNode node = this.selectedNode;
        if (node == null) {
            return;
        }
        node.data.offers.add(new GraphNode.TradeOffer());
        this.expandedTradeOffers.add(node.data.offers.size() - 1);
        this.rebuildInlineWidgets();
    }

    private void removeOffer(int index) {
        GraphViewNode node = this.selectedNode;
        if (node == null) {
            return;
        }
        if (index < 0 || index >= node.data.offers.size()) {
            return;
        }
        node.data.offers.remove(index);
        Set<Integer> shifted = new HashSet<>();
        for (int old : this.expandedTradeOffers) {
            if (old < index) {
                shifted.add(old);
            } else if (old > index) {
                shifted.add(old - 1);
            }
        }
        this.expandedTradeOffers.clear();
        this.expandedTradeOffers.addAll(shifted);
        this.rebuildInlineWidgets();
    }

    private boolean dispatchInlineClick(double mouseX, double mouseY, int button) {
        GraphViewNode node = this.selectedNode;
        if (node == null || !node.expanded) {
            return false;
        }
        double localX = this.screenToWorldX(mouseX) - node.x;
        double localY = this.screenToWorldY(mouseY) - node.y;
        for (int i = this.inlineWidgets.size() - 1; i >= 0; i--) {
            GuiEventListener widget = this.inlineWidgets.get(i);
            if (widget instanceof AbstractWidget abstractWidget && abstractWidget.isMouseOver(localX, localY)) {
                if (widget.mouseClicked(localX, localY, button)) {
                    if (this.inlineWidgets.contains(widget)) {
                        this.inlinePointerCapture = widget;
                    }
                    if (widget instanceof EditBox) {
                        this.inlineFocused = widget;
                        this.setFocused(widget);
                    }
                    return true;
                }
            }
        }
        return false;
    }

    private void openContextMenu(GraphViewNode node, double mouseX, double mouseY) {
        this.contextMenuNode = node;
        int height = 2 * CONTEXT_ITEM_HEIGHT + 2 * CONTEXT_PADDING;
        int x = (int) Math.round(mouseX) + 2;
        int y = (int) Math.round(mouseY) + 2;
        x = (int) clamp(x, 4, Math.max(4, this.width - CONTEXT_WIDTH - 4));
        y = (int) clamp(y, 4, Math.max(4, this.height - height - 4));
        this.contextMenuX = x;
        this.contextMenuY = y;
    }

    private boolean handleContextMenuClick(double mouseX, double mouseY, int button) {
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
                    this.activateContextItem(item);
                }
            }
            return true;
        }
        this.contextMenuNode = null;
        return true;
    }

    private void activateContextItem(int item) {
        GraphViewNode node = this.contextMenuNode;
        if (node == null || node.isStart()) {
            return;
        }
        if (item == 0) {
            if (node == this.selectedNode) {
                this.deselectNode();
            }
            this.deleteNode(node);
            this.contextMenuNode = null;
        } else if (item == 1) {
            this.normalizeNodeValues(node);
            GraphViewNode copy = this.duplicateNode(node);
            if (copy != null) {
                this.selectNode(copy);
            }
            this.contextMenuNode = null;
        }
    }

    private void renderContextMenu(GuiGraphics guiGraphics, int mouseX, int mouseY) {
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
            guiGraphics.drawString(this.font, label, x + CONTEXT_PADDING + 4, itemY + 6, color, false);
        }
    }

    private void normalizeNodeValues(GraphViewNode node) {
        GraphNode data = node.data;
        switch (node.kind) {
            case SAY -> data.params.put("text", data.param("text", "").trim());
            case WAIT -> data.params.put("ticks", Integer.toString(Math.max(0, data.intParam("ticks", 20))));
            case MOVE -> {
                normalizeFloat(data, "x");
                normalizeFloat(data, "y");
                normalizeFloat(data, "z");
            }
            case LOOK_AT -> {
                data.params.put("mode", "coords".equals(data.param("mode", "player")) ? "coords" : "player");
                normalizeFloat(data, "x");
                normalizeFloat(data, "y");
                normalizeFloat(data, "z");
            }
            case COMMAND -> {
                List<String> commands = splitCommands(data.param("commands", ""));
                commands.replaceAll(String::trim);
                commands.removeIf(String::isEmpty);
                data.params.put("commands", String.join("\n", commands));
            }
            case DIALOGUE -> {
                data.params.put("text", data.param("text", "").trim());
                normalizeOptions(data, 1, 4);
            }
            case RANDOM -> normalizeOptions(data, 1, 10);
            case QUEST_CHECK, QUEST_START, QUEST_COMPLETE ->
                    data.params.put("quest", data.param("quest", "").trim());
            case QUEST_ADVANCE -> {
                data.params.put("quest", data.param("quest", "").trim());
                data.params.put("amount", Integer.toString(Math.max(1, data.intParam("amount", 1))));
            }
            case SAVE_POINT -> {
                String name = data.param("name", "checkpoint").trim();
                if (!name.matches("[A-Za-z0-9_]{1,64}")) {
                    name = "checkpoint";
                }
                data.params.put("name", name);
                data.params.put("exit", Boolean.toString(data.boolParam("exit", false)));
            }
            case LOAD_POINT -> data.params.put("target", data.param("target", "").trim());
            case TRADE -> normalizeTrade(data);
            case START -> {
            }
        }
    }

    private void normalizeFloat(GraphNode data, String key) {
        float value = data.floatParam(key, 0.0f);
        if (!Float.isFinite(value)) {
            value = 0.0f;
        }
        data.params.put(key, Float.toString(value));
    }

    private void normalizeOptions(GraphNode data, int min, int max) {
        while (data.options.size() < min) {
            int number = data.options.size() + 1;
            data.options.add(new GraphNode.BranchOption(String.valueOf(number), "Option " + number, null));
        }
        while (data.options.size() > max) {
            data.options.remove(data.options.size() - 1);
        }
        for (int i = 0; i < data.options.size(); i++) {
            GraphNode.BranchOption option = data.options.get(i);
            option.label = option.label == null ? "" : option.label.trim();
            option.key = String.valueOf(i + 1);
        }
    }

    private void normalizeTrade(GraphNode data) {
        for (GraphNode.TradeOffer offer : data.offers) {
            offer.in1 = offer.in1 == null ? "" : offer.in1.trim();
            offer.in2 = offer.in2 == null ? "" : offer.in2.trim();
            offer.out = offer.out == null ? "" : offer.out.trim();
            offer.in1count = Math.max(1, offer.in1count);
            offer.in2count = Math.max(1, offer.in2count);
            offer.outcount = Math.max(1, offer.outcount);
            if (!Float.isFinite(offer.priceMultiplier) || offer.priceMultiplier <= 0.0f) {
                offer.priceMultiplier = 1.0f;
            }
            offer.demand = Math.max(0, offer.demand);
            offer.requiredLevel = Math.max(0, offer.requiredLevel);
        }
    }

    private static List<String> splitCommands(String raw) {
        List<String> commands = new ArrayList<>();
        if (raw == null || raw.isEmpty()) {
            return commands;
        }
        for (String line : raw.split("\n", -1)) {
            commands.add(line);
        }
        return commands;
    }

    private static int parseInt(String text, int fallback) {
        try {
            return Integer.parseInt(text.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static float parseFloat(String text, float fallback) {
        try {
            return Float.parseFloat(text.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static double distanceSq(double x1, double y1, double x2, double y2) {
        double dx = x1 - x2;
        double dy = y1 - y2;
        return dx * dx + dy * dy;
    }

    private static double distanceToSegmentSq(double px, double py, double ax, double ay,
                                              double bx, double by) {
        double abx = bx - ax;
        double aby = by - ay;
        double lengthSq = abx * abx + aby * aby;
        double t = lengthSq <= 1.0E-9 ? 0.0 : clamp(
                ((px - ax) * abx + (py - ay) * aby) / lengthSq, 0.0, 1.0);
        double dx = px - (ax + abx * t);
        double dy = py - (ay + aby * t);
        return dx * dx + dy * dy;
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    private record PinRef(GraphViewNode node, int pin) {
    }

    private record InlineLabel(Component text, int x, int y, int color) {
    }

    private record Curve(double x1, double y1, double c1x, double c1y, double c2x, double c2y,
                         double x2, double y2) {

        static Curve between(double x1, double y1, double x2, double y2) {
            double dx = Math.max(36.0, Math.abs(x2 - x1) * 0.5);
            return new Curve(x1, y1, x1 + dx, y1, x2 - dx, y2, x2, y2);
        }

        double x(double t) {
            double mt = 1.0 - t;
            return mt * mt * mt * this.x1
                    + 3.0 * mt * mt * t * this.c1x
                    + 3.0 * mt * t * t * this.c2x
                    + t * t * t * this.x2;
        }

        double y(double t) {
            double mt = 1.0 - t;
            return mt * mt * mt * this.y1
                    + 3.0 * mt * mt * t * this.c1y
                    + 3.0 * mt * t * t * this.c2y
                    + t * t * t * this.y2;
        }

        double dx(double t) {
            double mt = 1.0 - t;
            return 3.0 * mt * mt * (this.c1x - this.x1)
                    + 6.0 * mt * t * (this.c2x - this.c1x)
                    + 3.0 * t * t * (this.x2 - this.c2x);
        }

        double dy(double t) {
            double mt = 1.0 - t;
            return 3.0 * mt * mt * (this.c1y - this.y1)
                    + 6.0 * mt * t * (this.c2y - this.c1y)
                    + 3.0 * t * t * (this.y2 - this.c2y);
        }
    }
}
