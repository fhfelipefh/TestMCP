package com.fhfelipefh.testmcp.client.companion;

import com.fhfelipefh.testmcp.trigger.ChestMemory;
import com.fhfelipefh.testmcp.trigger.Phrases;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class ChestWatcher {

    private static final int PERIOD = 10;

    private final ChestMemory memory;
    private BlockPos opened;
    private int ticks;

    public ChestWatcher(ChestMemory memory) {
        this.memory = memory;
    }

    public void register() {
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            if (player instanceof ServerPlayer && !(player instanceof AiPlayer)) {
                opened = hit.getBlockPos().immutable();
            }
            return InteractionResult.PASS;
        });
        ServerTickEvents.END_SERVER_TICK.register(this::tick);
        Interactions.watch(this::see);
    }

    private void tick(MinecraftServer server) {
        if (opened == null || ++ticks % PERIOD != 0) {
            return;
        }
        ServerPlayer owner = Companion.owner(server);
        if (owner != null && owner.containerMenu != owner.inventoryMenu) {
            see(owner.level(), opened);
        }
    }

    static Container containerAt(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        BlockEntity entity = level.getBlockEntity(pos);
        return state.getBlock() instanceof ChestBlock chest ? ChestBlock.getContainer(chest, state, level, pos, false)
                : entity instanceof Container direct ? direct : null;
    }

    private void see(Level level, BlockPos pos) {
        Container container = containerAt(level, pos);
        if (container == null || level.getServer() == null) {
            return;
        }
        Map<String, Integer> items = new LinkedHashMap<>();
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            ItemStack stack = container.getItem(slot);
            if (!stack.isEmpty()) {
                items.merge(Items.id(stack.getItem()), stack.getCount(), Integer::sum);
            }
        }
        memory.remember(level.getServer().getWorldData().getLevelName(),
                pos.getX() + ", " + pos.getY() + ", " + pos.getZ(), items);
    }

    public List<String> find(String world, String word) {
        String wanted = Phrases.normalize(word).replaceAll("s(?= |$)", "");
        List<String> found = new ArrayList<>();
        memory.forWorld(world).forEach((position, items) -> items.forEach((id, count) -> {
            String name = Phrases.normalize(Items.item(id).getDefaultInstance().getHoverName().getString());
            if (name.contains(wanted) || id.contains(wanted.replace(' ', '_'))) {
                found.add(count + " " + id + " @ " + position);
            }
        }));
        return found;
    }
}
