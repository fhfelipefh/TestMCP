package com.fhfelipefh.testmcp.pilot;

public record Flight(double x, double y, double z, double vx, double vy, double vz) {

    public double speed() {
        return Math.sqrt(vx * vx + vy * vy + vz * vz);
    }
}
