package com.fhfelipefh.testmcp.path;

public record Cell(int x, int y, int z) {

    public Cell offset(int dx, int dy, int dz) {
        return new Cell(x + dx, y + dy, z + dz);
    }

    public double distance(Cell other) {
        double dx = x - other.x;
        double dy = y - other.y;
        double dz = z - other.z;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }
}
