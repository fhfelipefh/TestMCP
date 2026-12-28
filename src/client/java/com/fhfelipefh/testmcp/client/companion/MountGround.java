package com.fhfelipefh.testmcp.client.companion;

import com.fhfelipefh.testmcp.pilot.Ground;
import java.util.OptionalInt;
import net.minecraft.world.level.Level;

public record MountGround(Level level, boolean boat, boolean swims, boolean strides, int headroom, int drop) implements Ground {

    private static final double SWIM_TOLL = 5;

    @Override
    public OptionalInt standing(int x, int z, int near) {
        LevelTerrain terrain = new LevelTerrain(level);
        for (int y = near + 1; y >= near - drop; y--) {
            boolean surface = terrain.water(x, y - 1, z) && !terrain.water(x, y, z);
            boolean base = boat ? surface
                    : terrain.floor(x, y - 1, z) && !terrain.water(x, y + 1, z) || swims && surface
                    || strides && terrain.lava(x, y - 1, z) && !terrain.lava(x, y, z);
            if (base && clear(terrain, x, y, z)) {
                return OptionalInt.of(y);
            }
        }
        return OptionalInt.empty();
    }

    @Override
    public double toll(int x, int y, int z) {
        LevelTerrain terrain = new LevelTerrain(level);
        return !boat && terrain.water(x, y - 1, z) && !terrain.floor(x, y - 2, z) ? SWIM_TOLL : 0;
    }

    private boolean clear(LevelTerrain terrain, int x, int y, int z) {
        for (int up = 0; up < headroom; up++) {
            if (!(strides ? terrain.vacant(x, y + up, z) : terrain.open(x, y + up, z))) {
                return false;
            }
        }
        return true;
    }
}
