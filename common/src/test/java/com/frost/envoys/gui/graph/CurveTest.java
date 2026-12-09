package com.frost.envoys.gui.graph;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class CurveTest {

    private static final double EPSILON = 1.0E-9;

    @Test
    void endpointsAreExact() {
        Curve curve = Curve.between(0.0, 0.0, 100.0, 100.0, 10.0);

        assertEquals(0.0, curve.x(0.0), EPSILON);
        assertEquals(0.0, curve.y(0.0), EPSILON);
        assertEquals(100.0, curve.x(1.0), EPSILON);
        assertEquals(100.0, curve.y(1.0), EPSILON);
    }

    @Test
    void symmetricCurveMidpoint() {
        Curve curve = Curve.between(0.0, 0.0, 100.0, 100.0, 10.0);

        assertEquals(50.0, curve.x(0.5), EPSILON);
        assertEquals(50.0, curve.y(0.5), EPSILON);
    }

    @Test
    void controlOffsetUsesLargerOfOffsetAndHalfSpan() {
        Curve near = Curve.between(0.0, 0.0, 20.0, 0.0, 36.0);
        Curve wide = Curve.between(0.0, 0.0, 200.0, 0.0, 36.0);

        assertEquals(36.0, near.c1x(), EPSILON);
        assertEquals(100.0, wide.c1x(), EPSILON);
    }

    @Test
    void derivativesAtStart() {
        Curve curve = Curve.between(0.0, 0.0, 100.0, 100.0, 10.0);

        assertEquals(150.0, curve.dx(0.0), EPSILON);
        assertEquals(0.0, curve.dy(0.0), EPSILON);
    }
}
