package com.fhfelipefh.testmcp.path;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PathFinderTest {

    private final Set<Cell> blocks = new HashSet<>();
    private final Set<Cell> ladders = new HashSet<>();

    private final Terrain terrain = new Terrain() {
        @Override
        public boolean open(int x, int y, int z) {
            return y > 0 && !blocks.contains(new Cell(x, y, z));
        }

        @Override
        public boolean floor(int x, int y, int z) {
            return y <= 0 || blocks.contains(new Cell(x, y, z));
        }

        @Override
        public boolean water(int x, int y, int z) {
            return false;
        }

        @Override
        public boolean climbable(int x, int y, int z) {
            return ladders.contains(new Cell(x, y, z));
        }
    };

    private PathFinder.Path walk(Cell start, Cell end) {
        return PathFinder.find(terrain, start, end::equals, end, 5000);
    }

    @Test
    void walksAroundAWallInsteadOfThroughIt() {
        for (int z = -3; z <= 3; z++) {
            blocks.add(new Cell(2, 1, z));
            blocks.add(new Cell(2, 2, z));
        }
        PathFinder.Path path = walk(new Cell(0, 1, 0), new Cell(4, 1, 0));
        assertTrue(path.reached());
        assertTrue(path.cells().stream().noneMatch(blocks::contains));
        assertTrue(path.cells().stream().anyMatch(cell -> Math.abs(cell.z()) > 3));
    }

    @Test
    void climbsALadderUpAndDown() {
        for (int y = 1; y <= 6; y++) {
            blocks.add(new Cell(2, y, 0));
            ladders.add(new Cell(1, y, 0));
        }
        PathFinder.Path up = walk(new Cell(0, 1, 0), new Cell(2, 7, 0));
        assertTrue(up.reached());
        assertTrue(up.cells().contains(new Cell(1, 4, 0)));
        assertTrue(walk(new Cell(2, 7, 0), new Cell(0, 1, 0)).reached());
    }

    @Test
    void climbsOneBlockSteps() {
        blocks.add(new Cell(1, 1, 0));
        blocks.add(new Cell(2, 1, 0));
        blocks.add(new Cell(2, 2, 0));
        PathFinder.Path path = walk(new Cell(0, 1, 0), new Cell(2, 3, 0));
        assertTrue(path.reached());
        assertEquals(new Cell(2, 3, 0), path.cells().getLast());
    }

    @Test
    void reportsAnUnreachableTargetAndStopsClose() {
        for (int x = 3; x <= 5; x++) {
            for (int z = -1; z <= 1; z++) {
                if (x != 4 || z != 0) {
                    for (int y = 1; y <= 3; y++) {
                        blocks.add(new Cell(x, y, z));
                    }
                }
            }
        }
        PathFinder.Path path = walk(new Cell(0, 1, 0), new Cell(4, 1, 0));
        assertFalse(path.reached());
        assertTrue(path.cells().getLast().distance(new Cell(4, 1, 0)) <= 2.5);
    }
}
