package com.fhfelipefh.testmcp.client.companion;

import com.fhfelipefh.testmcp.mcp.ToolResult;
import com.fhfelipefh.testmcp.trigger.ChestMemory;
import com.fhfelipefh.testmcp.trigger.PlaceStore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.function.Predicate;

public class SmithTask implements Task {

    private static final int SCAN = 3;

    private final Item item;
    private final boolean repair;
    private final ChestMemory memory;
    private final PlaceStore places;
    private Task errand;
    private boolean fetched;

    public SmithTask(Item item, boolean repair, ChestMemory memory, PlaceStore places) {
        this.item = item;
        this.repair = repair;
        this.memory = memory;
        this.places = places;
    }

    @Override
    public String describe() {
        return (repair ? "repairing " : "enchanting ") + Items.id(item)
                + (errand == null ? "" : ", " + errand.describe());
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
            return result.error() ? result : null;
        }
        if (Items.count(player, item) == 0) {
            return ToolResult.fail("You do not have " + Items.id(item));
        }
        String station = repair ? "anvil" : "enchanting_table";
        BlockPos found = find(player, repair ? state -> state.is(BlockTags.ANVIL)
                : state -> state.is(Blocks.ENCHANTING_TABLE));
        if (found == null) {
            if (Items.count(player, Items.item(station)) > 0) {
                Toolsmith.placeStation(player, station);
                return find(player, state -> state.is(BlockTags.ANVIL) || state.is(Blocks.ENCHANTING_TABLE)) == null
                        ? ToolResult.fail("No room for the " + station) : null;
            }
            if (fetched) {
                return ToolResult.fail("No " + station + " nearby");
            }
            fetched = true;
            errand = new MakeTask("minecraft:" + station, 1, memory, places).stayingNear();
            return null;
        }
        Hands.useBlock(player, found, Direction.UP, false, null);
        AbstractContainerMenu menu = player.containerMenu;
        ToolResult result = repair ? mend(player, menu) : enchant(player, menu);
        player.closeContainer();
        return result;
    }

    private ToolResult enchant(AiPlayer player, AbstractContainerMenu menu) {
        if (!(menu instanceof EnchantmentMenu table)) {
            return ToolResult.fail("Could not open the enchanting table");
        }
        if (!move(player, menu, 2, stack -> stack.is(holder -> holder.value() == item) && !stack.isEnchanted())) {
            return ToolResult.fail("That item is already enchanted");
        }
        move(player, menu, 2, stack -> stack.is(holder -> holder.value() == Items.item("lapis_lazuli")));
        ToolResult result = ToolResult.fail("Cannot enchant: you need lapis lazuli, levels and an enchantable item");
        for (int offer = 2; offer >= 0; offer--) {
            int cost = table.costs[offer];
            if (cost > 0 && table.clickMenuButton(player, offer)) {
                result = ToolResult.ok("Enchanted " + Items.id(item) + " with the offer of level " + cost);
                break;
            }
        }
        menu.quickMoveStack(player, 0);
        menu.quickMoveStack(player, 1);
        return result;
    }

    private ToolResult mend(AiPlayer player, AbstractContainerMenu menu) {
        if (!(menu instanceof AnvilMenu anvil)) {
            return ToolResult.fail("Could not open the anvil");
        }
        if (!move(player, menu, 3, stack -> stack.is(holder -> holder.value() == item) && stack.isDamaged())) {
            return ToolResult.fail("That item is not damaged");
        }
        ItemStack worn = menu.getSlot(0).getItem();
        boolean supplied = move(player, menu, 3, stack -> worn.has(DataComponents.REPAIRABLE)
                && worn.get(DataComponents.REPAIRABLE).isValidRepairItem(stack))
                || move(player, menu, 3, stack -> stack.is(holder -> holder.value() == item));
        int cost = anvil.getCost();
        ToolResult result;
        if (!supplied || menu.getSlot(2).getItem().isEmpty()) {
            result = ToolResult.fail("Nothing to repair " + Items.id(item) + " with: carry its material or another one");
        } else if (cost > player.experienceLevel && !player.gameMode.isCreative()) {
            result = ToolResult.fail("Repairing costs " + cost + " levels and you have " + player.experienceLevel);
        } else {
            menu.quickMoveStack(player, 2);
            result = ToolResult.ok("Repaired " + Items.id(item) + " for " + cost + " levels");
        }
        menu.quickMoveStack(player, 0);
        menu.quickMoveStack(player, 1);
        return result;
    }

    private static boolean move(AiPlayer player, AbstractContainerMenu menu, int first, Predicate<ItemStack> wanted) {
        for (int slot = first; slot < menu.slots.size(); slot++) {
            if (!menu.getSlot(slot).getItem().isEmpty() && wanted.test(menu.getSlot(slot).getItem())) {
                menu.quickMoveStack(player, slot);
                menu.broadcastChanges();
                return true;
            }
        }
        return false;
    }

    private static BlockPos find(AiPlayer player, Predicate<BlockState> wanted) {
        BlockPos origin = player.blockPosition();
        return BlockPos.betweenClosedStream(origin.offset(-SCAN, -2, -SCAN), origin.offset(SCAN, 2, SCAN))
                .filter(pos -> wanted.test(player.level().getBlockState(pos))).map(BlockPos::immutable)
                .findFirst().orElse(null);
    }
}
