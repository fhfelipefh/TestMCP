package com.fhfelipefh.testmcp.path;

public interface Terrain {

    boolean open(int x, int y, int z);

    boolean floor(int x, int y, int z);

    boolean water(int x, int y, int z);

    default boolean climbable(int x, int y, int z) {
        return false;
    }
}
