package com.fhfelipefh.testmcp.client.companion;

import net.minecraft.world.level.block.AttachedStemBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.item.Item;
import net.minecraft.core.Direction;
import com.fhfelipefh.testmcp.trigger.PlaceStore;
import com.fhfelipefh.testmcp.trigger.ChestMemory;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.FluidTags;
import com.fhfelipefh.testmcp.mcp.ToolResult;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;

public class FarmTask implements Task {

    private static final int RADIUS = 16;
    private static final int HEIGHT = 3;
    private static final double REACH = 4.3;
    private static final double DROPS = 4.0;
    private static final int HYDRATION = 4;
    private static final int PATIENCE = 200;

    private final Set<BlockPos> skipped = new HashSet<>();
    private final ChestMemory memory;
    private final PlaceStore places;
    private Task storing;
    private Item replant;
    private BlockPos bare;
    private boolean full;
    private int stalled;
    private String note = "";
    private BlockPos spot;
    private Walker walker;
    private BreakTask breaking;
    private Pickup pickup;
    private int harvested;
    private int planted;
    private int tilled;

    public FarmTask(ChestMemory memory, PlaceStore places) {
        this.memory = memory;
        this.places = places;
    }

    @Override
    public String describe() {
        return "farming, harvested " + harvested + ", tilled " + tilled + ", planted " + planted;
    }

    @Override
    public void resume() {
        walker = null;
        if (breaking != null) {
            breaking.resume();
        }
    }

    @Override
    public ToolResult tick(AiPlayer player) {
        if (storing != null) {
            ToolResult stored = storing.tick(player);
            if (stored != null) {
                full = stored.error();
                note = stored.text();
                storing = null;
            }
            return null;
        }
        if (breaking != null) {
            ToolResult broken = breaking.tick(player);
            if (broken != null) {
                if (broken.error()) {
                    skipped.add(spot);
                } else {
                    harvested++;
                    pickup = new Pickup(Vec3.atCenterOf(spot), DROPS);
                    bare = replant == null ? null : spot;
                }
                breaking = null;
                spot = null;
            }
            return null;
        }
        if (pickup != null) {
            if (pickup.tick(player)) {
                pickup = null;
            }
            return null;
        }
        if (bare != null) {
            if (player.level().getBlockState(bare).isAir()
                    && !Interactions.use(player, bare.below(), replant).error()) {
                planted++;
            }
            bare = null;
        }
        if (!full && player.getInventory().getFreeSlot() < 0 && SeedTask.surplus(player)) {
            storing = new SeedTask(memory, places);
            return null;
        }
        if (spot == null) {
            spot = nearest(player);
            walker = null;
            stalled = 0;
            if (spot == null && !full && SeedTask.surplus(player)) {
                storing = new SeedTask(memory, places);
                return null;
            }
            if (spot == null) {
                return ToolResult.ok("Harvested " + harvested + ", tilled " + tilled + ", planted " + planted + ". " + note + " Inventory: "
                        + Items.contents(player));
            }
        }
        if (player.getEyePosition().distanceTo(Vec3.atCenterOf(spot)) > REACH) {
            if (walker == null) {
                walker = BreakTask.reaching(spot);
            }
            Walker.State walking = walker.tick(player);
            if (walking != Walker.State.ARRIVED) {
                if (walking == Walker.State.FAILED || ++stalled > PATIENCE) {
                    skipped.add(spot);
                    spot = null;
                }
                return null;
            }
            walker = null;
        }
        Walker.halt(player);
        if (ripe(player, spot)) {
            Block crop = player.level().getBlockState(spot).getBlock();
            replant = crop instanceof CropBlock || crop instanceof NetherWartBlock ? crop.asItem() : null;
            breaking = new BreakTask(spot);
            return null;
        }
        if (tillable(player, spot) && Items.hold(player, FarmTask::hoe)) {
            if (Interactions.use(player, spot, player.getMainHandItem().getItem()).error()) {
                skipped.add(spot);
                spot = null;
            } else {
                tilled++;
            }
            return null;
        }
        if (Items.hold(player, FarmTask::seed)) {
            ToolResult used = Interactions.use(player, spot, player.getMainHandItem().getItem());
            if (used.error()) {
                skipped.add(spot);
            } else {
                planted++;
            }
        }
        spot = null;
        return null;
    }

    private static boolean seed(ItemStack stack) {
        return stack.getItem() instanceof BlockItem item && item.getBlock() instanceof CropBlock;
    }

    private static boolean hoe(ItemStack stack) {
        return !stack.isEmpty() && stack.typeHolder().is(ItemTags.HOES);
    }

    private static boolean tillable(AiPlayer player, BlockPos pos) {
        BlockState state = player.level().getBlockState(pos);
        if (!state.is(Blocks.DIRT) && !state.is(Blocks.GRASS_BLOCK) || !player.level().getBlockState(pos.above()).isAir()) {
            return false;
        }
        for (BlockPos near : BlockPos.betweenClosed(pos.offset(-HYDRATION, 0, -HYDRATION),
                pos.offset(HYDRATION, 0, HYDRATION))) {
            if (player.level().getFluidState(near).is(FluidTags.WATER)) {
                return true;
            }
        }
        return false;
    }

    static String produce(AiPlayer player, BlockPos pos) {
        BlockState state = player.level().getBlockState(pos);
        if (state.is(Blocks.WHEAT)) {
            return "minecraft:wheat";
        }
        if (state.is(Blocks.BEETROOTS)) {
            return "minecraft:beetroot";
        }
        if (state.is(Blocks.MELON)) {
            return "minecraft:melon_slice";
        }
        return Items.id(state.getBlock().asItem());
    }

    static boolean ripe(AiPlayer player, BlockPos pos) {
        BlockState state = player.level().getBlockState(pos);
        if (state.getBlock() instanceof CropBlock crop) {
            return crop.isMaxAge(state);
        }
        if (state.is(Blocks.NETHER_WART)) {
            return state.getValue(NetherWartBlock.AGE) == NetherWartBlock.MAX_AGE;
        }
        if (state.is(Blocks.SUGAR_CANE) || state.is(Blocks.CACTUS)) {
            return player.level().getBlockState(pos.below()).is(state.getBlock())
                    && !player.level().getBlockState(pos.below(2)).is(state.getBlock());
        }
        return (state.is(Blocks.PUMPKIN) || state.is(Blocks.MELON)) && Direction.Plane.HORIZONTAL.stream()
                .anyMatch(side -> player.level().getBlockState(pos.relative(side)).getBlock()
                        instanceof AttachedStemBlock);
    }

    private BlockPos nearest(AiPlayer player) {
        BlockPos origin = player.blockPosition();
        boolean seeds = false;
        boolean hoes = false;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            seeds |= seed(player.getInventory().getItem(slot));
            hoes |= hoe(player.getInventory().getItem(slot));
        }
        BlockPos best = null;
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-RADIUS, -HEIGHT, -RADIUS),
                origin.offset(RADIUS, HEIGHT, RADIUS))) {
            if (skipped.contains(pos) || !player.level().hasChunkAt(pos)
                    || best != null && pos.distSqr(origin) >= best.distSqr(origin)) {
                continue;
            }
            boolean empty = seeds && player.level().getBlockState(pos).getBlock() instanceof FarmlandBlock
                    && player.level().getBlockState(pos.above()).isAir();
            if (ripe(player, pos) || empty || seeds && hoes && tillable(player, pos)) {
                best = pos.immutable();
            }
        }
        return best;
    }
}
