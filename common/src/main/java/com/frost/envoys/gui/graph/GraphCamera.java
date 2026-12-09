package com.frost.envoys.gui.graph;

class GraphCamera {

    static final double MIN_ZOOM = 0.1;
    static final double MAX_ZOOM = 2.0;
    static final double ZOOM_FACTOR = 1.15;

    double zoom = 1.0;
    double panX = 0;
    double panY = 0;

    double screenToWorldX(double screenX) {
        return (screenX - this.panX) / this.zoom;
    }

    double screenToWorldY(double screenY) {
        return (screenY - this.panY) / this.zoom;
    }

    double worldToScreenX(double worldX) {
        return worldX * this.zoom + this.panX;
    }

    double worldToScreenY(double worldY) {
        return worldY * this.zoom + this.panY;
    }

    void zoomAt(double mouseX, double mouseY, double scrollY) {
        double worldX = this.screenToWorldX(mouseX);
        double worldY = this.screenToWorldY(mouseY);
        double factor = scrollY > 0 ? ZOOM_FACTOR : 1.0 / ZOOM_FACTOR;
        double newZoom = GraphGeometry.clamp(this.zoom * factor, MIN_ZOOM, MAX_ZOOM);
        this.panX = mouseX - worldX * newZoom;
        this.panY = mouseY - worldY * newZoom;
        this.zoom = newZoom;
    }
}
