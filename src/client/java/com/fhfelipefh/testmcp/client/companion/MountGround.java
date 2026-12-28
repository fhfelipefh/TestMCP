package com.fhfelipefh.testmcp.client.companion;

import com.fhfelipefh.testmcp.pilot.Ground;
import java.util.OptionalInt;
import net.minecraft.world.level.Level;

public record MountGround(Level level, boolean boat, int headroom) implements Ground {

    private static final int DROP = 3;

    @Override
    public OptionalInt standing(int x, int z, int near) {
        LevelTerrain terrain = new LevelTerrain(level);
        for (int y = near + 1; y >= near - DROP; y--) {
            boolean base = boat ? terrain.water(x, y - 1, z) && !terrain.water(x, y, z)
                    : terrain.floor(x, y - 1, z) && !terrain.water(x, y + 1, z);
            if (base && clear(terrain, x, y, z)) {
                return OptionalInt.of(y);
            }
        }
        return OptionalInt.empty();
    }

    private boolean clear(LevelTerrain terrain, int x, int y, int z) {
        for (int up = 0; up < headroom; up++) {
            if (!terrain.open(x, y + up, z)) {
                return false;
            }
        }
        return true;
    }
}
