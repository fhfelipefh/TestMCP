package com.fhfelipefh.testmcp.path;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.function.Predicate;

public final class PathFinder {

    public static final int DEFAULT_NODES = 20000;
    private static final int MAX_DROP = 3;
    private static final int[][] STRAIGHT = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
    private static final int[][] DIAGONAL = {{1, 1}, {1, -1}, {-1, 1}, {-1, -1}};

    public record Path(List<Cell> cells, boolean reached) {
    }

    private record Node(Cell cell, double cost, double score) {
    }

    private record Step(Cell cell, double cost) {
    }

    private PathFinder() {
    }

    public static Path find(Terrain terrain, Cell start, Predicate<Cell> goal, Cell aim, int maxNodes) {
        PriorityQueue<Node> frontier = new PriorityQueue<>((a, b) -> Double.compare(a.score(), b.score()));
        Map<Cell, Double> costs = new HashMap<>();
        Map<Cell, Cell> previous = new HashMap<>();
        costs.put(start, 0.0);
        frontier.add(new Node(start, 0.0, start.distance(aim)));
        Cell closest = start;
        int visited = 0;
        while (!frontier.isEmpty() && visited++ < maxNodes) {
            Node node = frontier.poll();
            Cell cell = node.cell();
            if (goal.test(cell)) {
                return new Path(trace(previous, cell), true);
            }
            if (node.cost() > costs.get(cell)) {
                continue;
            }
            if (cell.distance(aim) < closest.distance(aim)) {
                closest = cell;
            }
            for (Step step : neighbours(terrain, cell)) {
                double cost = node.cost() + step.cost();
                Double known = costs.get(step.cell());
                if (known == null || cost < known) {
                    costs.put(step.cell(), cost);
                    previous.put(step.cell(), cell);
                    frontier.add(new Node(step.cell(), cost, cost + step.cell().distance(aim)));
                }
            }
        }
        return new Path(trace(previous, closest), false);
    }

    public static boolean standable(Terrain terrain, Cell cell) {
        return passable(terrain, cell)
                && (terrain.floor(cell.x(), cell.y() - 1, cell.z()) || terrain.water(cell.x(), cell.y(), cell.z())
                || terrain.climbable(cell.x(), cell.y(), cell.z())
                || terrain.climbable(cell.x(), cell.y() - 1, cell.z()));
    }

    private static boolean passable(Terrain terrain, Cell cell) {
        return terrain.open(cell.x(), cell.y(), cell.z()) && terrain.open(cell.x(), cell.y() + 1, cell.z());
    }

    private static List<Step> neighbours(Terrain terrain, Cell cell) {
        List<Step> steps = new ArrayList<>();
        for (int[] direction : STRAIGHT) {
            Cell level = cell.offset(direction[0], 0, direction[1]);
            if (standable(terrain, level)) {
                steps.add(new Step(level, terrain.water(level.x(), level.y(), level.z()) ? 2.0 : 1.0));
                continue;
            }
            Cell up = level.offset(0, 1, 0);
            if (terrain.open(cell.x(), cell.y() + 2, cell.z()) && standable(terrain, up)) {
                steps.add(new Step(up, 1.8));
                continue;
            }
            if (passable(terrain, level)) {
                for (int drop = 1; drop <= MAX_DROP; drop++) {
                    Cell down = level.offset(0, -drop, 0);
                    if (!terrain.open(down.x(), down.y(), down.z())) {
                        break;
                    }
                    if (standable(terrain, down)) {
                        steps.add(new Step(down, 1.0 + drop * 0.6));
                        break;
                    }
                }
            }
        }
        for (int[] direction : DIAGONAL) {
            Cell target = cell.offset(direction[0], 0, direction[1]);
            if (standable(terrain, target) && passable(terrain, cell.offset(direction[0], 0, 0))
                    && passable(terrain, cell.offset(0, 0, direction[1]))) {
                steps.add(new Step(target, 1.414));
            }
        }
        Cell above = cell.offset(0, 1, 0);
        Cell below = cell.offset(0, -1, 0);
        if (terrain.water(cell.x(), cell.y(), cell.z()) && passable(terrain, above)) {
            steps.add(new Step(above, 2.0));
        }
        if (terrain.water(below.x(), below.y(), below.z())) {
            steps.add(new Step(below, 2.0));
        }
        if (terrain.climbable(cell.x(), cell.y(), cell.z()) && passable(terrain, above)) {
            steps.add(new Step(above, 1.5));
        }
        if (terrain.climbable(below.x(), below.y(), below.z()) && passable(terrain, below)) {
            steps.add(new Step(below, 1.5));
        }
        return steps;
    }

    private static List<Cell> trace(Map<Cell, Cell> previous, Cell end) {
        List<Cell> cells = new ArrayList<>();
        for (Cell cell = end; cell != null; cell = previous.get(cell)) {
            cells.add(cell);
        }
        Collections.reverse(cells);
        return cells;
    }
}
