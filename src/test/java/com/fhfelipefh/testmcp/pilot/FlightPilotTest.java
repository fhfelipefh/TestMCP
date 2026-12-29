package com.fhfelipefh.testmcp.pilot;

import org.junit.jupiter.api.Test;

import java.util.Random;
import java.util.function.IntPredicate;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

class FlightPilotTest {

    private interface World {
        int height(int x, int z);
    }

    private static Airspace air(World world) {
        return new Airspace() {
            @Override
            public boolean solid(int x, int y, int z) {
                return y < world.height(x, z);
            }

            @Override
            public int surface(int x, int z) {
                return world.height(x, z);
            }

            @Override
            public boolean landable(int x, int z) {
                return world.height(x, z) == 0 || world.height(x, z) > 30;
            }
        };
    }

    @Test
    void crossesFlatGroundAndLands() {
        fly(air((x, z) -> 0), 200, 0);
    }

    @Test
    void climbsOverAWideWall() {
        fly(air((x, z) -> x >= 80 && x < 84 ? 50 : 0), 220, 0);
    }

    @Test
    void crossesAMountain() {
        fly(air((x, z) -> Math.max(0, 90 - 2 * Math.abs(x - 150))), 300, 0);
    }

    @Test
    void weavesThroughTallPillars() {
        fly(air((x, z) -> x > 30 && x < 260 && pillar(x, z) ? 120 : 0), 300, 0);
    }

    @Test
    void reachesATargetBehindItAndToTheSide() {
        fly(air((x, z) -> 0), -150, 90);
    }

    @Test
    void landsOnTheShoreWhenTheTargetIsInALake() {
        Airspace ground = air((x, z) -> 0);
        Airspace lake = new Airspace() {
            @Override
            public boolean solid(int x, int y, int z) {
                return ground.solid(x, y, z);
            }

            @Override
            public int surface(int x, int z) {
                return 0;
            }

            @Override
            public boolean landable(int x, int z) {
                return Math.hypot(x - 200, z) > 22;
            }
        };
        FlightPilot pilot = new FlightPilot(200, 0, 0, 1.2);
        fly(pilot, lake, 200, 0);
    }

    @Test
    void crossesTheVoidBetweenIslands() {
        fly(islands(x -> x < 40 || x > 260), 300, 0);
    }

    @Test
    void turnsBackWhenThereIsOnlyVoidAtTheTarget() {
        FlightPilot pilot = new FlightPilot(300, 0, -1000, 1.2);
        fly(pilot, islands(x -> Math.abs(x) < 40), 0, 0);
        assertTrue(pilot.diverted());
    }

    @Test
    void comesDownNearbyWhenItCannotKeepFlying() {
        Airspace air = air((x, z) -> 0);
        FlightPilot pilot = new FlightPilot(2000, 0, 0, 1.2);
        pilot.comeDown(new Flight(0.5, 30, 0.5, 0.4, 0, 0), air);
        assertTrue(pilot.landing());
    }

    @Test
    void levelsOutInsteadOfFallingWithTheNoseUp() {
        Airspace shaft = air((x, z) -> x == 0 && z == 0 ? 0 : 200);
        FlightPilot pilot = new FlightPilot(100, 0, 0, 1.2);
        Heading heading = pilot.steer(new Flight(0.5, 30, 0.5, 0, -1, 0), shaft);
        assertTrue(heading.pitch() > -58, "still nose up while falling: " + heading.pitch());
    }

    private static Airspace islands(IntPredicate ground) {
        return new Airspace() {
            @Override
            public boolean solid(int x, int y, int z) {
                return ground.test(x) && y < 0;
            }

            @Override
            public int surface(int x, int z) {
                return ground.test(x) ? 0 : bottom();
            }

            @Override
            public boolean landable(int x, int z) {
                return ground.test(x);
            }

            @Override
            public int bottom() {
                return -1000;
            }
        };
    }

    @Test
    void landsWithoutHarmNearAForestTarget() {
        for (int seed = 0; seed < 12; seed++) {
            fly(air(forest(seed)), 160 + seed * 9, seed * 17 - 90);
        }
    }

    private static World forest(int seed) {
        return (x, z) -> {
            int column = Math.floorDiv(x, 7);
            int lane = Math.floorDiv(z, 7);
            Random random = new Random(seed * 7919L + column * 341873128712L + lane * 132897987541L);
            boolean clearing = Math.floorMod(Math.floorDiv(x, 28) * 3 + Math.floorDiv(z, 28), 4) == 0;
            boolean crown = Math.floorMod(x, 7) < 4 && Math.floorMod(z, 7) < 4;
            return !clearing && crown && random.nextInt(5) > 0 ? 6 + random.nextInt(4) : 0;
        };
    }

    private static boolean pillar(int x, int z) {
        int column = Math.floorDiv(x, 26);
        int lane = Math.floorDiv(z + 7, 20);
        Random random = new Random(column * 341873128712L + lane * 132897987541L);
        int localX = Math.floorMod(x, 26);
        int localZ = Math.floorMod(z + 7, 20);
        int offset = 3 + random.nextInt(5);
        return localX < 4 && localZ >= offset && localZ < offset + 5;
    }

    private static void fly(Airspace air, double targetX, double targetZ) {
        fly(new FlightPilot(targetX, targetZ, 0, 1.2), air, targetX, targetZ);
    }

    private static void fly(FlightPilot pilot, Airspace air, double targetX, double targetZ) {
        double[] position = {0.5, 3, 0.5};
        double[] velocity = {0.4, 0.3, 0};
        int rocket = 0;
        for (int tick = 0; tick < 2500; tick++) {
            Heading heading = pilot.steer(new Flight(position[0], position[1], position[2], velocity[0],
                    velocity[1], velocity[2]), air);
            rocket = heading.boost() ? 25 : rocket - 1;
            glide(velocity, heading, rocket > 0);
            for (int axis = 0; axis < 3; axis++) {
                position[axis] += velocity[axis];
            }
            int x = (int) Math.floor(position[0]);
            int z = (int) Math.floor(position[2]);
            assertTrue(position[1] > -20, "fell into the void at " + x + " " + z);
            if (position[1] < air.surface(x, z)) {
                double off = Math.hypot(position[0] - targetX, position[2] - targetZ);
                double impact = Math.hypot(velocity[0], velocity[2]);
                assertTrue(pilot.landing() && off < 45 && (air.surface(x, z) > 0 || air.landable(x, z)), "hit something at " + x + " " + (int) position[1] + " " + z);
                assertTrue(velocity[1] > -0.8 && impact < 0.6, "landed too hard " + velocity[1] + " " + impact);
                return;
            }
        }
        fail("never landed, at " + (int) position[0] + " " + (int) position[1] + " " + (int) position[2]);
    }

    private static void glide(double[] velocity, Heading heading, boolean rocket) {
        double yaw = Math.toRadians(heading.yaw());
        double pitch = Math.toRadians(heading.pitch());
        double lookX = -Math.sin(yaw) * Math.cos(pitch);
        double lookY = -Math.sin(pitch);
        double lookZ = Math.cos(yaw) * Math.cos(pitch);
        double level = Math.hypot(lookX, lookZ);
        double speed = Math.hypot(velocity[0], velocity[2]);
        double lift = Math.pow(Math.cos(pitch), 2);
        velocity[1] += 0.08 * (-1 + lift * 0.75);
        if (velocity[1] < 0) {
            double convert = velocity[1] * -0.1 * lift;
            velocity[0] += lookX * convert / level;
            velocity[1] += convert;
            velocity[2] += lookZ * convert / level;
        }
        if (pitch < 0) {
            double convert = speed * -Math.sin(pitch) * 0.04;
            velocity[0] -= lookX * convert / level;
            velocity[1] += convert * 3.2;
            velocity[2] -= lookZ * convert / level;
        }
        velocity[0] += (lookX / level * speed - velocity[0]) * 0.1;
        velocity[2] += (lookZ / level * speed - velocity[2]) * 0.1;
        velocity[0] *= 0.99;
        velocity[1] *= 0.98;
        velocity[2] *= 0.99;
        if (rocket) {
            double[] look = {lookX, lookY, lookZ};
            for (int axis = 0; axis < 3; axis++) {
                velocity[axis] += look[axis] * 0.1 + (look[axis] * 1.5 - velocity[axis]) * 0.5;
            }
        }
    }
}
