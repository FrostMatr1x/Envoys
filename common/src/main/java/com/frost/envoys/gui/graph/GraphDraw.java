package com.frost.envoys.gui.graph;

import com.mojang.math.Axis;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

final class GraphDraw {

    private static final int EDGE_SEGMENTS = 40;
    private static final float ARROW_SUPERSAMPLE = 2.0F;

    private GraphDraw() {
    }

    static void fillRoundedRect(GuiGraphics guiGraphics, int x, int y, int width, int height, int radius, int color) {
        if (width <= 0 || height <= 0) {
            return;
        }
        int r = Math.min(radius, Math.min(width, height) / 2);
        if (r <= 0) {
            guiGraphics.fill(x, y, x + width, y + height, color);
            return;
        }
        guiGraphics.fill(x, y + r, x + width, y + height - r, color);
        for (int dy = 0; dy < r; dy++) {
            int inset = roundedInset(r, dy);
            guiGraphics.fill(x + inset, y + dy, x + width - inset, y + dy + 1, color);
            guiGraphics.fill(x + inset, y + height - 1 - dy, x + width - inset, y + height - dy, color);
        }
    }

    private static int roundedInset(int radius, int dy) {
        double offset = dy + 0.5 - radius;
        double limit = (double) radius * radius - offset * offset;
        if (limit <= 0.0) {
            return radius;
        }
        int inset = (int) Math.ceil(radius - 0.5 - Math.sqrt(limit));
        return Math.max(0, Math.min(radius, inset));
    }

    static void fillPanelBox(GuiGraphics guiGraphics, int x, int y, int width, int height, int radius,
                             int background, int border) {
        if (width <= 0 || height <= 0) {
            return;
        }
        fillRoundedRect(guiGraphics, x, y, width, height, radius, border);
        fillRoundedRect(guiGraphics, x + 1, y + 1, width - 2, height - 2,
                Math.max(1, radius - 1), background);
    }

    static int blend(int base, int accent, float amount) {
        float t = Math.max(0.0f, Math.min(1.0f, amount));
        int ba = (base >>> 24) & 0xFF;
        int br = (base >> 16) & 0xFF;
        int bg = (base >> 8) & 0xFF;
        int bb = base & 0xFF;
        int aa = (accent >>> 24) & 0xFF;
        int ar = (accent >> 16) & 0xFF;
        int ag = (accent >> 8) & 0xFF;
        int ab = accent & 0xFF;
        int a = (int) (ba + (aa - ba) * t);
        int r = (int) (br + (ar - br) * t);
        int g = (int) (bg + (ag - bg) * t);
        int b = (int) (bb + (ab - bb) * t);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    static void fillDisc(GuiGraphics guiGraphics, int centerX, int centerY, int radius, int color) {
        double radiusSq = (radius + 0.45) * (radius + 0.45);
        for (int dy = -radius; dy <= radius; dy++) {
            double dxSq = radiusSq - dy * dy;
            if (dxSq < 0) {
                continue;
            }
            int dx = (int) Math.floor(Math.sqrt(dxSq));
            guiGraphics.fill(centerX - dx, centerY + dy, centerX + dx + 1, centerY + dy + 1, color);
        }
    }

    static void drawPin(GuiGraphics guiGraphics, double x, double y, int radius, int color) {
        int centerX = (int) Math.round(x);
        int centerY = (int) Math.round(y);
        fillDisc(guiGraphics, centerX, centerY, radius, 0xFF1A1A1A);
        fillDisc(guiGraphics, centerX, centerY, Math.max(1, radius - 1), color);
    }

    static void drawCurve(GuiGraphics guiGraphics, Curve curve, int thickness, int color,
                          double arrowLength, double arrowHalfWidth) {
        double previousX = curve.x(0.0);
        double previousY = curve.y(0.0);
        for (int i = 1; i <= EDGE_SEGMENTS; i++) {
            double t = i / (double) EDGE_SEGMENTS;
            double x = curve.x(t);
            double y = curve.y(t);
            drawThickLine(guiGraphics, previousX, previousY, x, y, thickness, color);
            previousX = x;
            previousY = y;
        }
        drawArrow(guiGraphics, curve, color, arrowLength, arrowHalfWidth);
    }

    private static void drawThickLine(GuiGraphics guiGraphics, double x1, double y1, double x2, double y2,
                                      int thickness, int color) {
        double dx = x2 - x1;
        double dy = y2 - y1;
        double length = Math.hypot(dx, dy);
        if (length < 0.01) {
            return;
        }
        int half = thickness / 2;
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(x1, y1, 0.0);
        guiGraphics.pose().mulPose(Axis.ZP.rotation((float) Math.atan2(dy, dx)));
        guiGraphics.fill(0, -half, (int) Math.ceil(length) + 1, thickness - half, color);
        guiGraphics.pose().popPose();
    }

    private static void drawArrow(GuiGraphics guiGraphics, Curve curve, int color,
                                  double arrowLength, double arrowHalfWidth) {
        double t = 0.5;
        double px = curve.x(t);
        double py = curve.y(t);
        double dx = curve.dx(t);
        double dy = curve.dy(t);
        double length = Math.hypot(dx, dy);
        if (length < 1.0E-4) {
            dx = 1.0;
            dy = 0.0;
            length = 1.0;
        }
        dx /= length;
        dy /= length;

        double half = arrowLength / 2.0;
        double halfWidth = arrowHalfWidth;
        double tipX = px + dx * half;
        double tipY = py + dy * half;
        double baseX = px - dx * half;
        double baseY = py - dy * half;
        double perpX = -dy;
        double perpY = dx;
        double leftX = baseX + perpX * halfWidth;
        double leftY = baseY + perpY * halfWidth;
        double rightX = baseX - perpX * halfWidth;
        double rightY = baseY - perpY * halfWidth;

        double centerX = (tipX + leftX + rightX) / 3.0;
        double centerY = (tipY + leftY + rightY) / 3.0;
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(centerX, centerY, 0.0);
        guiGraphics.pose().scale(1.0F / ARROW_SUPERSAMPLE, 1.0F / ARROW_SUPERSAMPLE, 1.0F);
        fillTriangle(guiGraphics,
                (tipX - centerX) * ARROW_SUPERSAMPLE, (tipY - centerY) * ARROW_SUPERSAMPLE,
                (leftX - centerX) * ARROW_SUPERSAMPLE, (leftY - centerY) * ARROW_SUPERSAMPLE,
                (rightX - centerX) * ARROW_SUPERSAMPLE, (rightY - centerY) * ARROW_SUPERSAMPLE,
                color);
        guiGraphics.pose().popPose();
    }

    private static void fillTriangle(GuiGraphics guiGraphics, double x1, double y1, double x2, double y2,
                                     double x3, double y3, int color) {
        int minY = (int) Math.floor(Math.min(y1, Math.min(y2, y3)));
        int maxY = (int) Math.ceil(Math.max(y1, Math.max(y2, y3)));
        double[] intersections = new double[3];
        for (int y = minY; y <= maxY; y++) {
            double scanY = y + 0.5;
            int count = 0;
            count = addIntersection(intersections, count, x1, y1, x2, y2, scanY);
            count = addIntersection(intersections, count, x2, y2, x3, y3, scanY);
            count = addIntersection(intersections, count, x3, y3, x1, y1, scanY);
            if (count >= 2) {
                double minX = Math.min(intersections[0], intersections[1]);
                double maxX = Math.max(intersections[0], intersections[1]);
                guiGraphics.fill((int) Math.floor(minX), y, (int) Math.ceil(maxX), y + 1, color);
            }
        }
    }

    private static int addIntersection(double[] intersections, int count, double ax, double ay,
                                       double bx, double by, double y) {
        if (count >= intersections.length) {
            return count;
        }
        if ((ay <= y && by > y) || (by <= y && ay > y)) {
            double t = (y - ay) / (by - ay);
            intersections[count] = ax + t * (bx - ax);
            return count + 1;
        }
        return count;
    }

    static String trimToWidth(Font font, String text, int maxWidth) {
        if (text == null) {
            return "";
        }
        if (maxWidth <= 0) {
            return "";
        }
        if (font.width(text) <= maxWidth) {
            return text;
        }
        String ellipsis = "...";
        int limit = Math.max(0, maxWidth - font.width(ellipsis));
        return font.plainSubstrByWidth(text, limit) + ellipsis;
    }
}
