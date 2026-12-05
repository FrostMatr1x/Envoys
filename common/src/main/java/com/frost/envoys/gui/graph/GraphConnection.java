package com.frost.envoys.gui.graph;

public final class GraphConnection {

    public final String fromId;
    public int fromPin;
    public final String toId;

    public GraphConnection(String fromId, int fromPin, String toId) {
        this.fromId = fromId;
        this.fromPin = fromPin;
        this.toId = toId;
    }
}
