package com.frost.envoys.gui.graph;

import java.util.List;

import com.frost.envoys.client.gui.script.GraphNode;

import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

class GraphInlineBuilders {

    private final GraphInlineEditor editor;

    GraphInlineBuilders(GraphInlineEditor editor) {
        this.editor = editor;
    }

    void buildLookAt(GraphNode data) {
        GraphViewNode node = this.editor.selectedNode();
        if (node == null) {
            return;
        }
        int y = this.editor.nextInlineRowTop();
        Component label = Component.translatable("envoys.setting.lookat.mode",
                Component.translatable("coords".equals(data.param("mode", "player"))
                        ? "envoys.setting.lookat.mode_coords" : "envoys.setting.lookat.mode_player"));
        GraphFlatButton modeButton = this.editor.flatButton(this.editor.inlineWidgetX(), y,
                this.editor.inlineWidgetWidth(false), 18, label, GraphTheme.COLOR_FOCUS, () -> {
                    boolean coords = "coords".equals(data.param("mode", "player"));
                    data.params.put("mode", coords ? "player" : "coords");
                    this.editor.rebuild(this.editor.selectedNode());
                });
        this.editor.addInlineWidget(modeButton);
    }

    void buildCommands(GraphNode data) {
        List<String> commands = GraphNodeNormalizer.splitCommands(data.param("commands", ""));
        if (commands.isEmpty()) {
            commands.add("");
        }
        for (int i = 0; i < commands.size(); i++) {
            final int index = i;
            EditBox box = this.editor.textField(commands.get(i), text -> {
                List<String> current = GraphNodeNormalizer.splitCommands(data.param("commands", ""));
                while (current.size() <= index) {
                    current.add("");
                }
                current.set(index, text);
                data.params.put("commands", String.join("\n", current));
            }, 256);
            GraphFlatButton remove = this.editor.flatButton(0, 0, GraphInlineEditor.NODE_CONTROL_SIZE, 18,
                    Component.literal("×"), GraphTheme.COLOR_DANGER, () -> this.editor.removeCommand(index));
            this.editor.addInlineWideRow(box, remove);
        }
        GraphFlatButton add = this.editor.flatButton(0, 0, this.editor.inlineWidgetWidth(false), 18,
                Component.translatable("envoys.setting.command.add_command"), GraphTheme.COLOR_FOCUS,
                this.editor::addCommand);
        this.editor.addInlineFullWidthButton(add);
    }

    void buildOptions(GraphNode data, boolean dialogue) {
        int max = dialogue ? 4 : 10;
        for (int i = 0; i < data.options.size(); i++) {
            final int index = i;
            GraphNode.BranchOption option = data.options.get(i);
            EditBox box = this.editor.textField(option.label, text -> {
                if (index < data.options.size()) {
                    data.options.get(index).label = text;
                }
            }, 64);
            GraphFlatButton remove = this.editor.flatButton(0, 0, GraphInlineEditor.NODE_CONTROL_SIZE, 18,
                    Component.literal("×"), GraphTheme.COLOR_DANGER, () -> this.editor.removeOption(index));
            this.editor.addInlineRowWidgets(Component.translatable("envoys.setting.branch.option_n", index + 1),
                    box, remove);
        }
        GraphFlatButton add = this.editor.flatButton(0, 0, this.editor.inlineWidgetWidth(false), 18,
                Component.translatable("envoys.setting.dialog.add_option"), GraphTheme.COLOR_SUCCESS,
                () -> this.editor.addOption(dialogue));
        add.active = data.options.size() < max;
        this.editor.addInlineFullWidthButton(add);
    }

    void buildTrade(GraphNode data) {
        GraphViewNode node = this.editor.selectedNode();
        if (node == null) {
            return;
        }
        for (int i = 0; i < data.offers.size(); i++) {
            final int index = i;
            final GraphNode.TradeOffer offer = data.offers.get(i);
            boolean expanded = this.editor.isOfferExpanded(index);

            int headerY = this.editor.nextInlineRowTop();
            Component header = Component.translatable("envoys.gui.graph.node_dialog.trade_n", index + 1)
                    .copy().append(Component.literal(expanded ? " ▾" : " ▸"));
            int headerWidth = node.width - this.editor.inlineWidgetX() - GraphInlineEditor.NODE_PADDING
                    - GraphInlineEditor.NODE_CONTROL_SIZE - 4;
            GraphFlatButton toggle = this.editor.flatButton(this.editor.inlineWidgetX(), headerY,
                    Math.max(40, headerWidth), 18, header, GraphTheme.COLOR_FOCUS,
                    () -> this.editor.toggleOfferExpanded(index));
            this.editor.addInlineWidget(toggle);

            GraphFlatButton remove = this.editor.flatButton(
                    node.width - GraphInlineEditor.NODE_PADDING - GraphInlineEditor.NODE_CONTROL_SIZE, headerY,
                    GraphInlineEditor.NODE_CONTROL_SIZE, 18, Component.literal("×"), GraphTheme.COLOR_DANGER,
                    () -> this.editor.removeOffer(index));
            this.editor.addInlineWidget(remove);

            if (!expanded) {
                continue;
            }

            this.editor.addInlineField(Component.translatable("envoys.gui.graph.node_dialog.trade_in1"),
                    this.editor.textField(offer.in1, text -> offer.in1 = text, 128));
            this.editor.addInlineField(Component.translatable("envoys.gui.graph.node_dialog.trade_in1count"),
                    this.editor.intField(Integer.toString(offer.in1count),
                            text -> offer.in1count = GraphNodeNormalizer.parseInt(text, offer.in1count)));
            this.editor.addInlineField(Component.translatable("envoys.gui.graph.node_dialog.trade_in2"),
                    this.editor.textField(offer.in2, text -> offer.in2 = text, 128));
            this.editor.addInlineField(Component.translatable("envoys.gui.graph.node_dialog.trade_in2count"),
                    this.editor.intField(Integer.toString(offer.in2count),
                            text -> offer.in2count = GraphNodeNormalizer.parseInt(text, offer.in2count)));
            this.editor.addInlineField(Component.translatable("envoys.gui.graph.node_dialog.trade_out"),
                    this.editor.textField(offer.out, text -> offer.out = text, 128));
            this.editor.addInlineField(Component.translatable("envoys.gui.graph.node_dialog.trade_outcount"),
                    this.editor.intField(Integer.toString(offer.outcount),
                            text -> offer.outcount = GraphNodeNormalizer.parseInt(text, offer.outcount)));
            this.editor.addInlineField(Component.translatable("envoys.gui.graph.node_dialog.trade_price"),
                    this.editor.floatField(Float.toString(offer.priceMultiplier),
                            text -> offer.priceMultiplier = GraphNodeNormalizer.parseFloat(text,
                                    offer.priceMultiplier)));
            this.editor.addInlineField(Component.translatable("envoys.gui.graph.node_dialog.trade_demand"),
                    this.editor.intField(Integer.toString(offer.demand),
                            text -> offer.demand = GraphNodeNormalizer.parseInt(text, offer.demand)));
            this.editor.addInlineField(Component.translatable("envoys.gui.graph.node_dialog.trade_max"),
                    this.editor.intField(Integer.toString(offer.maxTrades),
                            text -> offer.maxTrades = GraphNodeNormalizer.parseInt(text, offer.maxTrades)));
            this.editor.addInlineField(Component.translatable("envoys.gui.graph.node_dialog.trade_reset"),
                    this.editor.intField(Integer.toString(offer.resetTime),
                            text -> offer.resetTime = GraphNodeNormalizer.parseInt(text, offer.resetTime)));
            this.editor.addInlineField(Component.translatable("envoys.gui.graph.node_dialog.trade_level"),
                    this.editor.intField(Integer.toString(offer.requiredLevel),
                            text -> offer.requiredLevel = GraphNodeNormalizer.parseInt(text, offer.requiredLevel)));
        }
        GraphFlatButton add = this.editor.flatButton(0, 0, this.editor.inlineWidgetWidth(false), 18,
                Component.translatable("envoys.gui.common.add"), GraphTheme.COLOR_SUCCESS,
                this.editor::addOffer);
        this.editor.addInlineFullWidthButton(add);
    }
}
