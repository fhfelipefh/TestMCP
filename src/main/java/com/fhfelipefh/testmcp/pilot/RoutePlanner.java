package com.fhfelipefh.testmcp.pilot;

import com.fhfelipefh.testmcp.path.Cell;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.PriorityQueue;
import java.util.Set;

public final class RoutePlanner {

    private static final int EXPANSIONS = 12000;

    private RoutePlanner() {
    }

    private record Node(Cell cell, double cost, double score) {
    }

    public static List<Cell> plan(Ground ground, Cell start, int goalX, int goalZ, int radius, Set<Cell> avoided) {
        PriorityQueue<Node> open = new PriorityQueue<>(Comparator.comparingDouble(Node::score));
        Map<Cell, Double> costs = new HashMap<>();
        Map<Cell, Cell> parents = new HashMap<>();
        open.add(new Node(start, 0, remaining(start, goalX, goalZ)));
        costs.put(start, 0.0);
        Cell closest = start;
        for (int expanded = 0; !open.isEmpty() && expanded < EXPANSIONS; expanded++) {
            Node node = open.poll();
            Cell cell = node.cell();
            if (node.cost() > costs.get(cell)) {
                continue;
            }
            if (remaining(cell, goalX, goalZ) < remaining(closest, goalX, goalZ)) {
                closest = cell;
            }
            if (cell.x() == goalX && cell.z() == goalZ) {
                break;
            }
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    Cell next = step(ground, start, cell, dx, dz, radius);
                    if (next == null || avoided.contains(next)) {
                        continue;
                    }
                    double cost = node.cost() + Math.hypot(dx, dz) + Math.abs(next.y() - cell.y()) * 0.5
                            + crowding(ground, next) + ground.toll(next.x(), next.y(), next.z());
                    if (cost < costs.getOrDefault(next, Double.MAX_VALUE)) {
                        costs.put(next, cost);
                        parents.put(next, cell);
                        open.add(new Node(next, cost, cost + remaining(next, goalX, goalZ)));
                    }
                }
            }
        }
        List<Cell> route = new ArrayList<>();
        for (Cell cell = closest; cell != null && !cell.equals(start); cell = parents.get(cell)) {
            route.add(cell);
        }
        Collections.reverse(route);
        return route;
    }

    private static Cell step(Ground ground, Cell start, Cell from, int dx, int dz, int radius) {
        int x = from.x() + dx;
        int z = from.z() + dz;
        if (dx == 0 && dz == 0 || Math.abs(x - start.x()) > radius || Math.abs(z - start.z()) > radius) {
            return null;
        }
        OptionalInt height = ground.standing(x, z, from.y());
        if (height.isEmpty()) {
            return null;
        }
        int y = height.getAsInt();
        if (dx != 0 && dz != 0 && (ground.standing(from.x() + dx, from.z(), from.y()).isEmpty()
                || ground.standing(from.x(), from.z() + dz, from.y()).isEmpty())) {
            return null;
        }
        if (blocked(ground, x - 1, z, y) && blocked(ground, x + 1, z, y)
                || blocked(ground, x, z - 1, y) && blocked(ground, x, z + 1, y)) {
            return null;
        }
        return new Cell(x, y, z);
    }

    private static double crowding(Ground ground, Cell cell) {
        double penalty = 0;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (blocked(ground, cell.x() + dx, cell.z() + dz, cell.y())) {
                    penalty += 0.6;
                }
            }
        }
        return penalty;
    }

    private static boolean blocked(Ground ground, int x, int z, int near) {
        return ground.standing(x, z, near).isEmpty();
    }

    private static double remaining(Cell cell, int goalX, int goalZ) {
        return Math.hypot(goalX - cell.x(), goalZ - cell.z());
    }
}
