package com.fhfelipefh.testmcp.client.companion;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.item.crafting.SmithingTransformRecipe;
import net.minecraft.world.item.crafting.StonecutterRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.Item;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import com.fhfelipefh.testmcp.trigger.PlaceStore;
import com.fhfelipefh.testmcp.craft.CraftPlanner;
import com.fhfelipefh.testmcp.mcp.ToolResult;
import com.fhfelipefh.testmcp.trigger.ChestMemory;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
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
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public class MakeTask implements Task {

    private static final int MAX_STEPS = 64;
    private static final int SCAN = 24;
    private static final int SEARCH_RADIUS = 256;
    private static final int STATION = 4;
    private static final int SMELT_TICKS = 220;
    private static final double REACH = 5.0;
    private static final String STONECUTTER = "minecraft:stonecutter";
    private static final String SMITHING = "minecraft:smithing_table";

    private final String item;
    private final int count;
    private final ChestMemory memory;
    private final PlaceStore places;
    private final Set<String> searched = new HashSet<>();
    private Task search;
    private String sought;
    private CraftPlanner planner;
    private CraftPlanner.Step step;
    private Task errand;
    private boolean roaming = true;
    private Walker walker;
    private BlockPos furnace;
    private int ticks;
    private int done;
    private final StringBuilder notes = new StringBuilder();

    public MakeTask(String item, int count, ChestMemory memory) {
        this(item, count, memory, null);
    }

    public MakeTask(String item, int count, ChestMemory memory, PlaceStore places) {
        this.places = places;
        this.item = item;
        this.count = count;
        this.memory = memory;
    }

    @Override
    public String describe() {
        return "making " + count + " " + item + (search != null ? ", " + search.describe() : step == null ? ""
                : ", " + step.kind() + " " + step.count() + " " + step.item());
    }

    @Override
    public void resume() {
        walker = null;
        if (errand != null) {
            errand.resume();
        }
        if (search != null) {
            search.resume();
        }
    }

    @Override
    public ToolResult tick(AiPlayer player) {
        if (search != null) {
            ToolResult result = search.tick(player);
            if (result == null) {
                return null;
            }
            if (result.error()) {
                return ToolResult.fail("Looked for " + sought + " to make " + item + ". " + result.text());
            }
            notes.append(result.text()).append("; ");
            search = null;
            planner = null;
            Walker.halt(player);
        }
        if (step == null) {
            if (Items.count(player, Items.item(item)) >= count) {
                return ToolResult.ok("Have " + count + " " + item + ". " + notes);
            }
            if (done >= MAX_STEPS) {
                return ToolResult.fail("Too many steps. " + notes);
            }
            Optional<List<CraftPlanner.Step>> plan = plan(player);
            if (plan.isEmpty() || plan.get().isEmpty()) {
                if (lookFurther(player)) {
                    return null;
                }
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

    MakeTask stayingNear() {
        roaming = false;
        return this;
    }

    private boolean lookFurther(AiPlayer player) {
        Set<String> everywhere = new HashSet<>(CraftPlanner.gatherable());
        Map<String, List<CraftPlanner.Recipe>> recipes = recipes(player);
        Set<String> near = nearbyBlocks(player);
        everywhere.addAll(near);
        Optional<CraftPlanner.Step> missing = new CraftPlanner(wanted -> recipes.getOrDefault(wanted, List.of()),
                everywhere).plan(item, count, world(player)).flatMap(steps -> steps.stream()
                .filter(planned -> planned.kind() == CraftPlanner.Kind.FELL && !near.contains(planned.item())
                        || planned.kind() == CraftPlanner.Kind.MINE && !near.contains(planned.detail()))
                .findFirst());
        if (!roaming || places == null || missing.isEmpty()) {
            return false;
        }
        boolean tree = missing.get().kind() == CraftPlanner.Kind.FELL;
        sought = tree ? "log" : missing.get().detail();
        if (!searched.add(sought)) {
            return false;
        }
        search = SearchTask.any(sought, tree ? CraftPlanner.logs() : Set.of(sought), SEARCH_RADIUS, places);
        return true;
    }

    private Optional<List<CraftPlanner.Step>> plan(AiPlayer player) {
        if (planner == null) {
            Map<String, List<CraftPlanner.Recipe>> recipes = recipes(player);
            planner = new CraftPlanner(wanted -> recipes.getOrDefault(wanted, List.of()), nearbyBlocks(player));
        }
        return planner.plan(item, count, world(player));
    }

    private CraftPlanner.World world(AiPlayer player) {
        List<CraftPlanner.Chest> known = Chests.known(player, memory).entrySet().stream()
                .map(entry -> new CraftPlanner.Chest(entry.getKey(), entry.getValue())).toList();
        return new CraftPlanner.World(Items.contents(player), known,
                near(player, Blocks.CRAFTING_TABLE).isPresent(), near(player, Blocks.FURNACE).isPresent(),
                Stream.of(Blocks.STONECUTTER, Blocks.SMITHING_TABLE)
                        .filter(block -> near(player, block).isPresent())
                        .map(block -> BuiltInRegistries.BLOCK.getKey(block).toString()).collect(Collectors.toSet()));
    }

    private static Set<String> nearbyBlocks(AiPlayer player) {
        BlockPos origin = player.blockPosition();
        Set<String> blocks = new HashSet<>();
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-SCAN, -SCAN, -SCAN),
                origin.offset(SCAN, SCAN, SCAN))) {
            if (player.level().hasChunkAt(pos) && !player.level().getBlockState(pos).isAir()) {
                if (FarmTask.ripe(player, pos)) {
                    blocks.add(CraftPlanner.RIPE + FarmTask.produce(player, pos));
                }
                blocks.add(BuiltInRegistries.BLOCK.getKey(player.level().getBlockState(pos).getBlock()).toString()
                        .replace("minecraft:deepslate_", "minecraft:"));
            }
        }
        player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(HarvestTask.RANGE),
                        entity -> HarvestTask.fair(entity) && CraftPlanner.prey().contains(Items.id(entity)))
                .forEach(entity -> blocks.add(Items.id(entity)));
        return blocks;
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
        for (RecipeHolder<?> holder : player.level().getServer().getRecipeManager().getRecipes()) {
            if (holder.value() instanceof StonecutterRecipe cutting) {
                cutting.input().items().findFirst().ifPresent(input -> {
                    ItemStack result = cutting.assemble(new SingleRecipeInput(new ItemStack(input.value())));
                    recipes.computeIfAbsent(Items.id(result.getItem()), ignored -> new ArrayList<>())
                            .add(new CraftPlanner.Recipe(result.getCount(), false, false,
                                    List.of(Recipes.ids(cutting.input())), STONECUTTER));
                });
            } else if (holder.value() instanceof SmithingTransformRecipe smithing) {
                List<Ingredient> parts = Stream.of(smithing.templateIngredient(),
                        Optional.of(smithing.baseIngredient()), smithing.additionIngredient())
                        .flatMap(Optional::stream).toList();
                ItemStack result = smithing.assemble(new SmithingRecipeInput(sample(smithing.templateIngredient()),
                        sample(Optional.of(smithing.baseIngredient())), sample(smithing.additionIngredient())));
                if (!result.isEmpty()) {
                    recipes.computeIfAbsent(Items.id(result.getItem()), ignored -> new ArrayList<>())
                            .add(new CraftPlanner.Recipe(1, false, false,
                                    parts.stream().map(Recipes::ids).toList(), SMITHING));
                }
            }
        }
        return recipes;
    }

    private static ItemStack sample(Optional<Ingredient> ingredient) {
        return ingredient.flatMap(found -> found.items().findFirst())
                .map(holder -> new ItemStack(holder.value())).orElse(ItemStack.EMPTY);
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
            case HUNT -> hunt(player);
            case REAP -> reap(player);
            case SIFT -> sift(player);
            case SMELT -> smelt(player);
            case CRAFT -> craft(player);
        };
    }

    private ToolResult take(AiPlayer player) {
        BlockPos chest = Chests.position(step.detail());
        if (player.getEyePosition().distanceTo(Vec3.atCenterOf(chest)) > REACH) {
            if (walker == null) {
                walker = BreakTask.reaching(chest);
            }
            Walker.State walking = walker.tick(player);
            if (walking != Walker.State.ARRIVED) {
                return walking == Walker.State.FAILED ? ToolResult.fail("cannot reach the chest") : null;
            }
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

    private ToolResult hunt(AiPlayer player) {
        if (errand == null) {
            errand = new HarvestTask(step.detail(), step.item(), Items.count(player, Items.item(step.item()))
                    + step.count());
        }
        return errand.tick(player);
    }

    private ToolResult reap(AiPlayer player) {
        if (errand == null) {
            errand = new FarmTask(memory, places);
        }
        return errand.tick(player);
    }

    private ToolResult sift(AiPlayer player) {
        if (errand == null) {
            errand = new SiftTask(Items.count(player, Items.item(step.item())) + step.count(), memory, places);
        }
        return errand.tick(player);
    }

    private ToolResult craft(AiPlayer player) {
        if (!step.detail().isEmpty()) {
            return work(player);
        }
        if (near(player, Blocks.CRAFTING_TABLE).isEmpty()
                && Items.count(player, Items.item("crafting_table")) > 0) {
            Toolsmith.placeStation(player, "crafting_table");
        }
        return Interactions.craft(player, Items.item(step.item()), step.count());
    }

    private ToolResult work(AiPlayer player) {
        Block station = Items.block(step.detail());
        if (near(player, station).isEmpty()) {
            Toolsmith.placeStation(player, step.detail());
        }
        if (near(player, station).isEmpty()) {
            return ToolResult.fail("no room for a " + step.detail());
        }
        Item wanted = Items.item(step.item());
        int made = 0;
        while (made < step.count()) {
            int output = step.detail().equals(STONECUTTER) ? Recipes.cut(player, wanted)
                    : Recipes.smith(player, wanted);
            if (output == 0) {
                return ToolResult.fail("missing ingredients");
            }
            made += output;
        }
        return ToolResult.ok("made");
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
