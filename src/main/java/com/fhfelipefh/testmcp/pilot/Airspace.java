package com.fhfelipefh.testmcp.pilot;

public interface Airspace {

    boolean solid(int x, int y, int z);

    int surface(int x, int z);

    boolean landable(int x, int z);

    default int bottom() {
        return Integer.MIN_VALUE;
    }

    default boolean roofed() {
        return false;
    }

    default int clearance() {
        return 14;
    }
}
