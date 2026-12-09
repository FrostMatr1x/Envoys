package com.frost.envoys.gui.graph;

import com.frost.envoys.client.gui.script.GraphNode;

import net.minecraft.network.chat.Component;

public class GraphViewNode {

    public static final int BASE_WIDTH = 160;
    public static final int BASE_HEIGHT = 64;
    public static final int EXPANDED_WIDTH = 260;
    public static final int HEADER_HEIGHT = 20;
    private static final int PIN_ROW_HEIGHT = 14;

    public final String id;
    public final GraphNodeKind kind;
    public final GraphNode data;
    public int x;
    public int y;
    public int width = BASE_WIDTH;
    public int height = BASE_HEIGHT;
    public boolean expanded;
    public int expandedContentHeight;

    public GraphViewNode(String id, GraphNodeKind kind, int x, int y) {
        this.id = id;
        this.kind = kind;
        this.x = x;
        this.y = y;
        this.data = new GraphNode(id, kind.typeId());
        applyDefaults(this.data);
        updateHeight();
    }

    public GraphViewNode(String id, GraphNodeKind kind, int x, int y, GraphNode data) {
        this.id = id;
        this.kind = kind;
        this.x = x;
        this.y = y;
        this.data = data;
        this.data.id = id;
        this.data.type = kind.typeId();
        updateHeight();
    }

    public boolean isStart() {
        return this.kind == GraphNodeKind.START;
    }

    public boolean acceptsIncoming() {
        return !isStart();
    }

    public int outputPinCount() {
        return switch (this.kind) {
            case DIALOGUE, RANDOM -> Math.max(1, this.data.options.size());
            case QUEST_CHECK -> 2;
            default -> this.kind.outputPins();
        };
    }

    public Component outputPinLabel(int pin) {
        if (outputPinCount() <= 1) {
            return Component.translatable("envoys.gui.graph.pin.next");
        }
        if (this.kind == GraphNodeKind.QUEST_CHECK) {
            return Component.translatable(pin == 0
                    ? "envoys.gui.graph.pin.completed" : "envoys.gui.graph.pin.not_completed");
        }
        if (pin >= 0 && pin < this.data.options.size()) {
            GraphNode.BranchOption option = this.data.options.get(pin);
            if (option.label != null && !option.label.isBlank()) {
                return Component.literal(option.label);
            }
            if (option.key != null && !option.key.isBlank()) {
                return Component.literal(option.key);
            }
        }
        return Component.translatable("envoys.setting.branch.option_n", pin + 1);
    }

    public int compactHeight() {
        int pins = outputPinCount();
        return Math.max(BASE_HEIGHT, 20 + Math.max(1, pins) * PIN_ROW_HEIGHT);
    }

    public void updateHeight() {
        int compact = compactHeight();
        this.width = this.expanded ? EXPANDED_WIDTH : BASE_WIDTH;
        this.height = this.expanded ? Math.max(compact, this.expandedContentHeight) : compact;
    }

    private void applyDefaults(GraphNode node) {
        switch (this.kind) {
            case WAIT -> node.params.put("ticks", "20");
            case MOVE -> {
                node.params.put("x", "0.0");
                node.params.put("y", "0.0");
                node.params.put("z", "0.0");
            }
            case LOOK_AT -> node.params.put("mode", "player");
            case SAVE_POINT -> {
                node.params.put("name", "checkpoint");
                node.params.put("cp", java.util.UUID.randomUUID().toString());
                node.params.put("exit", "false");
            }
            case DIALOGUE -> {
                node.params.put("text", "");
                node.options.add(new GraphNode.BranchOption("1", "Option 1", null));
                node.options.add(new GraphNode.BranchOption("2", "Option 2", null));
            }
            case RANDOM -> {
                node.options.add(new GraphNode.BranchOption("1", "Option 1", null));
                node.options.add(new GraphNode.BranchOption("2", "Option 2", null));
            }
            case QUEST_CHECK -> {
                node.params.put("quest", "");
                node.options.add(new GraphNode.BranchOption("completed", "Completed", null));
                node.options.add(new GraphNode.BranchOption("not_completed", "Not completed", null));
            }
            case LOAD_POINT -> node.params.put("target", "");
            default -> {
            }
        }
    }
}
