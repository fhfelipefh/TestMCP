package com.fhfelipefh.testmcp.client.companion;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

final class Placing {

    record Aim(float yaw, float pitch, BlockHitResult hit, int score) {
    }

    private static final List<Property<?>> SHAPING = List.of(BlockStateProperties.FACING,
            BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.HALF, BlockStateProperties.SLAB_TYPE,
            BlockStateProperties.AXIS, BlockStateProperties.ATTACH_FACE, BlockStateProperties.DOOR_HINGE);

    private Placing() {
    }

    static int score(BlockState wanted, BlockState got) {
        int score = 0;
        for (Property<?> property : SHAPING) {
            if (wanted.hasProperty(property) && got.hasProperty(property)
                    && wanted.getValue(property).equals(got.getValue(property))) {
                score += property == BlockStateProperties.DOOR_HINGE ? 1 : 4;
            }
        }
        return score;
    }

    static int full(BlockState wanted) {
        return SHAPING.stream().filter(wanted::hasProperty)
                .mapToInt(property -> property == BlockStateProperties.DOOR_HINGE ? 1 : 4).sum();
    }

    static boolean matches(BlockState wanted, BlockState got) {
        boolean sameOpening = !wanted.hasProperty(BlockStateProperties.OPEN)
                || wanted.getValue(BlockStateProperties.OPEN).equals(got.getValue(BlockStateProperties.OPEN));
        return got.is(wanted.getBlock()) && sameOpening && SHAPING.stream().allMatch(property -> !wanted.hasProperty(property)
                || wanted.getValue(property).equals(got.getValue(property)));
    }

    static int dependency(BlockState wanted) {
        if (wanted.is(Blocks.LADDER)) {
            return 2;
        }
        return wanted.hasProperty(BlockStateProperties.AXIS)
                && wanted.getValue(BlockStateProperties.AXIS) != Direction.Axis.Y ? 1 : 0;
    }

    static void open(AiPlayer player, BlockPos pos, BlockState wanted) {
        BlockState got = player.level().getBlockState(pos);
        if (!wanted.hasProperty(BlockStateProperties.OPEN) || !got.is(wanted.getBlock())
                || wanted.getValue(BlockStateProperties.OPEN).equals(got.getValue(BlockStateProperties.OPEN))) {
            return;
        }
        player.gameMode.useItemOn(player, player.level(), ItemStack.EMPTY, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
    }

    static boolean doubleSlab(BlockState wanted) {
        return wanted.hasProperty(BlockStateProperties.SLAB_TYPE)
                && wanted.getValue(BlockStateProperties.SLAB_TYPE) == SlabType.DOUBLE;
    }

    static Aim aim(AiPlayer player, BlockState wanted, Aim fallback, BlockPos support, Direction face) {
        Aim best = null;
        int bestScore = -1;
        if (!(player.getMainHandItem().getItem() instanceof BlockItem item)) {
            return fallback;
        }
        List<Vec3> shifts = face.getAxis() == Direction.Axis.Y
                ? List.of(new Vec3(-0.3, 0, 0), new Vec3(0.3, 0, 0), new Vec3(0, 0, -0.3), new Vec3(0, 0, 0.3))
                : List.of(new Vec3(0, -0.25, 0), new Vec3(0, 0.25, 0));
        for (Vec3 shift : shifts) {
            Vec3 point = Vec3.atCenterOf(support).add(face.getStepX() * 0.5, face.getStepY() * 0.5,
                    face.getStepZ() * 0.5).add(shift);
            BlockHitResult hit = new BlockHitResult(point, face, support, false);
            for (Direction side : Direction.Plane.HORIZONTAL) {
                for (float pitch : new float[]{fallback.pitch(), 0, 80, -80}) {
                    face(player, side.toYRot(), pitch);
                    BlockState got = item.getBlock().getStateForPlacement(new BlockPlaceContext(player,
                            InteractionHand.MAIN_HAND, player.getMainHandItem(), hit));
                    if (got != null && score(wanted, got) > bestScore) {
                        bestScore = score(wanted, got);
                        best = new Aim(side.toYRot(), pitch, hit, bestScore);
                    }
                }
            }
        }
        return best == null ? fallback : best;
    }

    static void face(AiPlayer player, float yaw, float pitch) {
        player.setYRot(yaw);
        player.setYHeadRot(yaw);
        player.setXRot(pitch);
    }
}
