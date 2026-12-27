package com.fhfelipefh.testmcp.client.companion;

import net.minecraft.world.level.block.state.properties.RedstoneSide;
import net.minecraft.world.level.block.RedstoneWireBlock;
import com.fhfelipefh.testmcp.blueprint.Schematic;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OrientationTest {

    @BeforeAll
    static void minecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void rotatedLaddersStillHangOnTheirWall() {
        Schematic schematic = new Schematic("test", 1, 1, 2, List.of(
                new Schematic.Voxel(0, 0, 0, "minecraft:stone"),
                new Schematic.Voxel(0, 0, 1, "minecraft:ladder[facing=south]")));
        BlockState ladder = Blocks.LADDER.defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH);
        for (int quarters = 0; quarters < 4; quarters++) {
            Site site = new Site("test", schematic.turned(quarters), BlockPos.ZERO, quarters, false);
            BlockPos wall = site.position(site.schematic().voxels().get(0));
            BlockPos hung = site.position(site.schematic().voxels().get(1));
            Direction facing = site.turned(ladder).getValue(BlockStateProperties.HORIZONTAL_FACING);
            assertEquals(wall, hung.relative(facing.getOpposite()), "quarters " + quarters);
        }
    }

    @Test
    void rotatedLogsKeepPointingAlongTheirRow() {
        BlockState log = Blocks.OAK_LOG.defaultBlockState()
                .setValue(BlockStateProperties.AXIS, Direction.Axis.X);
        Schematic row = new Schematic("test", 2, 1, 1, List.of(
                new Schematic.Voxel(0, 0, 0, "minecraft:oak_log[axis=x]"),
                new Schematic.Voxel(1, 0, 0, "minecraft:oak_log[axis=x]")));
        for (int quarters = 0; quarters < 4; quarters++) {
            Site site = new Site("test", row.turned(quarters), BlockPos.ZERO, quarters, false);
            BlockPos first = site.position(site.schematic().voxels().get(0));
            BlockPos second = site.position(site.schematic().voxels().get(1));
            Direction.Axis axis = site.turned(log).getValue(BlockStateProperties.AXIS);
            assertEquals(1, Math.abs(second.get(axis) - first.get(axis)), "quarters " + quarters);
        }
    }

    @Test
    void anotherOrientationNeverCountsAsBuilt() {
        BlockState log = Blocks.OAK_LOG.defaultBlockState();
        assertFalse(Placing.matches(log, log.setValue(BlockStateProperties.AXIS, Direction.Axis.Z)));
        BlockState stairs = Blocks.OAK_STAIRS.defaultBlockState();
        assertFalse(Placing.matches(stairs,
                stairs.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST)));
        BlockState trapdoor = Blocks.SPRUCE_TRAPDOOR.defaultBlockState();
        assertFalse(Placing.matches(trapdoor, trapdoor.setValue(BlockStateProperties.OPEN, true)));
        assertTrue(Placing.matches(stairs, stairs));
    }

    @Test
    void supportsComeBeforeWhatHangsOnThemAndDoorsComeLast() {
        BuildTask.Placement door = at(1, Blocks.OAK_DOOR.defaultBlockState());
        BuildTask.Placement ladder = at(1, Blocks.LADDER.defaultBlockState());
        BuildTask.Placement wall = at(1, Blocks.STONE.defaultBlockState());
        BuildTask.Placement beam = at(1, Blocks.OAK_LOG.defaultBlockState()
                .setValue(BlockStateProperties.AXIS, Direction.Axis.X));
        BuildTask.Placement roof = at(2, Blocks.STONE.defaultBlockState());
        BuildTask.Placement floor = at(0, Blocks.STONE.defaultBlockState());
        List<BuildTask.Placement> placements = new ArrayList<>(List.of(door, roof, ladder, beam, wall, floor));
        placements.sort(BuildTask.order());
        assertEquals(List.of(floor, wall, beam, ladder, roof, door), placements);
    }

    @Test
    void redstoneDotIsNotACross() {
        BlockState dot = Blocks.REDSTONE_WIRE.defaultBlockState();
        BlockState cross = dot.setValue(RedstoneWireBlock.NORTH, RedstoneSide.SIDE)
                .setValue(RedstoneWireBlock.EAST, RedstoneSide.SIDE)
                .setValue(RedstoneWireBlock.SOUTH, RedstoneSide.SIDE)
                .setValue(RedstoneWireBlock.WEST, RedstoneSide.SIDE);
        assertTrue(Placing.dot(dot));
        assertFalse(Placing.matches(dot, cross));
        assertTrue(Placing.matches(cross, cross));
    }

    private static BuildTask.Placement at(int y, BlockState state) {
        return new BuildTask.Placement(new BlockPos(0, y, 0), state.getBlock(), null, state);
    }
}
