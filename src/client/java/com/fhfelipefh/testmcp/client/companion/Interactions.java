package com.fhfelipefh.testmcp.client.companion;

import net.minecraft.world.level.block.CraftingTableBlock;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.Level;
import java.util.function.BiConsumer;
import com.fhfelipefh.testmcp.mcp.ToolResult;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Prediction;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

public final class Interactions {

    private static final double REACH = 5.2;

    private Interactions() {
    }

    public static ToolResult craft(AiPlayer player, Item item, int count) {
        BlockPos origin = player.blockPosition();
        boolean table = BlockPos.betweenClosedStream(origin.offset(-4, -3, -4), origin.offset(4, 3, 4))
                .anyMatch(pos -> player.level().getBlockState(pos).getBlock() instanceof CraftingTableBlock);
        int before = Items.count(player, item);
        boolean needsTable = false;
        Set<String> wanted = new LinkedHashSet<>();
        for (Recipes.Recipe recipe : Recipes.crafting(player.level().getServer())) {
            if (recipe.sample().getItem() != item && !recipe.id().endsWith(Items.id(item).split(":")[1])) {
                continue;
            }
            if (recipe.sample().getItem() == item) {
                wanted.add(ingredients(recipe));
            }
            if (recipe.needsTable() && !table) {
                needsTable |= recipe.sample().getItem() == item;
                continue;
            }
            while (Items.count(player, item) - before < count) {
                if (!Recipes.craftOnce(player, recipe, item, player.level())) {
                    break;
                }
            }
        }
        int made = Items.count(player, item) - before;
        if (made >= count) {
            return ToolResult.ok("Crafted " + made + ". Inventory: " + Items.contents(player));
        }
        return ToolResult.fail("Crafted " + made + " of " + count
                + (needsTable ? ", a recipe needs a crafting table within 4 blocks" : ", missing ingredients")
                + ". Recipes in this game: " + wanted + ". Inventory: " + Items.contents(player));
    }

    static String recipesOf(AiPlayer player, Item item) {
        return "Recipes need: " + Recipes.crafting(player.level().getServer()).stream()
                .filter(recipe -> recipe.sample().getItem() == item).map(Interactions::ingredients).toList();
    }

    private static String ingredients(Recipes.Recipe recipe) {
        return recipe.slots().stream().flatMap(Optional::stream)
                .map(slot -> slot.items().findFirst().map(holder -> Items.id(holder.value())).orElse("?"))
                .collect(Collectors.groupingBy(id -> id, TreeMap::new, Collectors.counting())).toString();
    }

    public static ToolResult give(AiPlayer player, Player owner, Item item, int count) {
        if (owner == null || player.distanceTo(owner) > 6) {
            return ToolResult.fail("Get closer to the owner first");
        }
        Actions.face(player, owner.getEyePosition());
        int given = 0;
        while (given < count && Items.hold(player, stack -> !stack.isEmpty() && stack.getItem() == item)) {
            ItemStack held = player.getMainHandItem();
            int amount = Math.min(held.getCount(), count - given);
            ItemEntity tossed = player.drop(held.split(amount), false, Prediction.SERVER_ONLY);
            if (tossed != null) {
                tossed.setTarget(owner.getUUID());
            }
            given += amount;
        }
        return given > 0 ? ToolResult.ok("Tossed " + given) : ToolResult.fail("You do not have that item");
    }

    static boolean explodes(AiPlayer player, BlockPos pos) {
        BlockState state = player.level().getBlockState(pos);
        if (state.is(BlockTags.BEDS)) {
            return player.level().dimension() != Level.OVERWORLD;
        }
        return state.is(Blocks.RESPAWN_ANCHOR) && player.level().dimension() != Level.NETHER
                && state.getValue(RespawnAnchorBlock.CHARGE) > 0;
    }

    public static ToolResult use(AiPlayer player, BlockPos pos, Item item) {
        if (item != null && !Items.hold(player, stack -> !stack.isEmpty() && stack.getItem() == item)) {
            if (!player.gameMode.isCreative()) {
                return ToolResult.fail("You do not have that item");
            }
            player.getInventory().setItem(player.getInventory().getSelectedSlot(), new ItemStack(item, 64));
        }
        if (pos != null && explodes(player, pos)) {
            return ToolResult.fail("That explodes in this dimension, I will not use it");
        }
        InteractionResult result;
        if (pos == null) {
            result = player.gameMode.useItem(player, player.level(), player.getMainHandItem(),
                    InteractionHand.MAIN_HAND);
        } else {
            if (player.getEyePosition().distanceTo(Vec3.atCenterOf(pos)) > REACH) {
                return ToolResult.fail("Out of reach, use ai_goto first");
            }
            Actions.face(player, Vec3.atCenterOf(pos));
            result = player.gameMode.useItemOn(player, player.level(), player.getMainHandItem(),
                    InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
        }
        player.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
        boolean accepted = result.consumesAction();
        player.closeContainer();
        return accepted ? ToolResult.ok("Used") : ToolResult.fail("Nothing happened");
    }

    private static BiConsumer<Level, BlockPos> watcher = (level, pos) -> {
    };

    static void watch(BiConsumer<Level, BlockPos> listener) {
        watcher = listener;
    }

    public static ToolResult container(AiPlayer player, BlockPos pos, String mode, Item item, int count) {
        ToolResult result = transfer(player, pos, mode, item, count);
        if (!result.error()) {
            watcher.accept(player.level(), pos);
        }
        return result;
    }

    private static ToolResult transfer(AiPlayer player, BlockPos pos, String mode, Item item, int count) {
        if (player.getEyePosition().distanceTo(Vec3.atCenterOf(pos)) > REACH) {
            return ToolResult.fail("Out of reach, use ai_goto first");
        }
        Container container = ChestWatcher.containerAt(player.level(), pos);
        if (container == null) {
            return ToolResult.fail("No container there");
        }
        if (mode.equals("read")) {
            StringBuilder text = new StringBuilder("Slots:");
            for (int slot = 0; slot < container.getContainerSize(); slot++) {
                ItemStack stack = container.getItem(slot);
                if (!stack.isEmpty()) {
                    text.append(' ').append(slot).append('=').append(Items.id(stack.getItem()))
                            .append('x').append(stack.getCount());
                }
            }
            return ToolResult.ok(text.toString());
        }
        if (item == null || !mode.equals("take") && !mode.equals("put")) {
            return ToolResult.fail("Use mode take or put with an item");
        }
        boolean take = mode.equals("take");
        Container source = take ? container : player.getInventory();
        Container target = take ? player.getInventory() : container;
        int targetSize = take ? 36 : container.getContainerSize();
        int moved = 0;
        for (int slot = 0; slot < source.getContainerSize() && moved < count; slot++) {
            ItemStack stack = source.getItem(slot);
            if (stack.isEmpty() || stack.getItem() != item) {
                continue;
            }
            for (int other = 0; other < targetSize && moved < count && !stack.isEmpty(); other++) {
                ItemStack present = target.getItem(other);
                if (!target.canPlaceItem(other, stack)
                        || !present.isEmpty() && !ItemStack.isSameItemSameComponents(present, stack)) {
                    continue;
                }
                int room = Math.min(target.getMaxStackSize(stack), stack.getMaxStackSize()) - present.getCount();
                int amount = Math.min(Math.min(room, stack.getCount()), count - moved);
                if (amount > 0) {
                    target.setItem(other, stack.copyWithCount(present.getCount() + amount));
                    stack.shrink(amount);
                    moved += amount;
                }
            }
        }
        source.setChanged();
        target.setChanged();
        return moved > 0 ? ToolResult.ok("Moved " + moved) : ToolResult.fail("Nothing moved");
    }

    public static ToolResult attack(AiPlayer player, int id) {
        Entity target = player.level().getEntity(id);
        if (target == null || target instanceof Player) {
            return ToolResult.fail("No attackable entity with that id");
        }
        if (player.distanceTo(target) > REACH) {
            return ToolResult.fail("Out of reach");
        }
        Actions.face(player, target.getEyePosition());
        player.attack(target);
        player.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
        return ToolResult.ok(target.isAlive() ? "Hit" : "Killed");
    }
}
