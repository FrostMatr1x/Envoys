package com.frost.envoys.gui.graph;

import java.util.List;

final class GraphGeometry {

    static final double PIN_BASE_RADIUS = 4.0;
    static final double PIN_MIN_RADIUS = 3.0;
    static final double PIN_MAX_RADIUS = 4.0;
    static final double PIN_LOD_ZOOM = 0.18;
    static final double PIN_HIT_RADIUS = 8.0;
    static final double EDGE_HIT_RADIUS = 6.0;
    private static final int ARROW_LEN = 9;
    private static final int ARROW_HALF_WIDTH = 4;
    private static final double ARROW_MIN_LEN = 5.0;
    private static final double ARROW_MAX_LEN = 11.0;

    private GraphGeometry() {
    }

    static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    static double distanceSq(double x1, double y1, double x2, double y2) {
        double dx = x1 - x2;
        double dy = y1 - y2;
        return dx * dx + dy * dy;
    }

    static double distanceToSegmentSq(double px, double py, double ax, double ay,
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

    static double inputPinScreenX(GraphCamera camera, GraphViewNode node) {
        return camera.worldToScreenX(node.x);
    }

    static double inputPinScreenY(GraphCamera camera, GraphViewNode node) {
        return camera.worldToScreenY(node.y + node.height / 2.0);
    }

    static double outputPinScreenX(GraphCamera camera, GraphViewNode node) {
        return camera.worldToScreenX(node.x + node.width);
    }

    static double outputPinScreenY(GraphCamera camera, GraphViewNode node, int pin) {
        return camera.worldToScreenY(outputPinWorldY(node, pin));
    }

    static double outputPinWorldY(GraphViewNode node, int pin) {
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

    static int pinScreenRadius(GraphCamera camera) {
        return (int) Math.round(clamp(PIN_BASE_RADIUS * camera.zoom, PIN_MIN_RADIUS, PIN_MAX_RADIUS));
    }

    static int connectionThickness(GraphCamera camera, boolean hover) {
        int max = hover ? 3 : 2;
        int scaled = (int) Math.round(max * camera.zoom);
        return Math.max(1, Math.min(max, scaled));
    }

    static double connectionControlOffset(GraphCamera camera) {
        return clamp(36.0 * camera.zoom, 6.0, 36.0);
    }

    static double arrowLength(GraphCamera camera) {
        return clamp(ARROW_LEN * camera.zoom, ARROW_MIN_LEN, ARROW_MAX_LEN);
    }

    static double arrowHalfWidth(GraphCamera camera) {
        return arrowLength(camera) * (ARROW_HALF_WIDTH / (double) ARROW_LEN);
    }

    static Curve connectionCurve(GraphConnection connection, List<GraphViewNode> nodes, GraphCamera camera) {
        GraphViewNode from = findNode(nodes, connection.fromId);
        GraphViewNode to = findNode(nodes, connection.toId);
        if (from == null || to == null) {
            return null;
        }
        int pin = Math.max(0, Math.min(connection.fromPin, from.outputPinCount() - 1));
        return Curve.between(
                outputPinScreenX(camera, from), outputPinScreenY(camera, from, pin),
                inputPinScreenX(camera, to), inputPinScreenY(camera, to), connectionControlOffset(camera));
    }

    static GraphViewNode findNode(List<GraphViewNode> nodes, String id) {
        for (GraphViewNode node : nodes) {
            if (node.id.equals(id)) {
                return node;
            }
        }
        return null;
    }

    static GraphViewNode findNodeAt(List<GraphViewNode> nodes, double worldX, double worldY) {
        for (int i = nodes.size() - 1; i >= 0; i--) {
            GraphViewNode node = nodes.get(i);
            if (worldX >= node.x && worldX <= node.x + node.width
                    && worldY >= node.y && worldY <= node.y + node.height) {
                return node;
            }
        }
        return null;
    }

    static PinRef findOutputPinAt(List<GraphViewNode> nodes, GraphCamera camera, double mouseX, double mouseY) {
        if (camera.zoom < PIN_LOD_ZOOM) {
            return null;
        }
        double hitSq = PIN_HIT_RADIUS * PIN_HIT_RADIUS;
        for (int i = nodes.size() - 1; i >= 0; i--) {
            GraphViewNode node = nodes.get(i);
            for (int pin = 0; pin < node.outputPinCount(); pin++) {
                if (distanceSq(mouseX, mouseY, outputPinScreenX(camera, node),
                        outputPinScreenY(camera, node, pin)) <= hitSq) {
                    return new PinRef(node, pin);
                }
            }
        }
        return null;
    }

    static GraphViewNode findInputPinAt(List<GraphViewNode> nodes, GraphCamera camera, double mouseX, double mouseY) {
        if (camera.zoom < PIN_LOD_ZOOM) {
            return null;
        }
        double hitSq = PIN_HIT_RADIUS * PIN_HIT_RADIUS;
        for (int i = nodes.size() - 1; i >= 0; i--) {
            GraphViewNode node = nodes.get(i);
            if (!node.acceptsIncoming()) {
                continue;
            }
            if (distanceSq(mouseX, mouseY, inputPinScreenX(camera, node),
                    inputPinScreenY(camera, node)) <= hitSq) {
                return node;
            }
        }
        return null;
    }

    static GraphConnection findConnectionAt(List<GraphConnection> connections, List<GraphViewNode> nodes,
                                            GraphCamera camera, double mouseX, double mouseY) {
        double hitSq = EDGE_HIT_RADIUS * EDGE_HIT_RADIUS;
        for (int i = connections.size() - 1; i >= 0; i--) {
            GraphConnection connection = connections.get(i);
            Curve curve = connectionCurve(connection, nodes, camera);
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

    record PinRef(GraphViewNode node, int pin) {
    }
}
