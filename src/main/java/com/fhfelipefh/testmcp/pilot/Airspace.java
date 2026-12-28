package com.fhfelipefh.testmcp.pilot;

public interface Airspace {

    boolean solid(int x, int y, int z);

    int surface(int x, int z);

    boolean landable(int x, int z);
}
