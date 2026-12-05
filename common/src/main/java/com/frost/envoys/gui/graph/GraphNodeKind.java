package com.frost.envoys.gui.graph;

import com.frost.envoys.client.gui.script.ScriptNodeTypes;

import net.minecraft.network.chat.Component;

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
}
