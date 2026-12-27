package com.fhfelipefh.testmcp.client.companion;

import com.fhfelipefh.testmcp.craft.CraftPlanner;
import com.fhfelipefh.testmcp.mcp.ToolResult;
import com.fhfelipefh.testmcp.trigger.ChestMemory;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public class MakeTask implements Task {

    private static final int MAX_STEPS = 64;
    private static final int SCAN = 24;
    private static final int STATION = 4;
    private static final int SMELT_TICKS = 220;
    private static final double REACH = 4.5;

    private final String item;
    private final int count;
    private final ChestMemory memory;
    private CraftPlanner planner;
    private CraftPlanner.Step step;
    private Task errand;
    private Walker walker;
    private BlockPos furnace;
    private int ticks;
    private int done;
    private final StringBuilder notes = new StringBuilder();

    public MakeTask(String item, int count, ChestMemory memory) {
        this.item = item;
        this.count = count;
        this.memory = memory;
    }

    @Override
    public String describe() {
        return "making " + count + " " + item + (step == null ? ""
                : ", " + step.kind() + " " + step.count() + " " + step.item());
    }

    @Override
    public void resume() {
        walker = null;
        if (errand != null) {
            errand.resume();
        }
    }

    @Override
    public ToolResult tick(AiPlayer player) {
        if (step == null) {
            if (Items.count(player, Items.item(item)) >= count) {
                return ToolResult.ok("Have " + count + " " + item + ". " + notes);
            }
            if (done >= MAX_STEPS) {
                return ToolResult.fail("Too many steps. " + notes);
            }
            Optional<List<CraftPlanner.Step>> plan = plan(player);
            if (plan.isEmpty() || plan.get().isEmpty()) {
                return ToolResult.fail("No way to get " + item + " from chests, nearby blocks or recipes. "
                        + Interactions.recipesOf(player, Items.item(item)) + " " + notes);
            }
            step = plan.get().getFirst();
            errand = null;
            walker = null;
            furnace = null;
            ticks = 0;
        }
        ToolResult result = run(player);
        if (result == null) {
            return null;
        }
        if (result.error() && step.kind() == CraftPlanner.Kind.TAKE) {
            memory.remember(player.level().getServer().getWorldData().getLevelName(), step.detail(), Map.of());
            done++;
            step = null;
            return null;
        }
        if (result.error()) {
            return ToolResult.fail(step.kind() + " " + step.item() + ": " + result.text() + ". " + notes);
        }
        notes.append(step.kind()).append(' ').append(step.count()).append(' ').append(step.item()).append("; ");
        done++;
        step = null;
        Walker.halt(player);
        return null;
    }

    private Optional<List<CraftPlanner.Step>> plan(AiPlayer player) {
        BlockPos origin = player.blockPosition();
        Set<String> blocks = new HashSet<>();
        Map<String, Map<String, Integer>> chests = new LinkedHashMap<>(
                memory.forWorld(player.level().getServer().getWorldData().getLevelName()));
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-SCAN, -SCAN, -SCAN),
                origin.offset(SCAN, SCAN, SCAN))) {
            if (!player.level().hasChunkAt(pos) || player.level().getBlockState(pos).isAir()) {
                continue;
            }
            blocks.add(BuiltInRegistries.BLOCK.getKey(player.level().getBlockState(pos).getBlock()).toString()
                    .replace("minecraft:deepslate_", "minecraft:"));
            Container container = ChestWatcher.containerAt(player.level(), pos);
            if (container != null && !(player.level().getBlockEntity(pos) instanceof AbstractFurnaceBlockEntity)) {
                Map<String, Integer> contents = new LinkedHashMap<>();
                for (int slot = 0; slot < container.getContainerSize(); slot++) {
                    ItemStack stack = container.getItem(slot);
                    if (!stack.isEmpty()) {
                        contents.merge(Items.id(stack.getItem()), stack.getCount(), Integer::sum);
                    }
                }
                chests.put(pos.getX() + ", " + pos.getY() + ", " + pos.getZ(), contents);
            }
        }
        List<CraftPlanner.Chest> known = chests.entrySet().stream()
                .map(entry -> new CraftPlanner.Chest(entry.getKey(), entry.getValue())).toList();
        if (planner == null) {
            Map<String, List<CraftPlanner.Recipe>> recipes = recipes(player);
            planner = new CraftPlanner(wanted -> recipes.getOrDefault(wanted, List.of()), blocks);
        }
        return planner.plan(item, count, new CraftPlanner.World(Items.contents(player), known,
                near(player, Blocks.CRAFTING_TABLE).isPresent(), near(player, Blocks.FURNACE).isPresent()));
    }

    private static Map<String, List<CraftPlanner.Recipe>> recipes(AiPlayer player) {
        Map<String, List<CraftPlanner.Recipe>> recipes = new HashMap<>();
        for (Recipes.Recipe recipe : Recipes.crafting(player.level().getServer())) {
            ItemStack result = recipe.sample();
            if (!result.isEmpty()) {
                List<Set<String>> slots = recipe.slots().stream().flatMap(Optional::stream)
                        .map(ingredient -> Recipes.ids(ingredient)).toList();
                recipes.computeIfAbsent(Items.id(result.getItem()), ignored -> new ArrayList<>())
                        .add(new CraftPlanner.Recipe(result.getCount(), recipe.needsTable(), false, slots));
            }
        }
        for (RecipeHolder<?> holder : player.level().getServer().getRecipeManager().getRecipes()) {
            if (holder.value() instanceof SmeltingRecipe smelting) {
                smelting.input().items().findFirst().ifPresent(input -> {
                    ItemStack result = smelting.assemble(new SingleRecipeInput(new ItemStack(input.value())));
                    recipes.computeIfAbsent(Items.id(result.getItem()), ignored -> new ArrayList<>())
                            .add(0, new CraftPlanner.Recipe(result.getCount(), false, true,
                                    List.of(Recipes.ids(smelting.input()))));
                });
            }
        }
        return recipes;
    }

    private static Optional<BlockPos> near(AiPlayer player, Block block) {
        BlockPos origin = player.blockPosition();
        return BlockPos.betweenClosedStream(origin.offset(-STATION, -3, -STATION),
                        origin.offset(STATION, 3, STATION))
                .filter(pos -> player.level().getBlockState(pos).is(block)).map(BlockPos::immutable).findFirst();
    }

    private ToolResult run(AiPlayer player) {
        return switch (step.kind()) {
            case TAKE -> take(player);
            case FELL, MINE -> gather(player);
            case SMELT -> smelt(player);
            case CRAFT -> craft(player);
        };
    }

    private ToolResult take(AiPlayer player) {
        String[] parts = step.detail().split(", ");
        BlockPos chest = new BlockPos(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]),
                Integer.parseInt(parts[2]));
        if (player.getEyePosition().distanceTo(Vec3.atCenterOf(chest)) > REACH) {
            if (walker == null) {
                walker = BreakTask.reaching(chest);
            }
            return walker.tick(player) == Walker.State.FAILED ? ToolResult.fail("cannot reach the chest") : null;
        }
        return Interactions.container(player, chest, "take", Items.item(step.item()), step.count());
    }

    private ToolResult gather(AiPlayer player) {
        if (errand == null) {
            errand = step.kind() == CraftPlanner.Kind.FELL ? new FellTask(step.count(), false)
                    : new MineTask(Items.block(step.detail()), step.count());
        }
        return errand.tick(player);
    }

    private ToolResult craft(AiPlayer player) {
        if (near(player, Blocks.CRAFTING_TABLE).isEmpty()
                && Items.count(player, Items.item("crafting_table")) > 0) {
            Toolsmith.placeStation(player, "crafting_table");
        }
        return Interactions.craft(player, Items.item(step.item()), step.count());
    }

    private ToolResult smelt(AiPlayer player) {
        if (furnace == null) {
            if (near(player, Blocks.FURNACE).isEmpty()) {
                Toolsmith.placeStation(player, "furnace");
            }
            Optional<BlockPos> found = near(player, Blocks.FURNACE);
            if (found.isEmpty()) {
                return ToolResult.fail("no room for a furnace");
            }
            furnace = found.get();
        }
        if (!(player.level().getBlockEntity(furnace) instanceof AbstractFurnaceBlockEntity entity)) {
            return ToolResult.fail("the furnace is gone");
        }
        ItemStack output = entity.getItem(2);
        if (!output.isEmpty() && Items.id(output.getItem()).equals(step.item()) && output.getCount() >= step.count()) {
            if (!player.getInventory().add(entity.removeItemNoUpdate(2))) {
                return ToolResult.fail("inventory full");
            }
            entity.setChanged();
            return ToolResult.ok("smelted");
        }
        if (ticks == 0) {
            if (!entity.getItem(0).isEmpty() || !output.isEmpty()) {
                return ToolResult.fail("the furnace is busy");
            }
            if (!load(player, entity, 0, step.detail(), step.count())) {
                return ToolResult.fail("missing " + step.detail());
            }
            String fuel = fuel(player);
            if (entity.getItem(1).isEmpty() && (fuel.isEmpty() || !load(player, entity, 1, fuel,
                    fuel.endsWith("coal") ? (step.count() + 7) / 8 : (step.count() * 2 + 2) / 3))) {
                return ToolResult.fail("missing fuel");
            }
        }
        return ticks++ > SMELT_TICKS * step.count() ? ToolResult.fail("smelting took too long") : null;
    }

    private static String fuel(AiPlayer player) {
        return Items.contents(player).keySet().stream()
                .filter(id -> id.endsWith("coal") || id.endsWith("_planks")).findFirst().orElse("");
    }

    private static boolean load(AiPlayer player, AbstractFurnaceBlockEntity entity, int slot, String id, int count) {
        int left = count;
        for (int index = 0; index < player.getInventory().getContainerSize() && left > 0; index++) {
            ItemStack stack = player.getInventory().getItem(index);
            if (!stack.isEmpty() && Items.id(stack.getItem()).equals(id)) {
                ItemStack moved = stack.split(Math.min(left, stack.getCount()));
                left -= moved.getCount();
                moved.grow(entity.getItem(slot).getCount());
                entity.setItem(slot, moved);
            }
        }
        entity.setChanged();
        return left < count;
    }
}
