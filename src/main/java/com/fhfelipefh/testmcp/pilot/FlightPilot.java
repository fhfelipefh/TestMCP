package com.fhfelipefh.testmcp.pilot;

public final class FlightPilot {

    private static final double[] YAWS = {0, 12, -12, 25, -25, 40, -40, 60, -60, 85, -85, 115, -115, 150, -150, 180};
    private static final double LANDING_RANGE = 48;
    private static final double LOOK_AHEAD_GROUND = 72;
    private static final double STEP = 0.75;
    private static final int LANDING_PATIENCE = 300;
    private static final double APPROACH_SPEED = 0.7;
    private static final int BOOST_INTERVAL = 24;
    private static final int SPOT_RADIUS = 56;
    private static final int SURROUNDINGS = 9;
    private static final double BLIND_CLIMB = 10;

    private double targetX;
    private double targetZ;
    private final double minimumAltitude;
    private final double margin;
    private double turned;
    private int sinceBoost = BOOST_INTERVAL;
    private boolean landing;
    private int landingTicks;
    private double spotX;
    private double spotZ;
    private int spotY;
    private double cruising = Double.NaN;
    private double refugeX = Double.NaN;
    private double refugeZ;
    private boolean diverted;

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
        return landing ? land(flight, air) : cruise(flight, air);
    }

    private Heading cruise(Flight flight, Airspace air) {
        double bearing = bearing(flight, targetX, targetZ);
        double altitude = altitude(flight, air, bearing);
        double pitch = Math.clamp((flight.y() - altitude) * 2.5, -45, 12);
        Heading heading = avoid(flight, air, bearing, pitch);
        boolean low = flight.y() < altitude - 4;
        return boosted(flight, heading, low || heading.pitch() < -20 || flight.speed() < 0.6);
    }

    private Heading land(Flight flight, Airspace air) {
        double away = Math.hypot(spotX - flight.x(), spotZ - flight.z());
        double height = flight.y() - spotY;
        double bearing = bearing(flight, spotX, spotZ);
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
                    hazards += 0.5;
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
