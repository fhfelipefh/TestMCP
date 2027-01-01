package com.fhfelipefh.testmcp.client.companion;

import com.fhfelipefh.testmcp.mcp.ToolResult;
import com.fhfelipefh.testmcp.trigger.ChestMemory;
import com.fhfelipefh.testmcp.trigger.PlaceStore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class ShelterTask implements Task {

    private static final int BLOCKS = 25;
    private static final int PATIENCE = 40;
    private static final int DEPTH = 3;
    static final List<String> MATERIALS = List.of("minecraft:cobblestone", "minecraft:dirt",
            "minecraft:netherrack", "minecraft:oak_planks", "minecraft:spruce_planks", "minecraft:birch_planks",
            "minecraft:cobbled_deepslate");

    private final ChestMemory memory;
    private final PlaceStore places;
    private final List<BlockPos> walls = new ArrayList<>();
    private Task errand;
    private BlockPos inside;
    private int tries;

    public ShelterTask(ChestMemory memory, PlaceStore places) {
        this.memory = memory;
        this.places = places;
    }

    @Override
    public String describe() {
        return "building a shelter" + (errand == null ? "" : ", " + errand.describe());
    }

    @Override
    public void resume() {
        if (errand != null) {
            errand.resume();
        }
    }

    @Override
    public ToolResult tick(AiPlayer player) {
        if (errand != null) {
            ToolResult result = errand.tick(player);
            if (result == null) {
                return null;
            }
            errand = null;
            Walker.halt(player);
            return result.error() ? ToolResult.fail("No blocks for a shelter. " + result.text()) : null;
        }
        if (inside == null) {
            int carried = MATERIALS.stream().mapToInt(id -> Items.count(player, Items.item(id))).sum();
            if (carried < BLOCKS) {
                errand = new MakeTask("minecraft:dirt",
                        BLOCKS - carried + Items.count(player, Items.item("dirt")), memory, places).stayingNear();
                return null;
            }
            plan(player);
        }
        return build(player);
    }

    private void plan(AiPlayer player) {
        inside = player.blockPosition();
        for (int up = 0; up <= 2; up++) {
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    if (x != 0 || z != 0) {
                        walls.add(inside.offset(x, up, z));
                    }
                }
            }
        }
        walls.add(inside.above(2));
    }

    private ToolResult build(AiPlayer player) {
        Walker.halt(player);
        player.setPos(inside.getX() + 0.5, player.getY(), inside.getZ() + 0.5);
        BlockPos next = walls.stream().filter(pos -> player.level().getBlockState(pos).canBeReplaced())
                .findFirst().orElse(null);
        if (next == null) {
            return finish(player);
        }
        String material = MATERIALS.stream().filter(id -> Items.count(player, Items.item(id)) > 0).findFirst()
                .orElse(null);
        if (material == null) {
            return ToolResult.fail("Ran out of blocks for the shelter");
        }
        if (tries++ > PATIENCE) {
            return ToolResult.fail("Could not close the shelter at " + next.toShortString() + ", find flat ground");
        }
        if (next.getY() > inside.getY() - DEPTH && Arrays.stream(Direction.values())
                .allMatch(side -> player.level().getBlockState(next.relative(side)).canBeReplaced())) {
            walls.addFirst(next.below());
            return null;
        }
        for (Direction side : Direction.values()) {
            BlockPos support = next.relative(side);
            if (!player.level().getBlockState(support).canBeReplaced()) {
                Hands.useBlock(player, support, side.getOpposite(), true, Items.item(material));
                if (!player.level().getBlockState(next).canBeReplaced()) {
                    tries = 0;
                    break;
                }
            }
        }
        return null;
    }

    private ToolResult finish(AiPlayer player) {
        if (Items.count(player, Items.item("torch")) > 0 && player.level().getBlockState(inside).isAir()) {
            Actions.face(player, Vec3.atCenterOf(inside.below()));
            Hands.useBlock(player, inside.below(), Direction.UP, false, Items.item("torch"));
        }
        return ToolResult.ok("Sheltered at " + inside.toShortString() + ", use ai_break on a wall to get out");
    }
}
