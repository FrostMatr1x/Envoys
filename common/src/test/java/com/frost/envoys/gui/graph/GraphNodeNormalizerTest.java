package com.frost.envoys.gui.graph;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import com.frost.envoys.client.gui.script.GraphNode;

import org.junit.jupiter.api.Test;

class GraphNodeNormalizerTest {

    @Test
    void dialogueOptionsAreBoundedAndReindexed() {
        GraphNode node = new GraphNode("n1", GraphNodeKind.DIALOGUE.typeId());
        GraphNodeNormalizer.normalize(GraphNodeKind.DIALOGUE, node);

        assertEquals(1, node.options.size());
        assertEquals("1", node.options.get(0).key);

        for (int i = 0; i < 10; i++) {
            node.options.add(new GraphNode.BranchOption("x", "  option " + i + "  ", null));
        }
        GraphNodeNormalizer.normalize(GraphNodeKind.DIALOGUE, node);

        assertEquals(4, node.options.size());
        for (int i = 0; i < node.options.size(); i++) {
            assertEquals(Integer.toString(i + 1), node.options.get(i).key);
            assertEquals(node.options.get(i).label.trim(), node.options.get(i).label);
        }
    }

    @Test
    void tradeValuesAreClamped() {
        GraphNode node = new GraphNode("n1", GraphNodeKind.TRADE.typeId());
        GraphNode.TradeOffer offer = new GraphNode.TradeOffer();
        offer.in1 = "  minecraft:emerald  ";
        offer.in1count = 0;
        offer.priceMultiplier = -2.0f;
        offer.demand = -5;
        offer.requiredLevel = -1;
        node.offers.add(offer);

        GraphNodeNormalizer.normalize(GraphNodeKind.TRADE, node);

        assertEquals("minecraft:emerald", offer.in1);
        assertTrue(offer.in1count >= 1);
        assertTrue(offer.priceMultiplier > 0.0f);
        assertEquals(0, offer.demand);
        assertEquals(0, offer.requiredLevel);
    }

    @Test
    void savePointNameFallsBackWhenInvalid() {
        GraphNode node = new GraphNode("n1", GraphNodeKind.SAVE_POINT.typeId());
        node.params.put("name", "bad name!");

        GraphNodeNormalizer.normalize(GraphNodeKind.SAVE_POINT, node);

        assertEquals("checkpoint", node.param("name", ""));
    }

    @Test
    void waitTicksAreNotNegative() {
        GraphNode node = new GraphNode("n1", GraphNodeKind.WAIT.typeId());
        node.params.put("ticks", "-20");

        GraphNodeNormalizer.normalize(GraphNodeKind.WAIT, node);

        assertEquals("0", node.param("ticks", ""));
    }

    @Test
    void commandsAreSplitAndTrimmed() {
        List<String> commands = GraphNodeNormalizer.splitCommands("a\n\nb");
        assertEquals(3, commands.size());
        assertEquals("", commands.get(1));

        GraphNode node = new GraphNode("n1", GraphNodeKind.COMMAND.typeId());
        node.params.put("commands", "  say hi  \n\n  kill @s  ");
        GraphNodeNormalizer.normalize(GraphNodeKind.COMMAND, node);

        assertEquals("say hi\nkill @s", node.param("commands", ""));
    }

    @Test
    void numberParsingFallsBack() {
        assertEquals(5, GraphNodeNormalizer.parseInt("oops", 5));
        assertEquals(42, GraphNodeNormalizer.parseInt(" 42 ", 0));
        assertEquals(1.5f, GraphNodeNormalizer.parseFloat("1.5", 0.0f), 1.0E-6f);
        assertEquals(3.0f, GraphNodeNormalizer.parseFloat("nan-value", 3.0f), 1.0E-6f);
    }
}
