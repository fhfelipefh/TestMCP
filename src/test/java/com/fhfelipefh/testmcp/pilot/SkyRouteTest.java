package com.fhfelipefh.testmcp.pilot;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

class SkyRouteTest {

    private static final Airspace CAVERN = new Airspace() {
        @Override
        public boolean solid(int x, int y, int z) {
            boolean shell = y < 0 || y > 40;
            boolean wall = x >= 30 && x <= 34;
            boolean hole = z >= 16 && z <= 32 && y >= 10 && y <= 26;
            return shell || wall && !hole;
        }

        @Override
        public int surface(int x, int z) {
            return 0;
        }

        @Override
        public boolean landable(int x, int z) {
            return true;
        }
    };

    @Test
    void findsTheHoleInAWall() {
        List<SkyRoute.Point> route = SkyRoute.plan(CAVERN, new SkyRoute.Point(0, 18, 0), 60, 0);
        assertTrue(Math.hypot(route.getLast().x() - 60, route.getLast().z()) < 8);
        assertTrue(route.stream().noneMatch(point -> CAVERN.solid(point.x(), point.y(), point.z())));
    }

    @Test
    void stopsShortWhenThereIsNoWayThrough() {
        Airspace closed = new Airspace() {
            @Override
            public boolean solid(int x, int y, int z) {
                return y < 0 || y > 40 || x >= 30 && x <= 34;
            }

            @Override
            public int surface(int x, int z) {
                return 0;
            }

            @Override
            public boolean landable(int x, int z) {
                return true;
            }
        };
        List<SkyRoute.Point> route = SkyRoute.plan(closed, new SkyRoute.Point(0, 18, 0), 60, 0);
        assertTrue(route.stream().allMatch(point -> point.x() < 30));
    }
}
