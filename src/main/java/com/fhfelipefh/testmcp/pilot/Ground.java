package com.fhfelipefh.testmcp.pilot;

import java.util.OptionalInt;

@FunctionalInterface
public interface Ground {

    OptionalInt standing(int x, int z, int near);

    default double toll(int x, int y, int z) {
        return 0;
    }
}
