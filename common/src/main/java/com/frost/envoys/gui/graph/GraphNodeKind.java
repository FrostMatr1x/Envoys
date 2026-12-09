package com.frost.envoys.gui.graph;

import com.frost.envoys.client.gui.script.ScriptNodeTypes;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

public enum GraphNodeKind {
    START(ScriptNodeTypes.START, 0xFF4CAF50, 1),
    SAY(ScriptNodeTypes.SAY, 0xFF5B9BD5, 1),
    WAIT(ScriptNodeTypes.WAIT, 0xFF7E57C2, 1),
    MOVE(ScriptNodeTypes.MOVE, 0xFF26A69A, 1),
    LOOK_AT(ScriptNodeTypes.LOOK_AT, 0xFF00ACC1, 1),
    COMMAND(ScriptNodeTypes.COMMAND, 0xFFEF5350, 1),
    TRADE(ScriptNodeTypes.TRADE, 0xFFFFB74D, 1),
    DIALOGUE(ScriptNodeTypes.DIALOGUE, 0xFF4A90E2, 2),
    RANDOM(ScriptNodeTypes.RANDOM, 0xFFAB47BC, 2),
    QUEST_START(ScriptNodeTypes.QUEST_START, 0xFF66BB6A, 1),
    QUEST_CHECK(ScriptNodeTypes.QUEST_CHECK, 0xFFE0A030, 2),
    QUEST_ADVANCE(ScriptNodeTypes.QUEST_ADVANCE, 0xFF9CCC65, 1),
    QUEST_COMPLETE(ScriptNodeTypes.QUEST_COMPLETE, 0xFF2E7D32, 1),
    SAVE_POINT(ScriptNodeTypes.SAVE_POINT, 0xFF8D6E63, 1),
    LOAD_POINT(ScriptNodeTypes.LOAD_POINT, 0xFFD4A373, 1);

    private final String typeId;
    private final int color;
    private final int outputPins;

    GraphNodeKind(String typeId, int color, int outputPins) {
        this.typeId = typeId;
        this.color = color;
        this.outputPins = outputPins;
    }

    public String typeId() {
        return this.typeId;
    }

    public int color() {
        return this.color;
    }

    public int outputPins() {
        return this.outputPins;
    }

    public Component display() {
        return ScriptNodeTypes.displayName(this.typeId);
    }

    public Item icon() {
        return switch (this) {
            case SAY -> Items.PAPER;
            case WAIT -> Items.CLOCK;
            case MOVE -> Items.LEATHER_BOOTS;
            case LOOK_AT -> Items.COMPASS;
            case COMMAND -> Items.COMMAND_BLOCK;
            case TRADE -> Items.EMERALD;
            case DIALOGUE -> Items.OAK_SIGN;
            case RANDOM -> Items.ENDER_EYE;
            case QUEST_START -> Items.WRITTEN_BOOK;
            case QUEST_CHECK -> Items.SPYGLASS;
            case QUEST_ADVANCE -> Items.ARROW;
            case QUEST_COMPLETE -> Items.EXPERIENCE_BOTTLE;
            case SAVE_POINT -> Items.ENDER_CHEST;
            case LOAD_POINT -> Items.ENDER_PEARL;
            case START -> Items.LIME_DYE;
        };
    }

    public Component hint() {
        String key = switch (this) {
            case START -> "envoys.gui.graph.hint.start";
            case SAY -> "envoys.gui.graph.hint.say";
            case WAIT -> "envoys.gui.graph.hint.wait";
            case MOVE -> "envoys.gui.graph.hint.move";
            case LOOK_AT -> "envoys.gui.graph.hint.look_at";
            case COMMAND -> "envoys.gui.graph.hint.command";
            case TRADE -> "envoys.gui.graph.hint.trade";
            case DIALOGUE -> "envoys.gui.graph.hint.dialogue_choice";
            case RANDOM -> "envoys.gui.graph.hint.random_choice";
            case QUEST_START -> "envoys.gui.graph.hint.quest_start";
            case QUEST_CHECK -> "envoys.gui.graph.hint.quest_check";
            case QUEST_ADVANCE -> "envoys.gui.graph.hint.quest_advance";
            case QUEST_COMPLETE -> "envoys.gui.graph.hint.quest_complete";
            case SAVE_POINT -> "envoys.gui.graph.hint.savepoint";
            case LOAD_POINT -> "envoys.gui.graph.hint.loadpoint";
        };
        return Component.translatable(key);
    }
}
