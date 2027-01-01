package com.fhfelipefh.testmcp.client.companion;

import net.minecraft.world.level.Level;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;

final class FireWard {

    private FireWard() {
    }

    static boolean carried(AiPlayer player) {
        return player.getInventory().hasAnyMatching(FireWard::ward);
    }

    static boolean covered(AiPlayer player) {
        return player.level().dimension() != Level.NETHER || player.gameMode.isCreative()
                || player.hasEffect(MobEffects.FIRE_RESISTANCE) || player.getInventory().hasAnyMatching(FireWard::ward);
    }

    static boolean drinking(AiPlayer player) {
        if (player.hasEffect(MobEffects.FIRE_RESISTANCE)) {
            return false;
        }
        if (player.isUsingItem() && ward(player.getUseItem())) {
            return true;
        }
        if (!Items.hold(player, FireWard::ward)) {
            return false;
        }
        player.gameMode.useItem(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
        return player.isUsingItem();
    }

    private static boolean ward(ItemStack stack) {
        PotionContents contents = stack.get(DataComponents.POTION_CONTENTS);
        return stack.is(holder -> holder.value() == Items.item("potion")) && contents != null
                && (contents.is(Potions.FIRE_RESISTANCE) || contents.is(Potions.LONG_FIRE_RESISTANCE));
    }
}
