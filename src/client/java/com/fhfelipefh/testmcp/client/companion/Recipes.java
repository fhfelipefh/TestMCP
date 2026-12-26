package com.fhfelipefh.testmcp.client.companion;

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
