package com.fhfelipefh.testmcp.path;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpiralTest {

    @Test
    void visitsEveryPointOfEachRingOnceFromTheInsideOut() {
        List<Cell> waypoints = Spiral.waypoints(new Cell(0, 64, 0), 40, 80);
        assertEquals(24, waypoints.size());
        assertEquals(24, new HashSet<>(waypoints).size());
        assertTrue(waypoints.subList(0, 8).stream().allMatch(cell -> Math.max(Math.abs(cell.x()), Math.abs(cell.z())) == 40));
        assertTrue(waypoints.subList(8, 24).stream().allMatch(cell -> Math.max(Math.abs(cell.x()), Math.abs(cell.z())) == 80));
    }

    @Test
    void neighbouringStopsAreOneStepApart() {
        List<Cell> waypoints = Spiral.waypoints(new Cell(10, 64, -5), 40, 40);
        for (int index = 1; index < waypoints.size(); index++) {
            Cell from = waypoints.get(index - 1);
            Cell to = waypoints.get(index);
            assertEquals(40, Math.abs(from.x() - to.x()) + Math.abs(from.z() - to.z()));
        }
    }
}
