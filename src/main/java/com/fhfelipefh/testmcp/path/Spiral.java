package com.fhfelipefh.testmcp.path;

import java.util.ArrayList;
import java.util.List;

public final class Spiral {

    private Spiral() {
    }

    public static List<Cell> waypoints(Cell start, int step, int radius) {
        List<Cell> waypoints = new ArrayList<>();
        int rings = radius / step;
        for (int ring = 1; ring <= rings; ring++) {
            for (int along = 1 - ring; along <= ring; along++) {
                waypoints.add(start.offset(ring * step, 0, along * step));
            }
            for (int along = ring - 1; along >= -ring; along--) {
                waypoints.add(start.offset(along * step, 0, ring * step));
            }
            for (int along = ring - 1; along >= -ring; along--) {
                waypoints.add(start.offset(-ring * step, 0, along * step));
            }
            for (int along = 1 - ring; along <= ring; along++) {
                waypoints.add(start.offset(along * step, 0, -ring * step));
            }
        }
        return waypoints;
    }
}
