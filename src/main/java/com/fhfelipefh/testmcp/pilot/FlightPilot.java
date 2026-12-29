package com.fhfelipefh.testmcp.pilot;

import java.util.List;

public final class FlightPilot {

    private static final double[] YAWS = {0, 12, -12, 25, -25, 40, -40, 60, -60, 85, -85, 115, -115, 150, -150, 180};
    private static final double LANDING_RANGE = 48;
    private static final double LOOK_AHEAD_GROUND = 72;
    private static final double STEP = 0.75;
    private static final int LANDING_PATIENCE = 300;
    private static final int HOVER_LIMIT = 600;
    private static final double APPROACH_SPEED = 0.7;
    private static final int BOOST_INTERVAL = 24;
    private static final int SPOT_RADIUS = 56;
    private static final int SURROUNDINGS = 9;
    private static final double BLIND_CLIMB = 10;
    private static final int REROUTE = 60;
    private static final double LEAD = 14;
    private static final double SLOW = 0.45;
    private static final double BOOST_RUN = 12;
    private static final double[] LAUNCH_YAWS = {0, 30, -30, 60, -60, 90, -90, 120, -120, 150, -150, 180};
    private static final float STRAIGHT_UP = -88;
    private static final double FALLING = -0.6;
    private static final float STALL_PITCH = -58;
    private static final float GLIDE_PITCH = -5;

    private double targetX;
    private double targetZ;
    private final double minimumAltitude;
    private final double margin;
    private double turned;
    private int sinceBoost = BOOST_INTERVAL;
    private boolean landing;
    private int landingTicks;
    private int hovered;
    private double spotX;
    private double spotZ;
    private int spotY;
    private double cruising = Double.NaN;
    private double refugeX = Double.NaN;
    private double refugeZ;
    private boolean diverted;
    private List<SkyRoute.Point> route = List.of();
    private int sinceRoute = REROUTE;

    public FlightPilot(double targetX, double targetZ, double minimumAltitude, double margin) {
        this.targetX = targetX;
        this.targetZ = targetZ;
        this.minimumAltitude = minimumAltitude;
        this.margin = margin;
    }

    public boolean landing() {
        return landing;
    }

    public boolean diverted() {
        return diverted;
    }

    public double refugeDistance(Flight flight) {
        return Double.isNaN(refugeX) ? 0 : Math.hypot(refugeX - flight.x(), refugeZ - flight.z());
    }

    public void divert() {
        if (diverted || Double.isNaN(refugeX)) {
            return;
        }
        diverted = true;
        landing = false;
        targetX = refugeX;
        targetZ = refugeZ;
    }

    public void abandon(Flight flight) {
        if (!diverted && !Double.isNaN(refugeX)) {
            divert();
            return;
        }
        diverted = true;
        landing = false;
        targetX = flight.x();
        targetZ = flight.z();
    }

    public void comeDown(Flight flight, Airspace air) {
        hovered = 0;
        for (int radius = 0; radius <= SPOT_RADIUS; radius++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    int x = floor(flight.x()) + dx;
                    int z = floor(flight.z()) + dz;
                    if (Math.max(Math.abs(dx), Math.abs(dz)) == radius && flat(air, x, z)) {
                        targetX = x + 0.5;
                        targetZ = z + 0.5;
                        settle(air, x, z);
                        return;
                    }
                }
            }
        }
    }

    public Heading steer(Flight flight, Airspace air) {
        sinceBoost++;
        if (Double.isNaN(refugeX) || !diverted && flat(air, floor(flight.x()), floor(flight.z()))) {
            refugeX = flight.x();
            refugeZ = flight.z();
        }
        double distance = Math.hypot(targetX - flight.x(), targetZ - flight.z());
        if (!landing && distance < LANDING_RANGE) {
            chooseSpot(flight, air);
        }
        if (landing && ++hovered > HOVER_LIMIT) {
            comeDown(flight, air);
        }
        Heading heading;
        if (landing) {
            heading = land(flight, air);
        } else {
            heading = air.roofed() ? thread(flight, air, targetX, targetZ) : cruise(flight, air);
        }
        return recover(flight, room(flight, air, heading));
    }

    private Heading room(Flight flight, Airspace air, Heading heading) {
        if (heading.boost() && runway(air, flight, heading) < BOOST_RUN) {
            return new Heading(heading.yaw(), heading.pitch(), false);
        }
        return heading;
    }

    private static Heading recover(Flight flight, Heading heading) {
        if (flight.vy() > FALLING || heading.pitch() > STALL_PITCH || heading.boost()) {
            return heading;
        }
        return new Heading(heading.yaw(), GLIDE_PITCH, false);
    }

    private Heading cruise(Flight flight, Airspace air) {
        double bearing = bearing(flight, targetX, targetZ);
        double altitude = altitude(flight, air, bearing);
        double pitch = Math.clamp((flight.y() - altitude) * 2.5, -45, 12);
        Heading heading = avoid(flight, air, bearing, pitch);
        boolean low = flight.y() < altitude - 4;
        return boosted(flight, heading, low || heading.pitch() < -20 || flight.speed() < 0.6);
    }

    private static boolean overLava(Flight flight, Airspace air) {
        for (int ahead = 0; ahead <= 8; ahead += 4) {
            int x = floor(flight.x() + flight.vx() * ahead);
            int z = floor(flight.z() + flight.vz() * ahead);
            if (!air.landable(x, z) && flight.y() + flight.vy() * ahead - air.surface(x, z) < 5) {
                return true;
            }
        }
        return false;
    }

    private Heading thread(Flight flight, Airspace air, double goalX, double goalZ) {
        if (++sinceRoute >= REROUTE || route.isEmpty()) {
            sinceRoute = 0;
            route = SkyRoute.plan(air, new SkyRoute.Point(floor(flight.x()), floor(flight.y()), floor(flight.z())),
                    goalX, goalZ);
        }
        if (route.isEmpty()) {
            return cruise(flight, air);
        }
        SkyRoute.Point next = waypoint(flight, air);
        double x = next.x() + 0.5;
        double z = next.z() + 0.5;
        double rise = next.y() + 0.5 - flight.y();
        double pitch = Math.clamp(-Math.toDegrees(Math.atan2(rise, Math.hypot(x - flight.x(), z - flight.z()))) - 4,
                -45, 30);
        Heading heading = avoid(flight, air, bearing(flight, x, z), pitch);
        boolean climbing = rise > 3 && flight.speed() < 0.8;
        return boosted(flight, heading, flight.speed() < SLOW || climbing);
    }

    private SkyRoute.Point waypoint(Flight flight, Airspace air) {
        int nearest = 0;
        for (int index = 1; index < route.size(); index++) {
            if (distance(flight, route.get(index)) < distance(flight, route.get(nearest))) {
                nearest = index;
            }
        }
        SkyRoute.Point chosen = route.get(Math.min(nearest + 1, route.size() - 1));
        for (int index = nearest + 1; index < route.size(); index++) {
            SkyRoute.Point point = route.get(index);
            double away = distance(flight, point);
            if (away > LEAD * 1.5 || clearance(air, flight, point.x() + 0.5 - flight.x(),
                    point.y() + 0.5 - flight.y(), point.z() + 0.5 - flight.z(), away) < away) {
                break;
            }
            chosen = point;
        }
        return chosen;
    }

    private static double distance(Flight flight, SkyRoute.Point point) {
        double dx = point.x() + 0.5 - flight.x();
        double dy = point.y() + 0.5 - flight.y();
        double dz = point.z() + 0.5 - flight.z();
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    private Heading land(Flight flight, Airspace air) {
        double away = Math.hypot(spotX - flight.x(), spotZ - flight.z());
        double height = flight.y() - spotY;
        double bearing = bearing(flight, spotX, spotZ);
        if (air.roofed() && away > 2 && overLava(flight, air)) {
            Heading up = avoid(flight, air, bearing, -30);
            return boosted(flight, up, flight.speed() < 0.35);
        }
        double pitch;
        boolean climb = false;
        if (away > 14) {
            double altitude = spotY + Math.clamp(away * 0.3, 6, 24);
            pitch = Math.clamp((flight.y() - altitude) * 2.0, -30, 25);
            climb = flight.y() < altitude - 6;
        } else {
            bearing += away < 3 ? 80 : 45;
            pitch = height > 8 ? 30 : height > 3 ? 12 : -12;
        }
        if (height < 7 && away > 3 && !air.landable(floor(flight.x()), floor(flight.z()))) {
            bearing = bearing(flight, spotX, spotZ);
            pitch = -15;
            climb = true;
        }
        if (away < 28 && height > 2 && flight.speed() > APPROACH_SPEED) {
            pitch = Math.min(pitch, -20);
            climb = false;
        }
        Heading heading = height < 3 && away <= 4 ? new Heading((float) bearing, (float) pitch, false)
                : avoid(flight, air, bearing, pitch);
        boolean powered = climb && away > 14 && landingTicks++ < LANDING_PATIENCE;
        return boosted(flight, heading, powered && flight.speed() < 0.9);
    }

    public Heading launch(Flight flight, Airspace air, float pitch) {
        double wanted = bearing(flight, targetX, targetZ);
        for (double turn : LAUNCH_YAWS) {
            Heading heading = new Heading((float) (wanted + turn), pitch, true);
            if (runway(air, flight, heading) >= BOOST_RUN) {
                return heading;
            }
        }
        return new Heading((float) wanted, STRAIGHT_UP, column(air, flight) >= BOOST_RUN);
    }

    private double runway(Airspace air, Flight flight, Heading heading) {
        double yaw = Math.toRadians(heading.yaw());
        double pitch = Math.toRadians(heading.pitch());
        double flat = Math.cos(pitch);
        return clearance(air, flight, -Math.sin(yaw) * flat, -Math.sin(pitch), Math.cos(yaw) * flat, BOOST_RUN);
    }

    private static double column(Airspace air, Flight flight) {
        for (int up = 2; up <= BOOST_RUN; up++) {
            if (solid(air, flight.x(), flight.y() + up, flight.z())) {
                return up - 2;
            }
        }
        return BOOST_RUN;
    }

    private Heading boosted(Flight flight, Heading heading, boolean wanted) {
        if (!wanted || sinceBoost < BOOST_INTERVAL || heading.pitch() > 10 && flight.speed() > 0.3) {
            return heading;
        }
        sinceBoost = 0;
        return new Heading(heading.yaw(), heading.pitch(), true);
    }

    private double altitude(Flight flight, Airspace air, double bearing) {
        int below = air.surface(floor(flight.x()), floor(flight.z()));
        double highest = below > air.bottom() ? below : Double.NEGATIVE_INFINITY;
        double limit = Math.min(LOOK_AHEAD_GROUND, Math.hypot(targetX - flight.x(), targetZ - flight.z()));
        for (double ahead = 4; ahead <= limit; ahead += 4) {
            double x = flight.x() - Math.sin(Math.toRadians(bearing)) * ahead;
            double z = flight.z() + Math.cos(Math.toRadians(bearing)) * ahead;
            int surface = air.surface(floor(x), floor(z));
            if (surface > air.bottom() && surface < flight.y() + 40) {
                highest = Math.max(highest, surface);
            }
        }
        if (highest > Double.NEGATIVE_INFINITY) {
            cruising = highest + air.clearance();
        } else if (Double.isNaN(cruising)) {
            cruising = flight.y() + BLIND_CLIMB;
        }
        return Math.max(minimumAltitude, cruising);
    }

    private Heading avoid(Flight flight, Airspace air, double bearing, double pitch) {
        double look = Math.clamp(Math.hypot(flight.vx(), flight.vz()) * 30, 20, 48);
        double[] pitches = {pitch, pitch - 20, -40, -58, -75, Math.min(pitch + 18, 30)};
        boolean drifting = flight.speed() > 0.3 && clearance(air, flight, flight.vx(), flight.vy(), flight.vz(),
                flight.speed() * 14) < flight.speed() * 14;
        double best = Double.MAX_VALUE;
        double bestTurn = 0;
        double bestPitch = -75;
        for (double turn : YAWS) {
            for (double candidate : pitches) {
                double yawRadians = Math.toRadians(bearing + turn);
                double pitchRadians = Math.toRadians(candidate);
                double flat = Math.cos(pitchRadians);
                double free = clearance(air, flight, -Math.sin(yawRadians) * flat, -Math.sin(pitchRadians),
                        Math.cos(yawRadians) * flat, look);
                double cost = Math.abs(turn) * 0.9 + Math.abs(candidate - pitch) * 1.1
                        + Math.abs(turn - turned) * 0.35;
                if (drifting && candidate > pitch) {
                    cost += 40;
                }
                if (free < look) {
                    cost += 400 + (look - free) * 30;
                }
                if (cost < best) {
                    best = cost;
                    bestTurn = turn;
                    bestPitch = candidate;
                }
            }
        }
        turned = bestTurn;
        return new Heading((float) (bearing + bestTurn), (float) bestPitch, false);
    }

    private double clearance(Airspace air, Flight flight, double dx, double dy, double dz, double limit) {
        double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
        double ux = dx / length;
        double uy = dy / length;
        double uz = dz / length;
        double flat = Math.hypot(ux, uz);
        double sideX = flat < 0.001 ? margin : -uz / flat * margin;
        double sideZ = flat < 0.001 ? 0 : ux / flat * margin;
        for (double along = 1; along <= limit; along += STEP) {
            double x = flight.x() + ux * along;
            double y = flight.y() + 0.3 + uy * along;
            double z = flight.z() + uz * along;
            double wide = Math.min(1.0, along / 6);
            if (solid(air, x, y, z) || solid(air, x + sideX * wide, y, z + sideZ * wide)
                    || solid(air, x - sideX * wide, y, z - sideZ * wide) || solid(air, x, y + margin * wide, z)
                    || solid(air, x, y - margin * wide, z)) {
                return along;
            }
        }
        return limit;
    }

    private void chooseSpot(Flight flight, Airspace air) {
        int centerX = floor(targetX);
        int centerZ = floor(targetZ);
        int chosenX = centerX;
        int chosenZ = centerZ;
        double best = Double.MAX_VALUE;
        for (int radius = 0; radius <= SPOT_RADIUS && radius < best; radius++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != radius || !flat(air, centerX + dx, centerZ + dz)) {
                        continue;
                    }
                    double score = Math.hypot(dx, dz) + hazards(air, centerX + dx, centerZ + dz);
                    if (score < best) {
                        best = score;
                        chosenX = centerX + dx;
                        chosenZ = centerZ + dz;
                    }
                }
            }
        }
        if (best < Double.MAX_VALUE || air.surface(chosenX, chosenZ) > air.bottom()) {
            settle(air, chosenX, chosenZ);
        } else if (!diverted && refugeDistance(flight) > LANDING_RANGE) {
            divert();
        }
    }

    private static double hazards(Airspace air, int x, int z) {
        int height = air.surface(x, z);
        double hazards = 0;
        for (int dx = -SURROUNDINGS; dx <= SURROUNDINGS; dx += 3) {
            for (int dz = -SURROUNDINGS; dz <= SURROUNDINGS; dz += 3) {
                if (air.surface(x + dx, z + dz) > height + 2) {
                    hazards += 2;
                } else if (!air.landable(x + dx, z + dz)) {
                    hazards += air.roofed() ? 2.5 : 0.5;
                }
            }
        }
        return hazards;
    }

    private void settle(Airspace air, int x, int z) {
        landing = true;
        spotX = x + 0.5;
        spotZ = z + 0.5;
        spotY = air.surface(x, z);
    }

    private static boolean flat(Airspace air, int x, int z) {
        int height = air.surface(x, z);
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (!air.landable(x + dx, z + dz) || Math.abs(air.surface(x + dx, z + dz) - height) > 1) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean solid(Airspace air, double x, double y, double z) {
        return air.solid(floor(x), floor(y), floor(z));
    }

    private static double bearing(Flight flight, double x, double z) {
        return Math.toDegrees(Math.atan2(flight.x() - x, z - flight.z()));
    }

    private static int floor(double value) {
        return (int) Math.floor(value);
    }
}
