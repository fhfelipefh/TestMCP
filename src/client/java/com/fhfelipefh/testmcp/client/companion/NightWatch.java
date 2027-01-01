package com.fhfelipefh.testmcp.client.companion;

import com.fhfelipefh.testmcp.trigger.ChestMemory;
import com.fhfelipefh.testmcp.trigger.PlaceStore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.level.Level;

import java.util.List;

final class NightWatch {

    private static final int IDLE = 160;
    private static final int BED_SCAN = 24;
    private static final int WALLS = 25;

    private int idle;
    private boolean done;
    private BlockPos hut;

    Task next(AiPlayer player, ChestMemory memory, PlaceStore places) {
        boolean night = player.level().dimension() == Level.OVERWORLD && player.level().isDarkOutside();
        if (!night) {
            done = false;
        }
        if (++idle < IDLE) {
            return null;
        }
        if (!night) {
            return leave(player);
        }
        if (done) {
            return null;
        }
        done = true;
        if (bed(player)) {
            return new SleepTask();
        }
        if (ShelterTask.MATERIALS.stream().mapToInt(id -> Items.count(player, Items.item(id))).sum() < WALLS) {
            return null;
        }
        hut = player.blockPosition();
        return new ShelterTask(memory, places);
    }

    void busy() {
        idle = 0;
    }

    private Task leave(AiPlayer player) {
        if (hut == null || !player.blockPosition().equals(hut)) {
            hut = null;
            return null;
        }
        BlockPos door = hut.relative(Direction.SOUTH);
        hut = null;
        return new SequenceTask(List.of(new BreakTask(door.above()), new BreakTask(door)));
    }

    private static boolean bed(AiPlayer player) {
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            if (player.getInventory().getItem(slot).typeHolder().is(ItemTags.BEDS)) {
                return true;
            }
        }
        BlockPos origin = player.blockPosition();
        return BlockPos.betweenClosedStream(origin.offset(-BED_SCAN, -4, -BED_SCAN),
                origin.offset(BED_SCAN, 4, BED_SCAN))
                .anyMatch(pos -> player.level().getBlockState(pos).is(BlockTags.BEDS));
    }
}
