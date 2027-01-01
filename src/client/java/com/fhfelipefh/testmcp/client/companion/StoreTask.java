package com.fhfelipefh.testmcp.client.companion;

import java.util.Comparator;
import com.fhfelipefh.testmcp.craft.StorePlanner;
import com.fhfelipefh.testmcp.mcp.ToolResult;
import com.fhfelipefh.testmcp.trigger.ChestMemory;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Deque;
import java.util.ArrayDeque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class StoreTask implements Task {

    private static final int CARRIED = 36;
    private static final double REACH = 4.5;
    private static final Set<String> SUPPLIES = Set.of("minecraft:torch", "minecraft:arrow", "minecraft:bucket",
            "minecraft:firework_rocket", "minecraft:ender_pearl", "minecraft:crafting_table", "minecraft:furnace");

    private record Delivery(String item, BlockPos chest) {
    }

    private final ChestMemory memory;
    private Deque<Delivery> deliveries;
    private final Set<String> kept = new LinkedHashSet<>();
    private Walker walker;
    private int moved;

    public StoreTask(ChestMemory memory) {
        this.memory = memory;
    }

    @Override
    public String describe() {
        return "storing items, " + moved + " stored";
    }

    @Override
    public void resume() {
        walker = null;
    }

    @Override
    public ToolResult tick(AiPlayer player) {
        if (deliveries == null) {
            plan(player);
        }
        Delivery next = deliveries.peek();
        if (next == null) {
            kept.removeIf(item -> Items.count(player, Items.item(item)) == 0);
            String left = kept.isEmpty() ? "" : ". No chest with room for " + String.join(", ", kept);
            return moved > 0 || kept.isEmpty() ? ToolResult.ok("Stored " + moved + " items" + left)
                    : ToolResult.fail("Stored nothing" + left);
        }
        if (Items.count(player, Items.item(next.item())) == 0) {
            deliveries.poll();
            return null;
        }
        if (player.getEyePosition().distanceTo(Vec3.atCenterOf(next.chest())) > REACH) {
            if (walker == null) {
                walker = BreakTask.reaching(next.chest());
            }
            Walker.State walking = walker.tick(player);
            if (walking == Walker.State.FAILED) {
                walker = null;
                deliveries.poll();
            }
            if (walking != Walker.State.ARRIVED) {
                return null;
            }
        }
        Walker.halt(player);
        walker = null;
        int before = Items.count(player, Items.item(next.item()));
        Interactions.container(player, next.chest(), "put", Items.item(next.item()), before);
        moved += before - Items.count(player, Items.item(next.item()));
        deliveries.poll();
        return null;
    }

    private static boolean bulk(String item) {
        return !SUPPLIES.contains(item) && new ItemStack(Items.item(item)).getMaxStackSize() > 1;
    }

    private void plan(AiPlayer player) {
        Set<String> items = new LinkedHashSet<>();
        for (int slot = 0; slot < CARRIED; slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (!stack.isEmpty() && !stack.isDamageableItem() && !stack.has(DataComponents.FOOD)) {
                items.add(Items.id(stack.getItem()));
            }
        }
        deliveries = new ArrayDeque<>();
        var known = Chests.known(player, memory);
        List<BlockPos> nearest = known.keySet().stream().map(Chests::position)
                .sorted(Comparator.comparingDouble(pos -> pos.distSqr(player.blockPosition()))).toList();
        Map<String, List<String>> targets = StorePlanner.chestsFor(items, known);
        targets.forEach((item, chests) -> {
            if (!chests.isEmpty()) {
                new ArrayList<>(chests).forEach(chest -> deliveries.add(new Delivery(item, Chests.position(chest))));
                return;
            }
            kept.add(item);
            if (bulk(item)) {
                nearest.forEach(chest -> deliveries.add(new Delivery(item, chest)));
            }
        });
    }
}
