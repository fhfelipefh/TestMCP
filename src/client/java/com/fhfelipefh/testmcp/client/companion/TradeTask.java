package com.fhfelipefh.testmcp.client.companion;

import net.minecraft.world.inventory.ContainerInput;
import com.fhfelipefh.testmcp.mcp.ToolResult;
import com.fhfelipefh.testmcp.path.Cell;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.MerchantOffer;

import java.util.Comparator;
import java.util.HashSet;
import java.util.Set;

public class TradeTask implements Task {

    private static final double RADIUS = 32;
    private static final double NEAR = 2.5;
    private static final int TRADES = 64;

    private final Item item;
    private final boolean selling;
    private final int count;
    private final Set<Integer> visited = new HashSet<>();
    private AbstractVillager villager;
    private Walker walker;
    private int moved;
    private int start = -1;

    public TradeTask(Item item, boolean selling, int count) {
        this.item = item;
        this.selling = selling;
        this.count = count;
    }

    @Override
    public String describe() {
        return (selling ? "selling " : "buying ") + Items.id(item);
    }

    @Override
    public void resume() {
        walker = null;
    }

    @Override
    public ToolResult tick(AiPlayer player) {
        int held = Items.count(player, item);
        if (start < 0) {
            start = held;
            if (selling && held == 0) {
                return ToolResult.fail("You have no " + Items.id(item) + " to sell");
            }
        }
        moved = selling ? start - held : held - start;
        if (!selling && moved >= count) {
            return report(player);
        }
        if (villager == null || !villager.isAlive()) {
            villager = player.level().getEntitiesOfClass(AbstractVillager.class,
                            player.getBoundingBox().inflate(RADIUS),
                            found -> found.isAlive() && !found.isBaby() && !visited.contains(found.getId())
                                    && found.getOffers().stream().anyMatch(this::matches))
                    .stream().min(Comparator.comparingDouble(player::distanceTo)).orElse(null);
            walker = null;
            if (villager == null) {
                return report(player);
            }
        }
        if (player.distanceTo(villager) > NEAR) {
            if (walker == null) {
                Cell aim = new Cell(villager.getBlockX(), villager.getBlockY(), villager.getBlockZ());
                walker = new Walker(cell -> cell.distance(aim) <= NEAR - 0.5, aim);
            }
            Walker.State state = walker.tick(player);
            if (state != Walker.State.MOVING) {
                walker = null;
            }
            if (state == Walker.State.FAILED) {
                visited.add(villager.getId());
                villager = null;
            }
            return null;
        }
        Walker.halt(player);
        deal(player);
        visited.add(villager.getId());
        villager = null;
        return null;
    }

    private boolean matches(MerchantOffer offer) {
        if (offer.isOutOfStock()) {
            return false;
        }
        return selling ? offer.getCostA().is(holder -> holder.value() == item)
                && offer.getResult().is(holder -> holder.value() == Items.item("emerald"))
                : offer.getResult().is(holder -> holder.value() == item)
                && offer.getCostA().is(holder -> holder.value() == Items.item("emerald"));
    }

    private void deal(AiPlayer player) {
        Hands.useEntity(player, villager.getId(), false, null);
        if (!(player.containerMenu instanceof MerchantMenu menu)) {
            return;
        }
        for (int index = 0; index < menu.getOffers().size(); index++) {
            if (!matches(menu.getOffers().get(index))) {
                continue;
            }
            for (int times = 0; times < TRADES; times++) {
                int before = Items.count(player, item);
                if (!selling && before - start >= count || menu.getOffers().get(index).isOutOfStock()
                        || !exchange(player, menu, index) || Items.count(player, item) == before) {
                    break;
                }
            }
        }
        for (int slot = 0; slot < 2; slot++) {
            ItemStack left = menu.getSlot(slot).getItem();
            if (!left.isEmpty()) {
                menu.quickMoveStack(player, slot);
            }
        }
        player.closeContainer();
    }

    private static boolean exchange(AiPlayer player, MerchantMenu menu, int index) {
        menu.setSelectionHint(index);
        menu.tryMoveItems(index);
        if (!menu.getSlot(2).hasItem()) {
            return false;
        }
        menu.clicked(2, 0, ContainerInput.PICKUP, player);
        ItemStack carried = menu.getCarried();
        player.getInventory().add(carried);
        menu.setCarried(carried.isEmpty() ? ItemStack.EMPTY : carried);
        menu.broadcastChanges();
        return true;
    }

    private ToolResult report(AiPlayer player) {
        String emeralds = ", now with " + Items.count(player, Items.item("emerald")) + " emeralds";
        if (moved <= 0) {
            return ToolResult.fail("No villager nearby would " + (selling ? "buy " : "sell ") + Items.id(item)
                    + (selling ? " for that amount" : " for the emeralds you have"));
        }
        return ToolResult.ok((selling ? "Sold " : "Bought ") + moved + " " + Items.id(item) + emeralds);
    }
}
