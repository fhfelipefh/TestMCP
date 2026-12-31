package com.fhfelipefh.testmcp.client.companion;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;

record Paddock(int minX, int y, int minZ, int maxX, int maxZ) {

    BlockPos gate() {
        return new BlockPos((minX + maxX) / 2, y, maxZ + 1);
    }

    BlockPos second() {
        return gate().east();
    }

    boolean gated(BlockPos pos) {
        return pos.equals(gate()) || pos.equals(second());
    }

    BlockPos back() {
        return new BlockPos(gate().getX(), y, minZ);
    }

    BlockPos outside() {
        return gate().south(2);
    }

    BlockPos inside() {
        return new BlockPos(gate().getX(), y, (minZ + maxZ) / 2);
    }

    boolean holds(Entity entity) {
        return entity.getX() > minX && entity.getX() < maxX + 1 && entity.getZ() > minZ && entity.getZ() < maxZ + 1;
    }
}
