package com.frost.envoys.gui.graph;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

class GraphPalettePanel {

    private static final int DEFAULT_PANEL_WIDTH = 200;
    private static final int MIN_PANEL_WIDTH = 160;
    private static final int MAX_PANEL_WIDTH = 360;
    private static final int PANEL_RESIZE_GRAB = 3;
    private static final int MIN_CANVAS_WIDTH = 160;

    private static final int PALETTE_CARD_HEIGHT = 38;
    private static final int PALETTE_CARD_GAP = 6;
    private static final int GROUP_HEADER_HEIGHT = 18;
    private static final int GROUP_HEADER_GAP = 4;
    private static final int PANEL_PADDING = 12;
    private static final int TITLE_Y = 11;
    private static final int HEADER_DIVIDER_Y = 23;
    private static final int SEARCH_Y = 28;
    private static final int SEARCH_HEIGHT = 16;
    private static final int PALETTE_VIEW_TOP = 52;
    private static final int PALETTE_STRIPE_WIDTH = 3;
    private static final int PALETTE_BOTTOM_MARGIN = 52;
    private static final int SCROLLBAR_WIDTH = 4;
    private static final int SCROLLBAR_MARGIN = 6;
    private static final int SCROLLBAR_THUMB_MIN = 20;
    private static final int SCROLLBAR_RADIUS = 2;
    private static final int SCROLLBAR_HIT_PADDING = 5;

    private static final List<PaletteGroup> PALETTE_GROUPS = List.of(
            new PaletteGroup("envoys.gui.graph.group.dialogue",
                    GraphNodeKind.SAY, GraphNodeKind.DIALOGUE, GraphNodeKind.TRADE),
            new PaletteGroup("envoys.gui.graph.group.actions",
                    GraphNodeKind.WAIT, GraphNodeKind.MOVE, GraphNodeKind.LOOK_AT, GraphNodeKind.COMMAND),
            new PaletteGroup("envoys.gui.graph.group.logic",
                    GraphNodeKind.RANDOM, GraphNodeKind.QUEST_START, GraphNodeKind.QUEST_CHECK,
                    GraphNodeKind.QUEST_ADVANCE, GraphNodeKind.QUEST_COMPLETE,
                    GraphNodeKind.SAVE_POINT, GraphNodeKind.LOAD_POINT));

    private record PaletteGroup(String labelKey, GraphNodeKind... kinds) {
    }

    private record PaletteRow(GraphNodeKind kind, Component header) {
        boolean isHeader() {
            return this.kind == null;
        }

        int height() {
            return isHeader() ? GROUP_HEADER_HEIGHT : PALETTE_CARD_HEIGHT;
        }
    }

    private final GraphEditorScreen host;
    private final Map<GraphNodeKind, ItemStack> paletteIcons = new EnumMap<>(GraphNodeKind.class);

    private int panelWidth = DEFAULT_PANEL_WIDTH;
    private boolean resizingPanel;

    private double paletteScroll;
    private boolean scrollbarDragging;
    private double scrollbarGrabOffset;
    private int scrollbarThumbY;
    private int scrollbarThumbHeight;

    private GraphNodeKind paletteDragKind;
    private boolean paletteDragMoved;
    private double palettePressX;
    private double palettePressY;

    GraphPalettePanel(GraphEditorScreen host) {
        this.host = host;
    }

    int panelLeft() {
        return this.host.width - this.panelWidth;
    }

    void clampPanelWidth() {
        int max = Math.max(MIN_PANEL_WIDTH, Math.min(MAX_PANEL_WIDTH, this.host.width - MIN_CANVAS_WIDTH));
        this.panelWidth = (int) GraphGeometry.clamp(this.panelWidth, MIN_PANEL_WIDTH, max);
    }

    void updateWidgetBounds() {
        if (this.host.exitButton != null) {
            this.host.exitButton.setX(this.host.width - this.panelWidth + 15);
            this.host.exitButton.setY(this.host.height - 32);
            this.host.exitButton.setWidth(this.panelWidth - 30);
            this.host.exitButton.setHeight(20);
        }
        if (this.host.searchBox != null) {
            this.host.searchBox.setX(this.panelLeft() + PANEL_PADDING + 5);
            this.host.searchBox.setY(SEARCH_Y + (SEARCH_HEIGHT - 8) / 2);
            this.host.searchBox.setWidth(Math.max(20, this.panelWidth - 2 * PANEL_PADDING - 10));
            this.host.searchBox.setHeight(8);
            this.host.searchBox.setHitPadding(5, (SEARCH_HEIGHT - 8) / 2);
        }
    }

    boolean isOverPanel(double mouseX, double mouseY) {
        return mouseX >= this.panelLeft() && mouseX <= this.host.width && mouseY >= 0 && mouseY <= this.host.height;
    }

    boolean isOverResizeHandle(double mouseX, double mouseY) {
        int left = this.panelLeft();
        return mouseY >= 0 && mouseY <= this.host.height
                && mouseX >= left - PANEL_RESIZE_GRAB && mouseX <= left + PANEL_RESIZE_GRAB;
    }

    void beginResize() {
        this.resizingPanel = true;
    }

    boolean isResizing() {
        return this.resizingPanel;
    }

    void dragResize(double mouseX) {
        int maxWidth = Math.max(MIN_PANEL_WIDTH,
                Math.min(MAX_PANEL_WIDTH, this.host.width - MIN_CANVAS_WIDTH));
        this.panelWidth = (int) GraphGeometry.clamp(this.host.width - mouseX, MIN_PANEL_WIDTH, maxWidth);
        this.updateWidgetBounds();
        this.clampPaletteScroll();
    }

    void endResize() {
        this.resizingPanel = false;
    }

    boolean scroll(double scrollY) {
        double maxScroll = this.paletteMaxScroll();
        if (scrollY != 0 && maxScroll > 0) {
            this.paletteScroll = GraphGeometry.clamp(
                    this.paletteScroll - scrollY * (PALETTE_CARD_HEIGHT + PALETTE_CARD_GAP), 0.0, maxScroll);
        }
        return true;
    }

    void beginScrollbarDrag(double mouseY) {
        this.scrollbarDragging = true;
        this.scrollbarGrabOffset = mouseY - this.scrollbarThumbY;
    }

    boolean isScrollbarDragging() {
        return this.scrollbarDragging;
    }

    void dragScrollbar(double mouseY) {
        double maxScroll = this.paletteMaxScroll();
        int viewTop = this.paletteViewTop();
        int viewBottom = this.paletteViewBottom();
        int trackHeight = viewBottom - viewTop;
        int contentHeight = Math.max(1, this.paletteContentHeight());
        int thumbHeight = Math.min(trackHeight,
                Math.max(SCROLLBAR_THUMB_MIN, trackHeight * trackHeight / contentHeight));
        if (maxScroll > 0 && trackHeight > thumbHeight) {
            double ratio = (mouseY - viewTop - this.scrollbarGrabOffset) / (double) (trackHeight - thumbHeight);
            this.paletteScroll = GraphGeometry.clamp(maxScroll * ratio, 0.0, maxScroll);
        }
    }

    void endScrollbarDrag() {
        this.scrollbarDragging = false;
    }

    void beginPaletteDrag(GraphNodeKind kind, double mouseX, double mouseY) {
        this.paletteDragKind = kind;
        this.paletteDragMoved = false;
        this.palettePressX = mouseX;
        this.palettePressY = mouseY;
    }

    void updatePaletteDrag(double mouseX, double mouseY) {
        if (Math.hypot(mouseX - this.palettePressX, mouseY - this.palettePressY) > 4) {
            this.paletteDragMoved = true;
        }
    }

    GraphNodeKind dragKind() {
        return this.paletteDragKind;
    }

    boolean dragMoved() {
        return this.paletteDragMoved;
    }

    void endPaletteDrag() {
        this.paletteDragKind = null;
        this.paletteDragMoved = false;
    }

    void onSearchChanged() {
        this.paletteScroll = 0;
        this.clampPaletteScroll();
    }

    void render(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        this.clampPaletteScroll();

        int panelX = this.panelLeft();
        for (int i = 1; i <= 6; i++) {
            int alpha = 0x2A * (7 - i) / 6;
            guiGraphics.fill(panelX - i, 0, panelX - i + 1, this.host.height, alpha << 24);
        }
        guiGraphics.fill(panelX, 0, this.host.width, this.host.height, GraphTheme.COLOR_PANEL_BG);
        guiGraphics.fill(panelX, 0, panelX + 1, this.host.height, GraphTheme.COLOR_PANEL_BORDER);

        guiGraphics.fill(panelX + PANEL_PADDING, TITLE_Y - 1, panelX + PANEL_PADDING + 3, TITLE_Y + 11,
                GraphTheme.COLOR_FOCUS);
        String title = GraphDraw.trimToWidth(this.host.font(),
                Component.translatable("envoys.gui.graph.palette").getString(),
                this.panelWidth - 2 * PANEL_PADDING - 8);
        guiGraphics.drawString(this.host.font(), title, panelX + PANEL_PADDING + 8, TITLE_Y, 0xFFFFFF, false);
        guiGraphics.fill(panelX + PANEL_PADDING, HEADER_DIVIDER_Y, this.host.width - PANEL_PADDING,
                HEADER_DIVIDER_Y + 1, GraphTheme.COLOR_CONTROL_BORDER);

        if (this.host.searchBox != null) {
            GraphDraw.fillPanelBox(guiGraphics, this.host.searchBox.getX() - 5,
                    this.host.searchBox.getY() - (SEARCH_HEIGHT - 8) / 2,
                    this.host.searchBox.getWidth() + 10, SEARCH_HEIGHT, 3, GraphTheme.COLOR_FIELD_BG,
                    this.host.searchBox.isFocused() ? GraphTheme.COLOR_FOCUS : GraphTheme.COLOR_CONTROL_BORDER);
        }

        int viewTop = this.paletteViewTop();
        int viewBottom = this.paletteViewBottom();
        if (viewBottom <= viewTop) {
            this.scrollbarThumbY = 0;
            this.scrollbarThumbHeight = 0;
            return;
        }

        List<PaletteRow> rows = this.paletteRows();
        GraphNodeKind hoveredKind = this.paletteKindAt(mouseX, mouseY, rows);
        int rowX = panelX + PANEL_PADDING;
        int rowRight = this.paletteRowRight();

        guiGraphics.enableScissor(panelX, viewTop, this.host.width, viewBottom);
        int rowY = viewTop - (int) Math.round(this.paletteScroll);
        for (int i = 0; i < rows.size(); i++) {
            PaletteRow row = rows.get(i);
            int rowHeight = row.height();
            if (row.isHeader()) {
                boolean hasRoomBelow = rowY + rowHeight + GROUP_HEADER_GAP + 12 <= viewBottom;
                if (hasRoomBelow) {
                    String header = GraphDraw.trimToWidth(this.host.font(), row.header().getString(),
                            rowRight - rowX - 4);
                    guiGraphics.drawString(this.host.font(), header, rowX + 2, rowY + (rowHeight - 8) / 2,
                            0xFF8A8A8A, false);
                }
            } else if (rowY + rowHeight >= viewTop && rowY <= viewBottom) {
                this.renderCard(guiGraphics, row.kind(), rowX, rowY, rowRight - rowX, rowHeight,
                        row.kind() == hoveredKind);
            }
            rowY += rowHeight;
            if (i < rows.size() - 1) {
                rowY += row.isHeader() ? GROUP_HEADER_GAP : PALETTE_CARD_GAP;
            }
        }
        if (rows.isEmpty()) {
            Component empty = Component.translatable("envoys.gui.graph.no_results");
            int emptyWidth = this.host.font().width(empty);
            guiGraphics.drawString(this.host.font(), empty, panelX + (this.panelWidth - emptyWidth) / 2,
                    viewTop + 16, 0xFF777777, false);
        }
        guiGraphics.disableScissor();

        if (this.host.exitButton != null) {
            guiGraphics.fill(panelX + PANEL_PADDING, this.host.exitButton.getY() - 9,
                    this.host.width - PANEL_PADDING, this.host.exitButton.getY() - 8,
                    GraphTheme.COLOR_CONTROL_BORDER);
        }

        this.renderScrollbar(guiGraphics, mouseX, mouseY, viewTop, viewBottom);
    }

    private void renderCard(GuiGraphics guiGraphics, GraphNodeKind kind, int x, int y, int width, int height,
                            boolean hover) {
        if (hover) {
            x += 2;
            width -= 2;
        }
        int background = hover ? GraphDraw.blend(GraphTheme.COLOR_CARD_BG, kind.color(), 0.18f)
                : GraphTheme.COLOR_CARD_BG;
        int border = hover ? kind.color() : GraphTheme.COLOR_CONTROL_BORDER;
        GraphDraw.fillPanelBox(guiGraphics, x, y, width, height, 4, background, border);
        guiGraphics.fill(x + 1, y + 1, x + 1 + PALETTE_STRIPE_WIDTH, y + height - 1, kind.color());
        GraphDraw.fillPanelBox(guiGraphics, x + 6, y + 10, 18, 18, 3, 0xFF1C1C1C, 0xFF333333);
        guiGraphics.renderFakeItem(this.paletteIcon(kind), x + 7, y + 11);

        int textX = x + 28;
        int textWidth = Math.max(10, x + width - textX - 14);
        String cardTitle = GraphDraw.trimToWidth(this.host.font(), kind.display().getString(), textWidth);
        guiGraphics.drawString(this.host.font(), cardTitle, textX, y + 7, 0xFFFFFFFF, false);

        String hint = GraphDraw.trimToWidth(this.host.font(), kind.hint().getString(), (int) (textWidth / 0.8f));
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(textX, y + 21, 0);
        guiGraphics.pose().scale(0.8f, 0.8f, 1.0f);
        guiGraphics.drawString(this.host.font(), hint, 0, 0, GraphTheme.COLOR_TEXT_DIM, false);
        guiGraphics.pose().popPose();

        if (hover) {
            guiGraphics.drawString(this.host.font(), "+", x + width - 11, y + (height - 8) / 2, 0xFFBFBFBF, false);
        }
    }

    private ItemStack paletteIcon(GraphNodeKind kind) {
        return this.paletteIcons.computeIfAbsent(kind, k -> new ItemStack(k.icon()));
    }

    private void renderScrollbar(GuiGraphics guiGraphics, int mouseX, int mouseY, int viewTop, int viewBottom) {
        double maxScroll = this.paletteMaxScroll();
        int viewportHeight = viewBottom - viewTop;
        if (maxScroll <= 0 || viewportHeight <= 0) {
            this.scrollbarThumbY = 0;
            this.scrollbarThumbHeight = 0;
            return;
        }

        int trackX = this.host.width - SCROLLBAR_MARGIN - SCROLLBAR_WIDTH;
        GraphDraw.fillRoundedRect(guiGraphics, trackX, viewTop, SCROLLBAR_WIDTH, viewportHeight,
                SCROLLBAR_RADIUS, 0xFF1B1B1B);

        int contentHeight = Math.max(1, this.paletteContentHeight());
        int thumbHeight = Math.max(SCROLLBAR_THUMB_MIN, viewportHeight * viewportHeight / contentHeight);
        thumbHeight = Math.min(thumbHeight, viewportHeight);
        int thumbY = viewTop + (int) ((viewportHeight - thumbHeight) * (this.paletteScroll / maxScroll));

        int thumbColor = this.scrollbarDragging ? 0xFFB0B0B0
                : (this.isOverScrollbarThumb(mouseX, mouseY) ? 0xFF8C8C8C : 0xFF555555);
        GraphDraw.fillRoundedRect(guiGraphics, trackX, thumbY, SCROLLBAR_WIDTH, thumbHeight,
                SCROLLBAR_RADIUS, thumbColor);

        this.scrollbarThumbY = thumbY;
        this.scrollbarThumbHeight = thumbHeight;
    }

    private int paletteViewTop() {
        return PALETTE_VIEW_TOP;
    }

    private int paletteViewBottom() {
        return this.host.height - PALETTE_BOTTOM_MARGIN;
    }

    private List<PaletteRow> paletteRows() {
        String query = this.host.searchBox == null ? "" : this.host.searchBox.getValue().trim().toLowerCase(Locale.ROOT);
        List<PaletteRow> rows = new ArrayList<>();
        for (PaletteGroup group : PALETTE_GROUPS) {
            List<GraphNodeKind> matches = new ArrayList<>();
            for (GraphNodeKind kind : group.kinds()) {
                if (query.isEmpty()
                        || kind.display().getString().toLowerCase(Locale.ROOT).contains(query)) {
                    matches.add(kind);
                }
            }
            if (matches.isEmpty()) {
                continue;
            }
            rows.add(new PaletteRow(null, Component.translatable(group.labelKey())));
            for (GraphNodeKind kind : matches) {
                rows.add(new PaletteRow(kind, null));
            }
        }
        return rows;
    }

    private int paletteContentHeight() {
        List<PaletteRow> rows = this.paletteRows();
        int total = 0;
        for (int i = 0; i < rows.size(); i++) {
            total += rows.get(i).height();
            if (i < rows.size() - 1) {
                total += rows.get(i).isHeader() ? GROUP_HEADER_GAP : PALETTE_CARD_GAP;
            }
        }
        return total;
    }

    private double paletteMaxScroll() {
        int viewportHeight = Math.max(0, this.paletteViewBottom() - this.paletteViewTop());
        return Math.max(0.0, this.paletteContentHeight() - viewportHeight);
    }

    private int paletteRowRight() {
        return this.host.width - PANEL_PADDING - (SCROLLBAR_WIDTH + SCROLLBAR_MARGIN + 4);
    }

    void clampPaletteScroll() {
        this.paletteScroll = GraphGeometry.clamp(this.paletteScroll, 0.0, this.paletteMaxScroll());
    }

    GraphNodeKind paletteKindAt(double mouseX, double mouseY) {
        return this.paletteKindAt(mouseX, mouseY, this.paletteRows());
    }

    private GraphNodeKind paletteKindAt(double mouseX, double mouseY, List<PaletteRow> rows) {
        if (!this.isOverPanel(mouseX, mouseY)) {
            return null;
        }
        int rowX = this.panelLeft() + PANEL_PADDING;
        int rowRight = this.paletteRowRight();
        if (mouseX < rowX || mouseX > rowRight) {
            return null;
        }
        int viewTop = this.paletteViewTop();
        int viewBottom = this.paletteViewBottom();
        if (mouseY < viewTop || mouseY >= viewBottom) {
            return null;
        }
        int rowY = viewTop - (int) Math.round(this.paletteScroll);
        for (int i = 0; i < rows.size(); i++) {
            PaletteRow row = rows.get(i);
            int rowHeight = row.height();
            if (mouseY >= rowY && mouseY < rowY + rowHeight) {
                return row.kind();
            }
            rowY += rowHeight;
            if (i < rows.size() - 1) {
                rowY += row.isHeader() ? GROUP_HEADER_GAP : PALETTE_CARD_GAP;
            }
        }
        return null;
    }

    boolean isOverScrollbarThumb(double mouseX, double mouseY) {
        if (this.scrollbarThumbHeight <= 0) {
            return false;
        }
        int trackX = this.host.width - SCROLLBAR_MARGIN - SCROLLBAR_WIDTH;
        return mouseX >= trackX - SCROLLBAR_HIT_PADDING && mouseX <= trackX + SCROLLBAR_WIDTH + SCROLLBAR_HIT_PADDING
                && mouseY >= this.scrollbarThumbY && mouseY <= this.scrollbarThumbY + this.scrollbarThumbHeight;
    }
}
