package com.fhfelipefh.testmcp.pilot;

import java.util.OptionalInt;

@FunctionalInterface
public interface Ground {

    OptionalInt standing(int x, int z, int near);
}
