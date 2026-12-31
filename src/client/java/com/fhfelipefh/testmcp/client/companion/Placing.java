package com.fhfelipefh.testmcp.client.companion;

import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.state.properties.RedstoneSide;
import java.util.stream.Stream;
import java.util.Set;
import net.minecraft.world.level.block.TorchBlock;
import net.minecraft.world.level.block.SignBlock;
import net.minecraft.world.level.block.RedstoneWallTorchBlock;
import net.minecraft.world.level.block.RedstoneTorchBlock;
import net.minecraft.world.level.block.RedstoneWireBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.DiodeBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.CarpetBlock;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.BasePressurePlateBlock;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.AbstractBannerBlock;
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

    static final Set<String> AIMED = Set.of("facing", "half", "type", "axis", "face", "hinge", "rotation",
            "hanging", "attachment", "orientation", "vertical_direction");
    static final Set<String> SHAPED_BY_NEIGHBORS = Set.of("shape");
    static final Set<String> CLICKED = Set.of("open", "delay", "mode", "inverted", "note", "powered");
    static final Set<String> STACKED = Set.of("candles", "pickles", "eggs", "layers", "flower_amount",
            "segment_amount");
    static final Set<String> DERIVED = Set.of("age", "attached", "berries", "bites", "bloom", "bottom",
            "can_summon", "charges", "conditional", "copper_golem_pose", "cracked", "crafting",
            "creaking_heart_state", "disarmed", "distance", "down", "drag", "dusted", "east", "enabled", "extended",
            "eye", "has_book", "has_bottle_0", "has_bottle_1", "has_bottle_2", "has_record", "hatch",
            "honey_level", "hydration", "in_wall", "instrument", "leaves", "level", "lit", "locked", "moisture",
            "natural", "north", "occupied", "ominous", "part", "persistent", "potent_sulfur_state", "power",
            "sculk_sensor_phase", "short", "shrieking", "side_chain", "signal_fire", "slot_0_occupied",
            "slot_1_occupied", "slot_2_occupied", "slot_3_occupied", "slot_4_occupied", "slot_5_occupied", "snowy",
            "south", "stage", "thickness", "tilt", "tip", "trial_spawner_state", "triggered", "unstable", "up",
            "vault_state", "waterlogged", "west");
    private static final int CLICKS = 25;
    private static final float[] PITCHES = {0, 45, -45, 90, -90};

    private Placing() {
    }

    private static boolean aimed(BlockState state, Property<?> property) {
        return AIMED.contains(property.getName())
                && !(state.getBlock() instanceof ChestBlock && property.getName().equals("type"))
                || state.getBlock() instanceof BaseRailBlock && property.getName().equals("shape");
    }

    private static boolean clicked(BlockState state, Property<?> property) {
        return CLICKED.contains(property.getName())
                && (!property.getName().equals("powered") || state.getBlock() instanceof LeverBlock);
    }

    private static boolean same(BlockState wanted, BlockState got, Property<?> property) {
        return got.hasProperty(property) && wanted.getValue(property).equals(got.getValue(property));
    }

    private static int weight(Property<?> property) {
        return property == BlockStateProperties.DOOR_HINGE ? 1 : 4;
    }

    static int score(BlockState wanted, BlockState got) {
        return wanted.getProperties().stream()
                .filter(property -> aimed(wanted, property) && same(wanted, got, property))
                .mapToInt(Placing::weight).sum();
    }

    static int full(BlockState wanted) {
        return wanted.getProperties().stream().filter(property -> aimed(wanted, property))
                .mapToInt(Placing::weight).sum();
    }

    static boolean matches(BlockState wanted, BlockState got) {
        return got.is(wanted.getBlock()) && wanted.getProperties().stream().allMatch(property ->
                !(AIMED.contains(property.getName()) || SHAPED_BY_NEIGHBORS.contains(property.getName())
                        || STACKED.contains(property.getName()) || clicked(wanted, property))
                        || same(wanted, got, property))
                && (!dot(wanted) || dot(got))
                && (!faced(wanted.getBlock()) || faces(got).containsAll(faces(wanted)));
    }

    static boolean dot(BlockState state) {
        return state.getBlock() instanceof RedstoneWireBlock && Stream.of(RedstoneWireBlock.NORTH,
                        RedstoneWireBlock.EAST, RedstoneWireBlock.SOUTH, RedstoneWireBlock.WEST)
                .allMatch(side -> state.getValue(side) == RedstoneSide.NONE);
    }

    static int dependency(BlockState wanted) {
        Block block = wanted.getBlock();
        if (block instanceof LeverBlock || block instanceof RedstoneTorchBlock
                || block instanceof RedstoneWallTorchBlock || block == Blocks.REDSTONE_BLOCK) {
            return 3;
        }
        if (block instanceof LadderBlock || block instanceof TorchBlock || block instanceof ButtonBlock
                || block instanceof SignBlock || block instanceof BaseRailBlock
                || block instanceof RedstoneWireBlock || block instanceof DiodeBlock
                || block instanceof CarpetBlock || block instanceof BasePressurePlateBlock
                || block instanceof LanternBlock || block instanceof BellBlock
                || block instanceof AbstractBannerBlock) {
            return 2;
        }
        return wanted.hasProperty(BlockStateProperties.AXIS)
                && wanted.getValue(BlockStateProperties.AXIS) != Direction.Axis.Y ? 1 : 0;
    }

    static boolean faced(Block block) {
        return block instanceof MultifaceBlock || block instanceof VineBlock;
    }

    static List<Direction> faces(BlockState state) {
        return Stream.of(Direction.values()).filter(direction -> state.getBlock().getStateDefinition()
                .getProperty(direction.getSerializedName()) instanceof BooleanProperty side
                && state.getValue(side)).toList();
    }

    static void look(AiPlayer player, Direction direction) {
        float yaw = direction.getAxis().isHorizontal() ? direction.toYRot() : player.getYRot();
        face(player, yaw, direction == Direction.UP ? -90 : direction == Direction.DOWN ? 90 : 0);
    }

    static void cover(AiPlayer player, BlockPos pos, BlockState wanted) {
        for (Direction direction : faces(wanted)) {
            BlockState got = player.level().getBlockState(pos);
            BlockPos support = pos.relative(direction);
            if (!got.is(wanted.getBlock()) || faces(got).contains(direction)
                    || player.level().getBlockState(support).canBeReplaced()
                    || player.getMainHandItem().getItem() != wanted.getBlock().asItem()) {
                continue;
            }
            look(player, direction);
            Direction face = direction.getOpposite();
            Vec3 point = Vec3.atCenterOf(support).add(face.getStepX() * 0.5, face.getStepY() * 0.5,
                    face.getStepZ() * 0.5);
            player.gameMode.useItemOn(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                    new BlockHitResult(point, face, support, false));
        }
    }

    static int stacked(BlockState state) {
        if (faced(state.getBlock())) {
            return Math.max(1, faces(state).size());
        }
        return state.getProperties().stream().filter(property -> STACKED.contains(property.getName()))
                .mapToInt(property -> (Integer) state.getValue(property)).findFirst().orElse(1);
    }

    static void adjust(AiPlayer player, BlockPos pos, BlockState wanted) {
        if (faced(wanted.getBlock())) {
            cover(player, pos, wanted);
            return;
        }
        for (int click = 0; click < CLICKS; click++) {
            BlockState got = player.level().getBlockState(pos);
            if (!got.is(wanted.getBlock())) {
                return;
            }
            boolean stack = stacked(got) < stacked(wanted)
                    && player.getMainHandItem().getItem() == wanted.getBlock().asItem();
            boolean use = wanted.getProperties().stream()
                    .anyMatch(property -> clicked(wanted, property) && !same(wanted, got, property))
                    || dot(wanted) != dot(got) && wanted.getBlock() instanceof RedstoneWireBlock && click == 0;
            if (!stack && !use) {
                return;
            }
            ItemStack held = stack ? player.getMainHandItem() : ItemStack.EMPTY;
            player.gameMode.useItemOn(player, player.level(), held, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
        }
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
            for (int turn = 0; turn < 16; turn++) {
                float yaw = turn * 22.5F;
                for (int tilt = -1; tilt < PITCHES.length; tilt++) {
                    float pitch = tilt < 0 ? fallback.pitch() : PITCHES[tilt];
                    face(player, yaw, pitch);
                    BlockState got = item.getBlock().getStateForPlacement(new BlockPlaceContext(player,
                            InteractionHand.MAIN_HAND, player.getMainHandItem(), hit));
                    if (got != null && score(wanted, got) > bestScore) {
                        bestScore = score(wanted, got);
                        best = new Aim(yaw, pitch, hit, bestScore);
                    }
                }
            }
        }
        return best == null ? fallback : best;
    }

    static Aim alone(AiPlayer player, BlockState wanted, BlockPos pos) {
        Aim none = new Aim(player.getYRot(), player.getXRot(),
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false), 0);
        for (Direction face : Direction.values()) {
            Aim aim = aim(player, wanted, none, pos, face);
            if (aim.score() >= full(wanted)) {
                return aim;
            }
        }
        return null;
    }

    static void face(AiPlayer player, float yaw, float pitch) {
        player.setYRot(yaw);
        player.setYHeadRot(yaw);
        player.setXRot(pitch);
    }
}
