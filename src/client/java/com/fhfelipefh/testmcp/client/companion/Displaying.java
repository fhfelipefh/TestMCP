package com.fhfelipefh.testmcp.client.companion;

import com.fhfelipefh.testmcp.blueprint.Display;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

final class Displaying {

    private Displaying() {
    }

    static List<Display> read(ServerLevel level, BlockPos low, BlockPos high) {
        AABB area = new AABB(Vec3.atLowerCornerOf(low), Vec3.atLowerCornerOf(high).add(1, 1, 1));
        List<Display> displays = new ArrayList<>();
        for (Entity entity : level.getEntities((Entity) null, area,
                found -> found instanceof ItemFrame || found instanceof ArmorStand)) {
            BlockPos pos = entity.blockPosition();
            List<String> items = new ArrayList<>();
            if (entity instanceof ArmorStand stand) {
                Display.SLOTS.forEach(slot -> items.add(name(stand.getItemBySlot(EquipmentSlot.byName(slot)))));
            } else {
                items.add(name(((ItemFrame) entity).getItem()));
            }
            displays.add(new Display(pos.getX(), pos.getY(), pos.getZ(), Items.id(entity),
                    entity.getDirection().getSerializedName(), Math.floorMod(Math.round(entity.getYRot()), 360),
                    items));
        }
        return displays;
    }

    private static String name(ItemStack stack) {
        return stack.isEmpty() ? "" : Items.id(stack.getItem());
    }

    private static BlockPos position(Site site, Display display) {
        return site.corner().offset(display.x(), display.y(), display.z());
    }

    private static Optional<Entity> find(ServerLevel level, BlockPos pos, Display display) {
        return level.getEntities((Entity) null, new AABB(pos),
                entity -> Items.id(entity).equals(display.kind()) && entity.blockPosition().equals(pos)
                        && (display.stand()
                        || entity.getDirection().getSerializedName().equals(display.facing()))).stream().findFirst();
    }

    static List<String> missing(ServerLevel level, Site site) {
        List<String> missing = new ArrayList<>();
        for (Display display : site.schematic().displays()) {
            BlockPos pos = position(site, display);
            Optional<Entity> found = find(level, pos, display);
            boolean right = found.isPresent() && read(level, pos, pos).stream()
                    .anyMatch(there -> there.kind().equals(display.kind()) && there.items().equals(display.items()));
            if (!right) {
                missing.add(display.kind() + " at " + pos.toShortString());
            }
        }
        return missing;
    }

    static Map<Item, Integer> needs(ServerLevel level, Site site) {
        Map<Item, Integer> needs = new LinkedHashMap<>();
        for (Display display : site.schematic().displays()) {
            Optional<Entity> found = find(level, position(site, display), display);
            if (found.isEmpty()) {
                needs.merge(Items.item(display.kind()), 1, Integer::sum);
                display.items().stream().filter(item -> !item.isEmpty())
                        .forEach(item -> needs.merge(Items.item(item), 1, Integer::sum));
            }
        }
        return needs;
    }

    static void place(AiPlayer player, Site site, Set<String> skipped) {
        for (Display display : site.schematic().displays()) {
            BlockPos pos = position(site, display);
            if (find(player.level(), pos, display).isEmpty() && hold(player, display.kind(), skipped)) {
                Direction face = display.stand() ? Direction.UP : Direction.byName(display.facing());
                BlockPos support = pos.relative(face.getOpposite());
                if (display.stand()) {
                    Placing.face(player, display.yaw() + 180, 0);
                }
                Vec3 point = Vec3.atCenterOf(support).add(face.getStepX() * 0.5, face.getStepY() * 0.5,
                        face.getStepZ() * 0.5);
                player.gameMode.useItemOn(player, player.level(), player.getMainHandItem(),
                        InteractionHand.MAIN_HAND, new BlockHitResult(point, face, support, false));
            }
            find(player.level(), pos, display).ifPresentOrElse(entity -> fill(player, entity, display, skipped),
                    () -> skipped.add(display.kind() + " at " + pos.toShortString()));
        }
    }

    private static void fill(AiPlayer player, Entity entity, Display display, Set<String> skipped) {
        for (int index = 0; index < display.items().size(); index++) {
            String item = display.items().get(index);
            boolean empty = entity instanceof ArmorStand stand
                    ? stand.getItemBySlot(EquipmentSlot.byName(Display.SLOTS.get(index))).isEmpty()
                    : ((ItemFrame) entity).getItem().isEmpty();
            if (!item.isEmpty() && empty && hold(player, item, skipped)) {
                player.interactOn(entity, InteractionHand.MAIN_HAND, entity.position());
            }
        }
    }

    private static boolean hold(AiPlayer player, String id, Set<String> skipped) {
        Item item = Items.item(id);
        if (player.gameMode.isCreative() && Items.count(player, item) == 0) {
            player.getInventory().setItem(player.getInventory().getSelectedSlot(), new ItemStack(item));
        }
        if (Items.hold(player, stack -> stack.is(holder -> holder.value() == item))) {
            return true;
        }
        for (EquipmentSlot slot : List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS,
                EquipmentSlot.FEET, EquipmentSlot.OFFHAND)) {
            ItemStack worn = player.getItemBySlot(slot);
            if (worn.getItem() == item) {
                ItemStack held = player.getMainHandItem();
                player.setItemSlot(slot, ItemStack.EMPTY);
                player.setItemInHand(InteractionHand.MAIN_HAND, worn);
                if (!held.isEmpty()) {
                    player.getInventory().add(held);
                }
                return true;
            }
        }
        skipped.add(id);
        return false;
    }
}
