package com.frost.envoys.gui.graph;

record Curve(double x1, double y1, double c1x, double c1y, double c2x, double c2y,
             double x2, double y2) {

    static Curve between(double x1, double y1, double x2, double y2, double controlOffset) {
        double dx = Math.max(controlOffset, Math.abs(x2 - x1) * 0.5);
        return new Curve(x1, y1, x1 + dx, y1, x2 - dx, y2, x2, y2);
    }

    double x(double t) {
        double mt = 1.0 - t;
        return mt * mt * mt * this.x1
                + 3.0 * mt * mt * t * this.c1x
                + 3.0 * mt * t * t * this.c2x
                + t * t * t * this.x2;
    }

    double y(double t) {
        double mt = 1.0 - t;
        return mt * mt * mt * this.y1
                + 3.0 * mt * mt * t * this.c1y
                + 3.0 * mt * t * t * this.c2y
                + t * t * t * this.y2;
    }

    double dx(double t) {
        double mt = 1.0 - t;
        return 3.0 * mt * mt * (this.c1x - this.x1)
                + 6.0 * mt * t * (this.c2x - this.c1x)
                + 3.0 * t * t * (this.x2 - this.c2x);
    }

    double dy(double t) {
        double mt = 1.0 - t;
        return 3.0 * mt * mt * (this.c1y - this.y1)
                + 6.0 * mt * t * (this.c2y - this.c1y)
                + 3.0 * t * t * (this.y2 - this.c2y);
    }
}
