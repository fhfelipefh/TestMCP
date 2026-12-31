package com.fhfelipefh.testmcp.client.companion;

import com.fhfelipefh.testmcp.mcp.ToolResult;
import com.fhfelipefh.testmcp.trigger.ChestMemory;
import com.fhfelipefh.testmcp.trigger.PlaceStore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.crafting.BrewingInput;
import net.minecraft.world.item.crafting.BrewingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public class BrewTask implements Task {

    private static final int STAND_SCAN = 4;
    private static final int STEP_TICKS = 900;
    private static final int BOTTLES = 3;
    private static final int INGREDIENT = 3;
    private static final int FUEL = 4;

    private record Step(ItemStack reagent, ItemStack result) {
    }

    private record Node(ItemStack potion, List<Step> steps) {
    }

    private final String potion;
    private final String form;
    private final int count;
    private final ChestMemory memory;
    private final PlaceStore places;
    private final Set<String> fetched = new HashSet<>();
    private List<Step> steps;
    private Task errand;
    private BlockPos stand;
    private int step;
    private int ticks;
    private boolean loaded;

    public BrewTask(String potion, String form, int count, ChestMemory memory, PlaceStore places) {
        this.potion = potion.contains(":") ? potion : "minecraft:" + potion;
        this.form = form.contains(":") ? form : "minecraft:" + form;
        this.count = Math.clamp(count, 1, BOTTLES);
        this.memory = memory;
        this.places = places;
    }

    @Override
    public String describe() {
        return "brewing " + potion + (errand != null ? ", " + errand.describe()
                : steps == null ? "" : ", step " + (step + 1) + " of " + steps.size());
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
            return result.error() ? ToolResult.fail("To brew " + potion + ": " + result.text()) : null;
        }
        if (steps == null) {
            Optional<List<Step>> found = plan(player);
            if (found.isEmpty()) {
                return ToolResult.fail("No brewing recipe makes " + form + " of " + potion);
            }
            steps = found.get();
        }
        return stand == null ? prepare(player) : brew(player);
    }

    private Optional<List<Step>> plan(AiPlayer player) {
        List<BrewingRecipe> recipes = new ArrayList<>();
        for (RecipeHolder<?> holder : player.level().getServer().getRecipeManager().getRecipes()) {
            if (holder.value() instanceof BrewingRecipe brewing) {
                recipes.add(brewing);
            }
        }
        ArrayDeque<Node> open = new ArrayDeque<>();
        Set<String> seen = new HashSet<>();
        ItemStack water = PotionContents.createItemStack(Items.item("potion"), Potions.WATER);
        open.add(new Node(water, List.of()));
        while (!open.isEmpty()) {
            Node node = open.poll();
            if (name(node.potion()).equals(form + " " + potion)) {
                return Optional.of(node.steps());
            }
            for (BrewingRecipe recipe : recipes) {
                Optional<ItemStack> reagent = recipe.getReagent().ingredient().items().findFirst()
                        .map(item -> new ItemStack(item.value()));
                if (reagent.isEmpty()) {
                    continue;
                }
                BrewingInput input = new BrewingInput(node.potion(), reagent.get());
                if (!recipe.matches(input)) {
                    continue;
                }
                ItemStack result = recipe.assemble(input);
                if (seen.add(name(result))) {
                    List<Step> path = new ArrayList<>(node.steps());
                    path.add(new Step(reagent.get(), result));
                    open.add(new Node(result, path));
                }
            }
        }
        return Optional.empty();
    }

    private static String name(ItemStack stack) {
        String contents = Optional.ofNullable(stack.get(DataComponents.POTION_CONTENTS))
                .flatMap(PotionContents::potion).flatMap(Holder::unwrapKey)
                .map(key -> key.identifier().toString()).orElse("");
        return Items.id(stack.getItem()) + " " + contents;
    }

    private static int waterBottles(AiPlayer player) {
        int found = 0;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            if (name(player.getInventory().getItem(slot)).equals("minecraft:potion minecraft:water")) {
                found += player.getInventory().getItem(slot).getCount();
            }
        }
        return found;
    }

    private ToolResult prepare(AiPlayer player) {
        for (Step planned : steps) {
            String reagent = Items.id(planned.reagent().getItem());
            int needed = (int) steps.stream().filter(other -> other.reagent().is(planned.reagent().getItem()))
                    .count();
            if (Items.count(player, planned.reagent().getItem()) < needed) {
                return fetch(reagent, needed);
            }
        }
        if (Items.count(player, Items.item("blaze_powder")) == 0) {
            return fetch("minecraft:blaze_powder", 1);
        }
        if (waterBottles(player) < count) {
            if (Items.count(player, Items.item("glass_bottle")) == 0) {
                return fetch("minecraft:glass_bottle", count - waterBottles(player));
            }
            errand = BucketTask.bottle();
            return null;
        }
        stand = find(player).orElse(null);
        if (stand == null) {
            if (Items.count(player, Items.item("brewing_stand")) == 0) {
                return fetch("minecraft:brewing_stand", 1);
            }
            Toolsmith.placeStation(player, "brewing_stand");
            stand = find(player).orElse(null);
            return stand == null ? ToolResult.fail("No room for a brewing stand") : null;
        }
        return null;
    }

    private ToolResult fetch(String item, int needed) {
        if (!fetched.add(item)) {
            return ToolResult.fail("Still missing " + item + " to brew " + potion);
        }
        errand = new MakeTask(item, needed, memory, places);
        return null;
    }

    private static Optional<BlockPos> find(AiPlayer player) {
        BlockPos origin = player.blockPosition();
        return BlockPos.betweenClosedStream(origin.offset(-STAND_SCAN, -2, -STAND_SCAN),
                        origin.offset(STAND_SCAN, 2, STAND_SCAN))
                .filter(pos -> player.level().getBlockState(pos).is(Blocks.BREWING_STAND))
                .map(BlockPos::immutable).findFirst();
    }

    private ToolResult brew(AiPlayer player) {
        if (!(player.level().getBlockEntity(stand) instanceof BrewingStandBlockEntity entity)) {
            return ToolResult.fail("The brewing stand is gone");
        }
        Step current = steps.get(step);
        if (!loaded) {
            if (step == 0 && !load(player, entity)) {
                return ToolResult.fail("The brewing stand is busy");
            }
            entity.setItem(INGREDIENT, take(player, Items.id(current.reagent().getItem())));
            if (entity.getItem(FUEL).isEmpty()) {
                entity.setItem(FUEL, take(player, "minecraft:blaze_powder"));
            }
            entity.setChanged();
            loaded = true;
            ticks = 0;
            return null;
        }
        if (!name(entity.getItem(0)).equals(name(current.result()))) {
            return ++ticks > STEP_TICKS ? ToolResult.fail("Brewing did not finish") : null;
        }
        loaded = false;
        if (++step < steps.size()) {
            return null;
        }
        for (int slot = 0; slot < count; slot++) {
            ItemStack made = entity.removeItemNoUpdate(slot);
            if (!player.getInventory().add(made)) {
                return ToolResult.fail("Inventory full, the potions stay in the stand");
            }
        }
        entity.setChanged();
        return ToolResult.ok("Brewed " + count + " " + form + " of " + potion);
    }

    private boolean load(AiPlayer player, BrewingStandBlockEntity entity) {
        for (int slot = 0; slot <= INGREDIENT; slot++) {
            if (!entity.getItem(slot).isEmpty()) {
                return false;
            }
        }
        int placed = 0;
        for (int index = 0; index < player.getInventory().getContainerSize() && placed < count; index++) {
            while (placed < count && name(player.getInventory().getItem(index))
                    .equals("minecraft:potion minecraft:water")) {
                entity.setItem(placed++, player.getInventory().getItem(index).split(1));
            }
        }
        return placed == count;
    }

    private static ItemStack take(AiPlayer player, String id) {
        for (int index = 0; index < player.getInventory().getContainerSize(); index++) {
            ItemStack stack = player.getInventory().getItem(index);
            if (!stack.isEmpty() && Items.id(stack.getItem()).equals(id)) {
                return stack.split(1);
            }
        }
        return ItemStack.EMPTY;
    }
}
