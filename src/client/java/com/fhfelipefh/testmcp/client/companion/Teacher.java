package com.fhfelipefh.testmcp.client.companion;

import com.fhfelipefh.testmcp.trigger.Demonstration;
import com.google.gson.JsonObject;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class Teacher {

    private static final int CRAFT_PERIOD = 10;
    private static final int OPEN_GRACE = 5;

    private record Placing(BlockPos pos, Block block, BlockState before) {
    }

    private Demonstration demonstration;
    private final List<Placing> placing = new ArrayList<>();
    private final Map<Item, Integer> crafted = new HashMap<>();
    private BlockPos container;
    private Map<String, Integer> contents = Map.of();
    private int opened;
    private int ticks;

    public void register() {
        PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, entity) -> broke(player, state));
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (watched(source.getEntity()) && !(entity instanceof Player)) {
                demonstration.hunted(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString());
            }
        });
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            if (watched(player)) {
                interact((ServerPlayer) player, hit.getBlockPos().immutable(),
                        hit.getBlockPos().relative(hit.getDirection()), player.getItemInHand(hand));
            }
            return InteractionResult.PASS;
        });
        ServerTickEvents.END_SERVER_TICK.register(this::tick);
    }

    public synchronized boolean learning() {
        return demonstration != null;
    }

    public synchronized void begin(MinecraftServer server, String phrase) {
        ServerPlayer owner = Companion.owner(server);
        if (owner == null) {
            return;
        }
        BlockPos origin = owner.blockPosition();
        placing.clear();
        container = null;
        crafted.clear();
        BuiltInRegistries.ITEM.forEach(item -> crafted.put(item, owner.getStats().getValue(Stats.ITEM_CRAFTED, item)));
        demonstration = new Demonstration(phrase, origin.getX(), origin.getY(), origin.getZ());
    }

    public synchronized Optional<JsonObject> finish(MinecraftServer server) {
        if (demonstration == null) {
            return Optional.empty();
        }
        ServerPlayer owner = Companion.owner(server);
        if (owner != null) {
            settle(owner);
            crafts(owner);
        }
        Optional<JsonObject> routine = demonstration.routine();
        demonstration = null;
        return routine;
    }

    public synchronized void cancel() {
        demonstration = null;
    }

    private boolean watched(Object entity) {
        return demonstration != null && entity instanceof ServerPlayer player && !(player instanceof AiPlayer)
                && player == Companion.owner(player.level().getServer());
    }

    private void broke(Player player, BlockState state) {
        if (!watched(player)) {
            return;
        }
        String id = BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
        if (state.is(BlockTags.LOGS)) {
            demonstration.gathered("ai_fell", "", 1);
        } else if (state.getBlock() instanceof CropBlock) {
            demonstration.gathered("ai_farm", "", 1);
        } else if (id.endsWith("_ore") || id.equals("minecraft:stone")) {
            demonstration.gathered("ai_mine", id.replace("minecraft:deepslate_", "minecraft:"), 1);
        } else {
            demonstration.gathered("ai_collect", id, 1);
        }
    }

    private void interact(ServerPlayer owner, BlockPos pos, BlockPos beside, ItemStack held) {
        BlockState state = owner.level().getBlockState(pos);
        if (ChestWatcher.containerAt(owner.level(), pos) != null) {
            container = pos;
            contents = read(ChestWatcher.containerAt(owner.level(), pos));
            opened = ticks;
        } else if (state.getBlock() instanceof LeverBlock || state.getBlock() instanceof ButtonBlock
                || state.getBlock() instanceof DoorBlock) {
            demonstration.used(pos.getX(), pos.getY(), pos.getZ());
        } else if (held.getItem() instanceof BlockItem item) {
            for (BlockPos spot : List.of(pos, beside)) {
                placing.add(new Placing(spot, item.getBlock(), owner.level().getBlockState(spot)));
            }
        }
    }

    private synchronized void tick(MinecraftServer server) {
        ticks++;
        ServerPlayer owner = demonstration == null ? null : Companion.owner(server);
        if (owner == null) {
            return;
        }
        settle(owner);
        if (ticks % CRAFT_PERIOD == 0) {
            crafts(owner);
        }
    }

    private void settle(ServerPlayer owner) {
        for (Placing spot : placing) {
            BlockState now = owner.level().getBlockState(spot.pos());
            if (now.is(spot.block()) && !spot.before().is(spot.block())) {
                demonstration.placed(spot.pos().getX(), spot.pos().getY(), spot.pos().getZ(),
                        BuiltInRegistries.BLOCK.getKey(spot.block()).toString());
            }
        }
        placing.clear();
        if (container == null || ticks - opened < OPEN_GRACE || owner.containerMenu != owner.inventoryMenu) {
            return;
        }
        Container chest = ChestWatcher.containerAt(owner.level(), container);
        if (chest != null) {
            Map<String, Integer> after = read(chest);
            Map<String, Integer> changes = new LinkedHashMap<>(after);
            contents.forEach((id, count) -> changes.merge(id, -count, Integer::sum));
            changes.forEach((id, change) -> {
                if (change != 0) {
                    demonstration.stored(change > 0, container.getX(), container.getY(), container.getZ(), id,
                            Math.abs(change));
                }
            });
        }
        container = null;
    }

    private void crafts(ServerPlayer owner) {
        crafted.replaceAll((item, before) -> {
            int now = owner.getStats().getValue(Stats.ITEM_CRAFTED, item);
            if (now > before) {
                demonstration.made(Items.id(item), now - before);
            }
            return now;
        });
    }

    private static Map<String, Integer> read(Container chest) {
        Map<String, Integer> items = new LinkedHashMap<>();
        for (int slot = 0; slot < chest.getContainerSize(); slot++) {
            ItemStack stack = chest.getItem(slot);
            if (!stack.isEmpty()) {
                items.merge(Items.id(stack.getItem()), stack.getCount(), Integer::sum);
            }
        }
        return items;
    }
}
