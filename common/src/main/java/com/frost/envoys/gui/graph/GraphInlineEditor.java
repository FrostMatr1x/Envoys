package com.frost.envoys.gui.graph;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

import com.frost.envoys.client.gui.script.GraphNode;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.network.chat.Component;

import org.lwjgl.glfw.GLFW;

class GraphInlineEditor {

    static final int NODE_PADDING = 8;
    private static final int NODE_ROW_HEIGHT = 22;
    private static final int NODE_FIELD_WIDTH = 168;
    static final int NODE_CONTROL_SIZE = 16;
    private static final int FIELD_FRAME_HEIGHT = 18;
    private static final int FIELD_INSET_X = 4;
    private static final int FIELD_INSET_Y = (FIELD_FRAME_HEIGHT - 8) / 2;
    private static final double INLINE_EDIT_MIN_ZOOM = 0.45;

    private final GraphEditorScreen host;
    private final GraphInlineBuilders builders;

    private final List<GuiEventListener> inlineWidgets = new ArrayList<>();
    private final List<InlineLabel> inlineLabels = new ArrayList<>();
    private int inlineCursor;
    private int inlineContentHeight;
    private GuiEventListener inlinePointerCapture;
    private GuiEventListener inlineFocused;
    private final Set<Integer> expandedTradeOffers = new HashSet<>();

    GraphInlineEditor(GraphEditorScreen host) {
        this.host = host;
        this.builders = new GraphInlineBuilders(this);
    }

    GraphViewNode selectedNode() {
        return this.host.selectedNode;
    }

    boolean isOfferExpanded(int index) {
        return this.expandedTradeOffers.contains(index);
    }

    void toggleOfferExpanded(int index) {
        if (!this.expandedTradeOffers.remove(index)) {
            this.expandedTradeOffers.add(index);
        }
        this.rebuild(this.host.selectedNode);
    }

    void onSelect(GraphViewNode node, double zoom) {
        node.expanded = zoom >= INLINE_EDIT_MIN_ZOOM;
        this.expandedTradeOffers.clear();
        if (node.kind == GraphNodeKind.TRADE && !node.data.offers.isEmpty()) {
            this.expandedTradeOffers.add(0);
        }
        this.rebuild(node);
    }

    void refresh(double zoom) {
        GraphViewNode node = this.host.selectedNode;
        if (node == null) {
            return;
        }
        node.expanded = zoom >= INLINE_EDIT_MIN_ZOOM;
        this.rebuild(node);
    }

    void onZoomChanged(double zoom) {
        GraphViewNode node = this.host.selectedNode;
        if (node == null) {
            return;
        }
        boolean expanded = zoom >= INLINE_EDIT_MIN_ZOOM;
        if (node.expanded != expanded) {
            node.expanded = expanded;
            node.updateHeight();
            if (!expanded && this.inlineFocused != null) {
                this.host.setFocused(null);
                this.inlineFocused = null;
            }
        }
    }

    void resetExpandedOffers() {
        this.expandedTradeOffers.clear();
    }

    void rebuild(GraphViewNode node) {
        this.clear();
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
                this.addInlineToggle(Component.translatable("envoys.setting.chat.global"),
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
                this.builders.buildLookAt(data);
                if ("coords".equals(data.param("mode", "player"))) {
                    this.addInlineField(Component.literal("X:"),
                            this.floatField(data.param("x", "0.0"), text -> data.params.put("x", text)));
                    this.addInlineField(Component.literal("Y:"),
                            this.floatField(data.param("y", "0.0"), text -> data.params.put("y", text)));
                    this.addInlineField(Component.literal("Z:"),
                            this.floatField(data.param("z", "0.0"), text -> data.params.put("z", text)));
                }
            }
            case COMMAND -> this.builders.buildCommands(data);
            case TRADE -> this.builders.buildTrade(data);
            case DIALOGUE -> {
                this.addInlineField(Component.translatable("envoys.setting.dialog.phrase_label"),
                        this.textField(data.param("text", ""), text -> data.params.put("text", text), 256));
                this.builders.buildOptions(data, true);
            }
            case RANDOM -> this.builders.buildOptions(data, false);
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
                this.addInlineToggle(Component.translatable("envoys.gui.graph.node_dialog.exit"),
                        data.boolParam("exit", false),
                        value -> data.params.put("exit", Boolean.toString(value)));
                EditBox cpBox = this.textField(data.param("cp", ""), text -> data.params.put("cp", text), 64);
                cpBox.setEditable(false);
                this.addInlineField(Component.translatable("envoys.setting.save_point.uuid"), cpBox);
            }
            case LOAD_POINT -> this.addInlineField(Component.translatable("envoys.setting.load_point.name"),
                    this.textField(data.param("target", ""), text -> data.params.put("target", text), 64));
        }
        this.inlineContentHeight = GraphViewNode.HEADER_HEIGHT + this.inlineCursor + NODE_PADDING;
        node.expandedContentHeight = this.inlineContentHeight;
        node.updateHeight();
    }

    void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        GraphViewNode node = this.host.selectedNode;
        if (node == null || !node.expanded) {
            return;
        }
        double localMouseX = this.host.camera.screenToWorldX(mouseX) - node.x;
        double localMouseY = this.host.camera.screenToWorldY(mouseY) - node.y;

        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate((float) this.host.camera.worldToScreenX(node.x),
                (float) this.host.camera.worldToScreenY(node.y), 0.0F);
        guiGraphics.pose().scale((float) this.host.camera.zoom, (float) this.host.camera.zoom, 1.0F);
        for (GuiEventListener widget : this.inlineWidgets) {
            if (widget instanceof EditBox box) {
                this.drawFieldFrame(guiGraphics, box, widget == this.inlineFocused);
            }
        }
        for (InlineLabel label : this.inlineLabels) {
            guiGraphics.drawString(this.host.font(), label.text(), label.x(), label.y(), label.color(), false);
        }
        for (GuiEventListener widget : this.inlineWidgets) {
            if (widget instanceof net.minecraft.client.gui.components.Renderable renderable) {
                renderable.render(guiGraphics, (int) localMouseX, (int) localMouseY, partialTick);
            }
        }
        guiGraphics.pose().popPose();
    }

    void clear() {
        if (this.inlineFocused != null) {
            this.host.setFocused(null);
            this.inlineFocused = null;
        }
        this.inlinePointerCapture = null;
        this.inlineWidgets.clear();
        this.inlineLabels.clear();
    }

    void clearFocus() {
        if (this.inlineFocused != null) {
            if (this.host.getFocused() == this.inlineFocused) {
                this.host.setFocused(null);
            }
            this.inlineFocused = null;
        }
    }

    boolean hasFocus() {
        return this.inlineFocused != null;
    }

    boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (this.inlineFocused != null && this.host.getFocused() == this.inlineFocused) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                this.host.setFocused(null);
                this.inlineFocused = null;
                return true;
            }
            if (this.inlineFocused.keyPressed(keyCode, scanCode, modifiers)) {
                return true;
            }
            return false;
        }
        return false;
    }

    boolean isFocusedByScreen() {
        return this.inlineFocused != null && this.host.getFocused() == this.inlineFocused;
    }

    boolean charTyped(char codePoint, int modifiers) {
        if (this.isFocusedByScreen()) {
            return this.inlineFocused.charTyped(codePoint, modifiers);
        }
        return false;
    }

    boolean dragPointer(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (this.inlinePointerCapture != null && button == 0) {
            GraphViewNode node = this.host.selectedNode;
            if (node != null) {
                double localX = this.host.camera.screenToWorldX(mouseX) - node.x;
                double localY = this.host.camera.screenToWorldY(mouseY) - node.y;
                this.inlinePointerCapture.mouseDragged(localX, localY, button, dragX, dragY);
            }
            return true;
        }
        return false;
    }

    boolean releasePointer(double mouseX, double mouseY, int button) {
        if (this.inlinePointerCapture != null && button == 0) {
            GraphViewNode node = this.host.selectedNode;
            if (node != null) {
                double localX = this.host.camera.screenToWorldX(mouseX) - node.x;
                double localY = this.host.camera.screenToWorldY(mouseY) - node.y;
                this.inlinePointerCapture.mouseReleased(localX, localY, button);
            }
            this.inlinePointerCapture = null;
            return true;
        }
        return false;
    }

    boolean dispatchClick(double mouseX, double mouseY, int button) {
        GraphViewNode node = this.host.selectedNode;
        if (node == null || !node.expanded) {
            return false;
        }
        double localX = this.host.camera.screenToWorldX(mouseX) - node.x;
        double localY = this.host.camera.screenToWorldY(mouseY) - node.y;
        for (int i = this.inlineWidgets.size() - 1; i >= 0; i--) {
            GuiEventListener widget = this.inlineWidgets.get(i);
            if (widget instanceof AbstractWidget abstractWidget && abstractWidget.isMouseOver(localX, localY)) {
                if (widget.mouseClicked(localX, localY, button)) {
                    if (this.inlineWidgets.contains(widget)) {
                        this.inlinePointerCapture = widget;
                    }
                    if (widget instanceof EditBox) {
                        this.inlineFocused = widget;
                        this.host.setFocused(widget);
                    }
                    return true;
                }
            }
        }
        return false;
    }

    int nextInlineRowTop() {
        int y = GraphViewNode.HEADER_HEIGHT + this.inlineCursor;
        this.inlineCursor += NODE_ROW_HEIGHT;
        return y;
    }

    private void addInlineLabel(Component text, int x, int y, int color) {
        this.inlineLabels.add(new InlineLabel(text, x, y, color));
    }

    void addInlineWidget(GuiEventListener widget) {
        this.inlineWidgets.add(widget);
    }

    int inlineWidgetX() {
        return 92;
    }

    int inlineWidgetWidth(boolean trailing) {
        GraphViewNode node = this.host.selectedNode;
        if (node == null) {
            return NODE_FIELD_WIDTH;
        }
        int width = node.width - NODE_PADDING - this.inlineWidgetX();
        if (trailing) {
            width -= NODE_CONTROL_SIZE + 4;
        }
        return Math.max(40, width);
    }

    void addInlineRowWidgets(Component label, EditBox box, Button trailing) {
        int y = this.nextInlineRowTop();
        GraphViewNode node = this.host.selectedNode;
        if (node == null) {
            return;
        }
        if (label != null) {
            int labelMax = Math.max(10, this.inlineWidgetX() - 6 - NODE_PADDING);
            this.addInlineLabel(Component.literal(GraphDraw.trimToWidth(this.host.font(), label.getString(), labelMax)),
                    NODE_PADDING, y + 6, 0xC0C0C0);
        }
        int right = node.width - NODE_PADDING;
        int trailingWidth = trailing == null ? 0 : NODE_CONTROL_SIZE;
        box.setX(this.inlineWidgetX() + FIELD_INSET_X);
        box.setY(y + FIELD_INSET_Y);
        box.setHeight(8);
        box.setWidth(Math.max(8, this.inlineWidgetWidth(trailing != null) - 2 * FIELD_INSET_X));
        this.addInlineWidget(box);
        if (trailing != null) {
            trailing.setX(right - trailingWidth);
            trailing.setY(y);
            trailing.setWidth(trailingWidth);
            trailing.setHeight(18);
            this.addInlineWidget(trailing);
        }
    }

    void addInlineField(Component label, EditBox box) {
        this.addInlineRowWidgets(label, box, null);
    }

    void addInlineWideRow(EditBox box, Button trailing) {
        int y = this.nextInlineRowTop();
        GraphViewNode node = this.host.selectedNode;
        if (node == null) {
            return;
        }
        int right = node.width - NODE_PADDING;
        int trailingWidth = trailing == null ? 0 : NODE_CONTROL_SIZE;
        int frameWidth = Math.max(8, node.width - 2 * NODE_PADDING - trailingWidth - 4);
        box.setX(NODE_PADDING + FIELD_INSET_X);
        box.setY(y + FIELD_INSET_Y);
        box.setHeight(8);
        box.setWidth(Math.max(8, frameWidth - 2 * FIELD_INSET_X));
        this.addInlineWidget(box);
        if (trailing != null) {
            trailing.setX(right - trailingWidth);
            trailing.setY(y);
            trailing.setWidth(trailingWidth);
            trailing.setHeight(18);
            this.addInlineWidget(trailing);
        }
    }

    private void addInlineToggle(Component label, boolean value, Consumer<Boolean> responder) {
        Component text = Component.empty().append(label).append(": ")
                .append(Component.translatable(value ? "envoys.gui.graph.toggle.on" : "envoys.gui.graph.toggle.off"));
        int accent = value ? GraphTheme.COLOR_SUCCESS : 0xFF555555;
        GraphFlatButton toggle = this.flatButton(0, 0, 100, 18, text, accent, () -> {
            responder.accept(!value);
            this.rebuild(this.host.selectedNode);
        });
        this.addInlineFullWidthButton(toggle);
    }

    private void addInlineInfo(Component text) {
        int y = this.nextInlineRowTop();
        this.addInlineLabel(text, NODE_PADDING, y + 6, 0xE0E0E0);
    }

    void addInlineFullWidthButton(Button button) {
        GraphViewNode node = this.host.selectedNode;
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

    GraphFlatButton flatButton(int x, int y, int width, int height, Component label, int accent,
                                       Runnable action) {
        return new GraphFlatButton(x, y, width, height, label, accent, button -> action.run());
    }

    GraphEditBox textField(String value, Consumer<String> responder, int maxLength) {
        GraphEditBox box = new GraphEditBox(this.host.font(), 0, 0,
                Math.max(8, this.inlineWidgetWidth(false) - 2 * FIELD_INSET_X), 8, Component.empty());
        box.setBordered(false);
        box.setTextColor(GraphTheme.COLOR_TEXT);
        box.setHitPadding(FIELD_INSET_X, FIELD_INSET_Y);
        box.setMaxLength(maxLength);
        box.setValue(value == null ? "" : value);
        box.setResponder(responder);
        return box;
    }

    EditBox intField(String value, Consumer<String> responder) {
        EditBox box = this.textField(value, responder, 12);
        box.setFilter(text -> text.chars().allMatch(c -> c == '-' || Character.isDigit(c)));
        return box;
    }

    EditBox floatField(String value, Consumer<String> responder) {
        EditBox box = this.textField(value, responder, 16);
        box.setFilter(text -> text.chars().allMatch(c -> c == '-' || c == '.' || Character.isDigit(c)));
        return box;
    }

    private EditBox nameField(String value) {
        EditBox box = this.textField(value, text -> {
            if (this.host.selectedNode != null) {
                this.host.selectedNode.data.params.put("name", text);
            }
        }, 64);
        box.setFilter(text -> text.chars().allMatch(c -> c == '_' || Character.isLetterOrDigit(c)));
        return box;
    }

    void addCommand() {
        GraphViewNode node = this.host.selectedNode;
        if (node == null) {
            return;
        }
        List<String> commands = GraphNodeNormalizer.splitCommands(node.data.param("commands", ""));
        commands.add("");
        node.data.params.put("commands", String.join("\n", commands));
        this.rebuild(node);
    }

    void removeCommand(int index) {
        GraphViewNode node = this.host.selectedNode;
        if (node == null) {
            return;
        }
        List<String> commands = GraphNodeNormalizer.splitCommands(node.data.param("commands", ""));
        if (index < 0 || index >= commands.size()) {
            return;
        }
        commands.remove(index);
        node.data.params.put("commands", String.join("\n", commands));
        this.rebuild(node);
    }

    void addOption(boolean dialogue) {
        GraphViewNode node = this.host.selectedNode;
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
        this.rebuild(node);
    }

    void removeOption(int index) {
        GraphViewNode node = this.host.selectedNode;
        if (node == null) {
            return;
        }
        GraphNode data = node.data;
        if (index < 0 || index >= data.options.size() || data.options.size() <= 1) {
            return;
        }
        data.options.remove(index);
        final String nodeId = node.id;
        this.host.connections.removeIf(connection ->
                connection.fromId.equals(nodeId) && connection.fromPin == index);
        for (GraphConnection connection : this.host.connections) {
            if (connection.fromId.equals(nodeId) && connection.fromPin > index) {
                connection.fromPin--;
            }
        }
        for (int i = 0; i < data.options.size(); i++) {
            data.options.get(i).key = String.valueOf(i + 1);
        }
        this.rebuild(node);
    }

    void addOffer() {
        GraphViewNode node = this.host.selectedNode;
        if (node == null) {
            return;
        }
        node.data.offers.add(new GraphNode.TradeOffer());
        this.expandedTradeOffers.add(node.data.offers.size() - 1);
        this.rebuild(node);
    }

    void removeOffer(int index) {
        GraphViewNode node = this.host.selectedNode;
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
        this.rebuild(node);
    }

    private void drawFieldFrame(GuiGraphics guiGraphics, EditBox box, boolean focused) {
        int frameX = box.getX() - FIELD_INSET_X;
        int frameY = box.getY() - FIELD_INSET_Y;
        int frameWidth = box.getWidth() + 2 * FIELD_INSET_X;
        GraphDraw.fillPanelBox(guiGraphics, frameX, frameY, frameWidth, FIELD_FRAME_HEIGHT, 3,
                GraphTheme.COLOR_FIELD_BG,
                focused ? GraphTheme.COLOR_FOCUS : GraphTheme.COLOR_CONTROL_BORDER);
    }

    private record InlineLabel(Component text, int x, int y, int color) {
    }
}
