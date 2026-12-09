package com.frost.envoys.gui.graph;

import java.util.ArrayList;
import java.util.List;

import com.frost.envoys.client.gui.script.GraphNode;

final class GraphNodeNormalizer {

    private GraphNodeNormalizer() {
    }

    static void normalize(GraphNodeKind kind, GraphNode data) {
        switch (kind) {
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

    private static void normalizeFloat(GraphNode data, String key) {
        float value = data.floatParam(key, 0.0f);
        if (!Float.isFinite(value)) {
            value = 0.0f;
        }
        data.params.put(key, Float.toString(value));
    }

    private static void normalizeOptions(GraphNode data, int min, int max) {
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

    private static void normalizeTrade(GraphNode data) {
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

    static List<String> splitCommands(String raw) {
        List<String> commands = new ArrayList<>();
        if (raw == null || raw.isEmpty()) {
            return commands;
        }
        for (String line : raw.split("\n", -1)) {
            commands.add(line);
        }
        return commands;
    }

    static int parseInt(String text, int fallback) {
        try {
            return Integer.parseInt(text.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    static float parseFloat(String text, float fallback) {
        try {
            return Float.parseFloat(text.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}
