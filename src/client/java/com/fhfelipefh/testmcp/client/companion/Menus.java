package com.fhfelipefh.testmcp.client.companion;

import net.minecraft.world.inventory.BeaconMenu;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.resources.Identifier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.Holder;
import java.util.Optional;
import com.fhfelipefh.testmcp.mcp.ToolResult;
import java.util.Locale;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.MerchantOffer;

public final class Menus {

    private Menus() {
    }

    public static ToolResult read(AiPlayer player) {
        AbstractContainerMenu menu = player.containerMenu;
        StringBuilder text = new StringBuilder(menu == player.inventoryMenu ? "Own inventory"
                : menu.getClass().getSimpleName()).append(". Slots:");
        for (Slot slot : menu.slots) {
            if (slot.hasItem()) {
                text.append(' ').append(slot.index).append('=').append(describe(slot.getItem()));
            }
        }
        text.append(". Total slots ").append(menu.slots.size()).append(". Cursor: ")
                .append(menu.getCarried().isEmpty() ? "empty" : describe(menu.getCarried()));
        if (menu instanceof MerchantMenu merchant) {
            int index = 0;
            for (MerchantOffer offer : merchant.getOffers()) {
                text.append(". Trade ").append(index++).append(": ").append(describe(offer.getCostA()))
                        .append(offer.getCostB().isEmpty() ? "" : " + " + describe(offer.getCostB()))
                        .append(" for ").append(describe(offer.getResult()))
                        .append(offer.isOutOfStock() ? " (sold out)" : "");
            }
        }
        if (menu instanceof EnchantmentMenu enchanting) {
            text.append(". Enchant costs: ").append(enchanting.costs[0]).append(' ').append(enchanting.costs[1])
                    .append(' ').append(enchanting.costs[2]);
        }
        return ToolResult.ok(text.toString());
    }

    public static ToolResult click(AiPlayer player, int slot, int button, String mode) {
        AbstractContainerMenu menu = player.containerMenu;
        if (slot != AbstractContainerMenu.SLOT_CLICKED_OUTSIDE && (slot < 0 || slot >= menu.slots.size())) {
            return ToolResult.fail("No slot " + slot);
        }
        ContainerInput input = ContainerInput.valueOf(mode.isEmpty() ? "PICKUP" : mode.toUpperCase(Locale.ROOT));
        menu.clicked(slot, button, input, player);
        menu.broadcastChanges();
        return read(player);
    }

    public static ToolResult button(AiPlayer player, int id) {
        if (!player.containerMenu.clickMenuButton(player, id)) {
            return ToolResult.fail("That button did nothing");
        }
        player.containerMenu.broadcastChanges();
        return read(player);
    }

    public static ToolResult trade(AiPlayer player, int index) {
        if (!(player.containerMenu instanceof MerchantMenu merchant)) {
            return ToolResult.fail("No villager trade menu is open");
        }
        if (index < 0 || index >= merchant.getOffers().size()) {
            return ToolResult.fail("No trade " + index);
        }
        merchant.setSelectionHint(index);
        merchant.tryMoveItems(index);
        if (!merchant.getSlot(2).hasItem()) {
            return ToolResult.fail("You cannot pay for that trade");
        }
        merchant.clicked(2, 0, ContainerInput.QUICK_MOVE, player);
        merchant.broadcastChanges();
        return read(player);
    }

    public static ToolResult rename(AiPlayer player, String name) {
        if (!(player.containerMenu instanceof AnvilMenu anvil)) {
            return ToolResult.fail("No anvil is open");
        }
        anvil.setItemName(name);
        anvil.broadcastChanges();
        return read(player);
    }

    public static ToolResult beacon(AiPlayer player, String effects) {
        if (!(player.containerMenu instanceof BeaconMenu beacon)) {
            return ToolResult.fail("No beacon is open");
        }
        String[] names = effects.split(",");
        if (!beacon.updateEffects(effect(names[0]), names.length > 1 ? effect(names[1]) : Optional.empty())) {
            return ToolResult.fail("Put a payment item in the beacon and use an effect its level allows");
        }
        return ToolResult.ok("Beacon set to " + effects);
    }

    private static Optional<Holder<MobEffect>> effect(String name) {
        String id = name.trim();
        return BuiltInRegistries.MOB_EFFECT.get(Identifier.parse(id.contains(":") ? id : "minecraft:" + id))
                .map(found -> found);
    }

    public static ToolResult close(AiPlayer player) {
        player.closeContainer();
        return ToolResult.ok("Closed");
    }

    private static String describe(ItemStack stack) {
        return Items.id(stack.getItem()) + "x" + stack.getCount();
    }
}
