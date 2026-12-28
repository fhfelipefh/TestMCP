package com.fhfelipefh.testmcp.pilot;

import com.fhfelipefh.testmcp.path.Cell;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class LaunchShaft {

    public enum Rock {
        OPEN,
        NATURAL,
        KEPT,
        FLOWING
    }

    @FunctionalInterface
    public interface Ceiling {

        Rock at(int x, int y, int z);
    }

    private static final int[][] AROUND = {{0, 1, 0}, {1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}};
    private static final int HEAD = 2;

    private LaunchShaft() {
    }

    public static Optional<List<Cell>> plan(Ceiling ceiling, Cell feet, int width, int reach, int sky) {
        List<Cell> blocks = new ArrayList<>();
        for (int up = HEAD; up < sky; up++) {
            for (int dx = -width; dx <= width; dx++) {
                for (int dz = -width; dz <= width; dz++) {
                    Cell cell = new Cell(feet.x() + dx, feet.y() + up, feet.z() + dz);
                    Rock rock = ceiling.at(cell.x(), cell.y(), cell.z());
                    if (rock == Rock.OPEN) {
                        continue;
                    }
                    if (rock != Rock.NATURAL || up > reach || floods(ceiling, cell)) {
                        return Optional.empty();
                    }
                    blocks.add(cell);
                }
            }
        }
        return Optional.of(blocks);
    }

    private static boolean floods(Ceiling ceiling, Cell cell) {
        for (int[] side : AROUND) {
            if (ceiling.at(cell.x() + side[0], cell.y() + side[1], cell.z() + side[2]) == Rock.FLOWING) {
                return true;
            }
        }
        return false;
    }
}
