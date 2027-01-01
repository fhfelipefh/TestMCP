package com.fhfelipefh.testmcp.client.companion;

import net.minecraft.world.level.LightLayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.tags.FluidTags;
import net.minecraft.core.component.DataComponents;
import com.fhfelipefh.testmcp.trigger.ChestMemory;
import com.fhfelipefh.testmcp.trigger.PlaceStore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.level.Level;

import java.util.List;

final class IdleCare {

    private static final int IDLE = 160;
    private static final int BED_SCAN = 24;
    private static final int WALLS = 25;
    private static final int MAIN = 36;
    private static final int CROWDED = 2;
    private static final int PECKISH = 15;
    private static final int RETRY = 6000;
    private static final int DROP = 4;
    private static final int WORN = 20;

    private int idle;
    private boolean done;
    private BlockPos hut;
    private boolean crouched;
    private long clock;
    private long storeAt;
    private long toolAt;
    private long foodAt;

    Task next(AiPlayer player, ChestMemory memory, PlaceStore places, Instincts instincts) {
        clock++;
        boolean night = player.level().dimension() == Level.OVERWORLD && player.level().isDarkOutside();
        if (!night) {
            done = false;
        }
        if (++idle < IDLE) {
            return null;
        }
        if (!night) {
            Task out = leave(player);
            return out != null ? out : chore(player, memory, places, instincts);
        }
        if (done || !instincts.on("night")) {
            light(player, instincts);
            return chore(player, memory, places, instincts);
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

    void brace(AiPlayer player, boolean calm) {
        boolean edge = calm && player.onGround() && edge(player);
        if (edge) {
            player.setShiftKeyDown(true);
        } else if (crouched) {
            player.setShiftKeyDown(false);
        }
        crouched = edge;
    }

    private static boolean edge(AiPlayer player) {
        BlockPos feet = player.blockPosition();
        return Direction.Plane.HORIZONTAL.stream().anyMatch(side -> drop(player, feet.relative(side)));
    }

    private static boolean drop(AiPlayer player, BlockPos column) {
        for (int down = 0; down <= DROP; down++) {
            BlockPos pos = column.below(down);
            if (player.level().getFluidState(pos).is(FluidTags.LAVA)) {
                return true;
            }
            if (!player.level().getBlockState(pos).getCollisionShape(player.level(), pos).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    private Task chore(AiPlayer player, ChestMemory memory, PlaceStore places, Instincts instincts) {
        if (instincts.on("store") && clock >= storeAt && free(player) <= CROWDED) {
            storeAt = clock + RETRY;
            return new StoreTask(memory);
        }
        ItemStack worn = worn(player);
        if (instincts.on("tools") && clock >= toolAt && worn != null) {
            toolAt = clock + RETRY;
            return new MakeTask(Items.id(worn.getItem()), Items.count(player, worn.getItem()) + 1, memory, places)
                    .stayingNear();
        }
        if (instincts.on("food") && clock >= foodAt && player.getFoodData().getFoodLevel() < PECKISH && !fed(player)) {
            foodAt = clock + RETRY;
            return new MakeTask("minecraft:beef", 3, memory, places);
        }
        return null;
    }

    private static void light(AiPlayer player, Instincts instincts) {
        BlockPos feet = player.blockPosition();
        if (instincts.on("torches") && player.onGround() && Items.count(player, Items.item("torch")) > 0
                && player.level().getBrightness(LightLayer.BLOCK, feet) == 0
                && player.level().getBlockState(feet).isAir()) {
            Hands.useBlock(player, feet.below(), Direction.UP, false, Items.item("torch"));
        }
    }

    private static int free(AiPlayer player) {
        int free = 0;
        for (int slot = 0; slot < MAIN; slot++) {
            free += player.getInventory().getItem(slot).isEmpty() ? 1 : 0;
        }
        return free;
    }

    static boolean breaking(ItemStack stack) {
        return stack.isDamageableItem() && stack.has(DataComponents.TOOL)
                && stack.getMaxDamage() - stack.getDamageValue() <= stack.getMaxDamage() / WORN;
    }

    private static ItemStack worn(AiPlayer player) {
        for (int slot = 0; slot < MAIN; slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (breaking(stack) && !player.getInventory().hasAnyMatching(
                    other -> other.getItem() == stack.getItem() && !breaking(other))) {
                return stack;
            }
        }
        return null;
    }

    private static boolean fed(AiPlayer player) {
        return player.getInventory().hasAnyMatching(stack -> stack.has(DataComponents.FOOD));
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
