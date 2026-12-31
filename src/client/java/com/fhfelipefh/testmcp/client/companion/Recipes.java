package com.fhfelipefh.testmcp.client.companion;

import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.item.crafting.SmithingTransformRecipe;
import net.minecraft.world.item.crafting.StonecutterRecipe;
import net.minecraft.world.entity.player.Inventory;
import java.util.stream.Collectors;
import java.util.Set;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.SingleItemRecipe;
import com.fhfelipefh.testmcp.scenario.RecipeScenario;
import net.minecraft.core.Holder;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Prediction;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

public final class Recipes {

    public record Recipe(String id, CraftingRecipe recipe, int width, int height, List<Optional<Ingredient>> slots) {

        public boolean needsTable() {
            return width > 2 || height > 2;
        }

        public CraftingInput input(List<ItemStack> chosen) {
            return CraftingInput.of(width, height, chosen);
        }

        public ItemStack sample() {
            List<ItemStack> chosen = slots.stream().map(slot -> slot
                    .flatMap(ingredient -> ingredient.items().findFirst())
                    .map(Holder::value).map(ItemStack::new).orElse(ItemStack.EMPTY)).toList();
            return recipe.assemble(input(chosen));
        }
    }

    private Recipes() {
    }

    public static List<Recipe> crafting(MinecraftServer server) {
        List<Recipe> recipes = new ArrayList<>();
        for (RecipeHolder<?> holder : server.getRecipeManager().getRecipes()) {
            if (holder.value() instanceof CraftingRecipe crafting && !crafting.placementInfo().isImpossibleToPlace()) {
                recipes.add(describe(holder.id().identifier().toString(), crafting));
            }
        }
        return recipes;
    }

    private static Recipe describe(String id, CraftingRecipe crafting) {
        if (crafting instanceof ShapedRecipe shaped) {
            return new Recipe(id, crafting, shaped.getWidth(), shaped.getHeight(), shaped.getIngredients());
        }
        List<Optional<Ingredient>> slots = new ArrayList<>(crafting.placementInfo().ingredients().stream()
                .map(Optional::of).toList());
        int width = slots.size() > 4 ? 3 : 2;
        int height = slots.size() > 6 ? 3 : slots.size() > 2 ? 2 : 1;
        while (slots.size() < width * height) {
            slots.add(Optional.empty());
        }
        return new Recipe(id, crafting, width, height, slots);
    }

    public static List<RecipeScenario.Entry> entries(MinecraftServer server) {
        List<RecipeScenario.Entry> entries = new ArrayList<>();
        for (RecipeHolder<?> holder : server.getRecipeManager().getRecipes()) {
            String id = holder.id().identifier().toString();
            if (holder.value() instanceof CraftingRecipe crafting && !crafting.placementInfo().isImpossibleToPlace()) {
                Recipe recipe = describe(id, crafting);
                add(entries, id, recipe.sample(), recipe.slots().stream().flatMap(Optional::stream).toList());
            } else if (holder.value() instanceof SingleItemRecipe single) {
                single.input().items().findFirst().ifPresent(item -> add(entries, id,
                        single.assemble(new SingleRecipeInput(new ItemStack(item.value()))), List.of(single.input())));
            }
        }
        return entries;
    }

    private static void add(List<RecipeScenario.Entry> entries, String id, ItemStack result,
                            List<Ingredient> ingredients) {
        List<Set<String>> slots = ingredients.stream().map(ingredient -> ingredient.items()
                .map(holder -> Items.id(holder.value())).collect(Collectors.toSet())).toList();
        if (!result.isEmpty() && slots.stream().noneMatch(Set::isEmpty)) {
            entries.add(new RecipeScenario.Entry(id, Items.id(result.getItem()), slots));
        }
    }

    static Set<String> ids(Ingredient ingredient) {
        return ingredient.items().map(holder -> Items.id(holder.value())).collect(Collectors.toSet());
    }

    static int cut(AiPlayer player, Item wanted) {
        Inventory inventory = player.getInventory();
        for (RecipeHolder<?> holder : player.level().getServer().getRecipeManager().getRecipes()) {
            if (!(holder.value() instanceof StonecutterRecipe cutting)) {
                continue;
            }
            for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
                ItemStack stack = inventory.getItem(slot);
                if (stack.isEmpty() || !cutting.input().test(stack)) {
                    continue;
                }
                ItemStack result = cutting.assemble(new SingleRecipeInput(stack.copyWithCount(1)));
                if (result.getItem() == wanted) {
                    int count = result.getCount();
                    inventory.removeItem(slot, 1);
                    give(player, result);
                    return count;
                }
            }
        }
        return 0;
    }

    static int smith(AiPlayer player, Item wanted) {
        Inventory inventory = player.getInventory();
        for (RecipeHolder<?> holder : player.level().getServer().getRecipeManager().getRecipes()) {
            if (!(holder.value() instanceof SmithingTransformRecipe smithing)) {
                continue;
            }
            int template = find(inventory, smithing.templateIngredient());
            int base = find(inventory, Optional.of(smithing.baseIngredient()));
            int addition = find(inventory, smithing.additionIngredient());
            if (template < 0 || base < 0 || addition < 0) {
                continue;
            }
            ItemStack result = smithing.assemble(new SmithingRecipeInput(
                    inventory.getItem(template).copyWithCount(1), inventory.getItem(base).copyWithCount(1),
                    inventory.getItem(addition).copyWithCount(1)));
            if (result.getItem() == wanted) {
                inventory.removeItem(template, 1);
                inventory.removeItem(base, 1);
                inventory.removeItem(addition, 1);
                give(player, result);
                return 1;
            }
        }
        return 0;
    }

    private static int find(Inventory inventory, Optional<Ingredient> ingredient) {
        for (int slot = 0; ingredient.isPresent() && slot < inventory.getContainerSize(); slot++) {
            if (!inventory.getItem(slot).isEmpty() && ingredient.get().test(inventory.getItem(slot))) {
                return slot;
            }
        }
        return -1;
    }

    private static void give(AiPlayer player, ItemStack result) {
        if (!player.getInventory().add(result)) {
            player.drop(result, false, Prediction.SERVER_ONLY);
        }
    }

    public static boolean craftOnce(AiPlayer player, Recipe recipe, Item wanted, Level level) {
        int size = player.getInventory().getContainerSize();
        int[] used = new int[size];
        ItemStack[] chosen = new ItemStack[recipe.slots().size()];
        Arrays.fill(chosen, ItemStack.EMPTY);
        for (int index = 0; index < chosen.length; index++) {
            Optional<Ingredient> ingredient = recipe.slots().get(index);
            if (ingredient.isEmpty()) {
                continue;
            }
            for (int slot = 0; slot < size && chosen[index].isEmpty(); slot++) {
                ItemStack stack = player.getInventory().getItem(slot);
                if (stack.getCount() > used[slot] && ingredient.get().test(stack)) {
                    chosen[index] = stack.copyWithCount(1);
                    used[slot]++;
                }
            }
            if (chosen[index].isEmpty()) {
                return false;
            }
        }
        CraftingInput input = recipe.input(List.of(chosen));
        if (!recipe.recipe().matches(input, level)) {
            return false;
        }
        ItemStack result = recipe.recipe().assemble(input);
        if (result.getItem() != wanted) {
            return false;
        }
        for (int slot = 0; slot < size; slot++) {
            if (used[slot] > 0) {
                player.getInventory().removeItem(slot, used[slot]);
            }
        }
        if (!player.getInventory().add(result)) {
            player.drop(result, false, Prediction.SERVER_ONLY);
        }
        return true;
    }
}
