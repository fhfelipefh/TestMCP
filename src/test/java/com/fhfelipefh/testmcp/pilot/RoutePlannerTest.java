package com.fhfelipefh.testmcp.pilot;

import com.fhfelipefh.testmcp.path.Cell;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.OptionalInt;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RoutePlannerTest {

    @Test
    void goesAroundAWall() {
        Ground ground = (x, z, near) -> x == 10 && Math.abs(z) < 8 ? OptionalInt.empty() : OptionalInt.of(0);
        List<Cell> route = RoutePlanner.plan(ground, new Cell(0, 0, 0), 20, 0, 40, Set.of());
        assertEquals(new Cell(20, 0, 0), route.getLast());
        assertTrue(route.stream().anyMatch(cell -> Math.abs(cell.z()) >= 8));
    }

    @Test
    void prefersADryDetourToSwimming() {
        List<Cell> route = RoutePlanner.plan(river(6), new Cell(0, 0, 0), 20, 0, 40, Set.of());
        assertEquals(new Cell(20, 0, 0), route.getLast());
        assertTrue(route.stream().noneMatch(cell -> cell.x() >= 8 && cell.x() <= 12 && cell.z() < 6));
    }

    @Test
    void swimsWhenTheDetourIsTooLong() {
        List<Cell> route = RoutePlanner.plan(river(30), new Cell(0, 0, 0), 20, 0, 40, Set.of());
        assertEquals(new Cell(20, 0, 0), route.getLast());
        assertTrue(route.stream().allMatch(cell -> Math.abs(cell.z()) < 6));
    }

    private static Ground river(int bridge) {
        return new Ground() {
            @Override
            public OptionalInt standing(int x, int z, int near) {
                return OptionalInt.of(0);
            }

            @Override
            public double toll(int x, int y, int z) {
                return x >= 8 && x <= 12 && z != bridge ? 2 : 0;
            }
        };
    }

    @Test
    void refusesAGapItCannotFitThrough() {
        Ground ground = (x, z, near) -> x == 10 && z != 0 ? OptionalInt.empty() : OptionalInt.of(0);
        List<Cell> route = RoutePlanner.plan(ground, new Cell(0, 0, 0), 20, 0, 40, Set.of());
        assertTrue(route.stream().noneMatch(cell -> cell.x() > 10));
    }

    @Test
    void headsAsCloseAsItCanWhenTheGoalIsOutOfRange() {
        List<Cell> route = RoutePlanner.plan((x, z, near) -> OptionalInt.of(0), new Cell(0, 0, 0), 500, 0, 32,
                Set.of());
        assertFalse(route.isEmpty());
        assertEquals(32, route.getLast().x());
    }
}
