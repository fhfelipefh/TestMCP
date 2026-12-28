package com.fhfelipefh.testmcp.pilot;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

public final class SkyRoute {

    private static final int STEP = 4;
    private static final int EXPANSIONS = 20000;
    private static final int REACHED = 8;

    public record Point(int x, int y, int z) {
    }

    private record Node(Point point, double cost, double score) {
    }

    private SkyRoute() {
    }

    public static List<Point> plan(Airspace air, Point start, double goalX, double goalZ) {
        PriorityQueue<Node> open = new PriorityQueue<>(Comparator.comparingDouble(Node::score));
        Map<Point, Double> costs = new HashMap<>();
        Map<Point, Point> parents = new HashMap<>();
        Map<Point, Boolean> roomy = new HashMap<>();
        open.add(new Node(start, 0, remaining(start, goalX, goalZ)));
        costs.put(start, 0.0);
        Point closest = start;
        for (int expanded = 0; !open.isEmpty() && expanded < EXPANSIONS; expanded++) {
            Node node = open.poll();
            Point point = node.point();
            if (node.cost() > costs.get(point)) {
                continue;
            }
            if (remaining(point, goalX, goalZ) < remaining(closest, goalX, goalZ)) {
                closest = point;
            }
            if (remaining(closest, goalX, goalZ) < REACHED) {
                break;
            }
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (dx == 0 && dz == 0) {
                            continue;
                        }
                        Point next = new Point(point.x() + dx * STEP, point.y() + dy * STEP,
                                point.z() + dz * STEP);
                        if (!roomy.computeIfAbsent(next, cell -> roomy(air, cell))) {
                            continue;
                        }
                        double cost = node.cost() + STEP * Math.hypot(dx, dz) + Math.max(0, dy) * STEP * 1.5
                                + Math.max(0, -dy);
                        if (cost < costs.getOrDefault(next, Double.MAX_VALUE)) {
                            costs.put(next, cost);
                            parents.put(next, point);
                            open.add(new Node(next, cost, cost + remaining(next, goalX, goalZ) * 1.2));
                        }
                    }
                }
            }
        }
        List<Point> route = new ArrayList<>();
        for (Point point = closest; point != null && !point.equals(start); point = parents.get(point)) {
            route.add(point);
        }
        Collections.reverse(route);
        return route;
    }

    private static boolean roomy(Airspace air, Point point) {
        for (int dx = -2; dx <= 2; dx += 2) {
            for (int dz = -2; dz <= 2; dz += 2) {
                for (int dy = -2; dy <= 2; dy += 2) {
                    if (air.solid(point.x() + dx, point.y() + dy, point.z() + dz)) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    private static double remaining(Point point, double goalX, double goalZ) {
        return Math.hypot(goalX - point.x(), goalZ - point.z());
    }
}
