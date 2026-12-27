package com.fhfelipefh.testmcp.client.tool;

import com.fhfelipefh.testmcp.client.companion.FishTask;
import com.fhfelipefh.testmcp.client.companion.BreedTask;
import com.fhfelipefh.testmcp.client.companion.FarmTask;
import java.util.stream.Collectors;
import com.fhfelipefh.testmcp.trigger.Trigger;
import com.fhfelipefh.testmcp.client.TestMcpRuntime;
import com.fhfelipefh.testmcp.client.companion.AiPlayer;
import com.fhfelipefh.testmcp.client.companion.BreakTask;
import com.fhfelipefh.testmcp.client.companion.FellTask;
import com.fhfelipefh.testmcp.client.companion.MineTask;
import com.fhfelipefh.testmcp.client.companion.PortalTask;
import com.fhfelipefh.testmcp.client.companion.BucketTask;
import com.fhfelipefh.testmcp.client.companion.BuildTask;
import com.fhfelipefh.testmcp.client.companion.CollectTask;
import com.fhfelipefh.testmcp.client.companion.Companion;
import com.fhfelipefh.testmcp.client.companion.FollowTask;
import com.fhfelipefh.testmcp.client.companion.GotoTask;
import com.fhfelipefh.testmcp.client.companion.Interactions;
import com.fhfelipefh.testmcp.client.companion.Items;
import com.fhfelipefh.testmcp.client.companion.Task;
import com.fhfelipefh.testmcp.mcp.ToolResult;
import com.fhfelipefh.testmcp.mcp.ToolSpec;
import com.fhfelipefh.testmcp.path.Cell;
import com.fhfelipefh.testmcp.security.Consent;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Supplier;

public final class CompanionTools {

    private static final int WAIT_SECONDS = 45;
    private static final int MAX_BLOCKS = 4096;

    private CompanionTools() {
    }

    public static void register(TestMcpRuntime runtime) {
        Companion companion = runtime.companion();
        Tools.inWorld(runtime, "ai_spawn", "Bring your own player into the single player or LAN world, next to the owner",
                ToolSpec.schema(), true, Consent.COMPANION,
                (minecraft, arguments) -> onServer(minecraft, companion::spawn));
        Tools.inWorld(runtime, "ai_despawn", "Remove your player from the world, keeping its inventory",
                ToolSpec.schema(), true, Consent.COMPANION, (minecraft, arguments) -> onServer(minecraft,
                        server -> companion.remove(server, "Removed by the agent")));
        Tools.inWorld(runtime, "ai_status", "Position, health, inventory and task of your player and the owner position."
                + " wait_seconds waits for the running task",
                ToolSpec.schema("wait_seconds:integer"), false, Consent.COMPANION, (minecraft, arguments) -> {
                    int wait = Math.clamp(Tools.integer(arguments, "wait_seconds", 0), 0, WAIT_SECONDS);
                    return onServer(minecraft, server -> companion.running())
                            .thenCompose(running -> running.<Object>thenApply(result -> result)
                                    .completeOnTimeout(null, wait, TimeUnit.SECONDS))
                            .thenCompose(ignored -> onServer(minecraft, server -> status(server, companion)));
                });
        act(runtime, "ai_look_around", "Count the loaded blocks and list the entities around your player",
                ToolSpec.schema("radius:integer"), false,
                (player, arguments) -> lookAround(player, Math.clamp(Tools.integer(arguments, "radius", 8), 1, 24)));
        task(runtime, "ai_goto", "Walk to x y z using pathfinding",
                ToolSpec.schema("x!:integer", "y!:integer", "z!:integer"),
                arguments -> new GotoTask(new Cell(Tools.integer(arguments, "x", 0),
                        Tools.integer(arguments, "y", 0), Tools.integer(arguments, "z", 0))));
        Tools.inWorld(runtime, "ai_follow", "Follow the owner until another task or ai_stop", ToolSpec.schema(), true,
                Consent.COMPANION, (minecraft, arguments) -> onServer(minecraft, server -> {
                    if (companion.player() == null) {
                        return ToolResult.fail("Call ai_spawn first");
                    }
                    companion.start(new FollowTask(() -> Companion.owner(server)));
                    return ToolResult.ok("Following");
                }));
        Tools.inWorld(runtime, "ai_stop", "Stop the running task of your player", ToolSpec.schema(), true,
                Consent.COMPANION, (minecraft, arguments) -> onServer(minecraft, server -> {
                    companion.cancel("Stopped by the agent");
                    return ToolResult.ok("Stopped");
                }));
        task(runtime, "ai_break", "Walk to the block at x y z and break it with the best tool",
                ToolSpec.schema("x!:integer", "y!:integer", "z!:integer"),
                arguments -> new BreakTask(position(arguments)));
        task(runtime, "ai_collect", "Find, break and pick up count blocks of one type, for example oak_log",
                ToolSpec.schema("block!:string", "count:integer"),
                arguments -> new CollectTask(Items.block(Tools.text(arguments, "block")),
                        Math.clamp(Tools.integer(arguments, "count", 1), 1, 256)));
        task(runtime, "ai_build", "Build blocks by hand, one at a time, lowest first. blocks is a list of "
                + "{x,y,z,block,facing?}. fills is a list of {from:[x,y,z],to:[x,y,z],block,hollow?}; hollow keeps "
                + "only the outer walls, floor and ceiling. Block air clears. Occupied cells are kept unless replace is "
                + "true. Survival uses inventory items",
                ToolSpec.schema("blocks:array", "fills:array", "replace:boolean"),
                arguments -> new BuildTask(placements(arguments), Tools.flag(arguments, "replace")));
        task(runtime, "ai_fell", "Cut down whole natural trees, leaving no floating logs, until count logs are "
                + "gathered. deliver true brings them to the owner",
                ToolSpec.schema("count!:integer", "deliver:boolean"),
                arguments -> new FellTask(Math.clamp(Tools.integer(arguments, "count", 1), 1, 256),
                        Tools.flag(arguments, "deliver")));
        task(runtime, "ai_mine", "Mine count ore blocks, digging a tunnel to buried ones. Crafts a stone pickaxe if "
                + "needed, otherwise says which chest has one",
                ToolSpec.schema("block!:string", "count:integer"),
                arguments -> new MineTask(Items.block(Tools.text(arguments, "block")),
                        Math.clamp(Tools.integer(arguments, "count", 1), 1, 64)));
        task(runtime, "ai_portal", "Walk into the nearest nether portal and go to the other dimension",
                ToolSpec.schema(), arguments -> new PortalTask());
        task(runtime, "ai_fill_bucket", "Find the nearest source of lava or water and fill an empty bucket",
                ToolSpec.schema("fluid!:string"), arguments -> new BucketTask(Tools.text(arguments, "fluid")));
        task(runtime, "ai_farm", "Harvest ripe crops nearby, pick them up and replant. With a hoe and seeds it also tills dirt near water",
                ToolSpec.schema(), arguments -> new FarmTask());
        task(runtime, "ai_breed", "Feed pairs of nearby adult animals, for example cow, using food you carry",
                ToolSpec.schema("animal!:string", "pairs:integer"),
                arguments -> new BreedTask(Tools.text(arguments, "animal"),
                        Math.clamp(Tools.integer(arguments, "pairs", 1), 1, 16)));
        task(runtime, "ai_fish", "Fish with a fishing rod in nearby water until count catches",
                ToolSpec.schema("count:integer"),
                arguments -> new FishTask(Math.clamp(Tools.integer(arguments, "count", 1), 1, 64)));
        act(runtime, "ai_craft", "Craft count of an item from your inventory. 3x3 recipes need a crafting table near",
                ToolSpec.schema("item!:string", "count:integer"), true,
                (player, arguments) -> Interactions.craft(player, Items.item(Tools.text(arguments, "item")),
                        Math.clamp(Tools.integer(arguments, "count", 1), 1, 256)));
        act(runtime, "ai_give", "Toss items from your inventory to the owner when near",
                ToolSpec.schema("item!:string", "count:integer"), true,
                (player, arguments) -> Interactions.give(player, Companion.owner(player.level().getServer()),
                        Items.item(Tools.text(arguments, "item")), Tools.integer(arguments, "count", 1)));
        act(runtime, "ai_use", "Right click the block at x y z, or use the held item in the air without x y z. "
                + "item picks what to hold", ToolSpec.schema("x:integer", "y:integer", "z:integer", "item:string"),
                true, (player, arguments) -> Interactions.use(player,
                        arguments.has("x") ? position(arguments) : null,
                        arguments.has("item") ? Items.item(Tools.text(arguments, "item")) : null));
        act(runtime, "ai_container", "Read the chest or machine at x y z, or move item between it and your inventory "
                + "with mode take or put", ToolSpec.schema("x!:integer", "y!:integer", "z!:integer", "mode:string",
                "item:string", "count:integer"), true, (player, arguments) -> Interactions.container(player,
                position(arguments), arguments.has("mode") ? Tools.text(arguments, "mode") : "read",
                arguments.has("item") ? Items.item(Tools.text(arguments, "item")) : null,
                Tools.integer(arguments, "count", 64)));
        act(runtime, "ai_attack", "Hit the entity with this id when in reach; players are refused",
                ToolSpec.schema("entity_id!:integer"), true,
                (player, arguments) -> Interactions.attack(player, Tools.integer(arguments, "entity_id", -1)));
        Tools.inWorld(runtime, "wait_for_request", "Wait for the next thing the owner asks with the /ia command. "
                + "Call it again after each answer to keep serving the owner", ToolSpec.schema("wait_seconds:integer"),
                false, Consent.COMPANION, (minecraft, arguments) -> runtime.requests()
                        .take(TimeUnit.SECONDS.toMillis(Math.clamp(
                                Tools.integer(arguments, "wait_seconds", WAIT_SECONDS), 1, WAIT_SECONDS)))
                        .thenCompose(text -> text.isEmpty()
                        ? Tools.done(ToolResult.ok("No request yet, call again"))
                        : onServer(minecraft, server -> {
                            runtime.recorder().begin(text);
                            return ToolResult.ok(text + brief(server, companion));
                        })));
        Tools.inWorld(runtime, "reply_request", "Answer the owner, shown only on their screen",
                ToolSpec.schema("message!:string"), true, Consent.COMPANION, (minecraft, arguments) -> {
                    minecraft.player.sendSystemMessage(Component.translatable("testmcp.companion.reply",
                            Tools.text(arguments, "message")));
                    return Tools.ok("Shown");
                });
    }

    private static void task(TestMcpRuntime runtime, String name, String description, JsonObject schema,
                             Function<JsonObject, Task> factory) {
        Tools.inWorld(runtime, name, description, schema, true, Consent.COMPANION, (minecraft, arguments) -> {
            Companion companion = runtime.companion();
            return onServer(minecraft, server -> companion.player() == null
                    ? CompletableFuture.completedFuture(ToolResult.fail("Call ai_spawn first"))
                    : companion.start(factory.apply(arguments)))
                    .thenCompose(future -> future.thenApply(result -> result).completeOnTimeout(
                            ToolResult.ok("Still running, follow it with ai_status wait_seconds"),
                            WAIT_SECONDS, TimeUnit.SECONDS));
        });
    }

    private static void act(TestMcpRuntime runtime, String name, String description, JsonObject schema,
                            boolean mutating, BiFunction<AiPlayer, JsonObject, ToolResult> body) {
        Tools.inWorld(runtime, name, description, schema, mutating, Consent.COMPANION,
                (minecraft, arguments) -> onServer(minecraft, server -> runtime.companion().player() == null
                        ? ToolResult.fail("Call ai_spawn first")
                        : body.apply(runtime.companion().player(), arguments)));
    }

    static <T> CompletableFuture<T> onServer(Minecraft minecraft, Function<MinecraftServer, T> body) {
        IntegratedServer server = minecraft.getSingleplayerServer();
        if (server == null) {
            return CompletableFuture.failedFuture(new IllegalStateException(
                    "This needs a single player or LAN world hosted by this game"));
        }
        Supplier<T> call = () -> body.apply(server);
        return CompletableFuture.supplyAsync(call, server);
    }

    private static BlockPos position(JsonObject arguments) {
        return new BlockPos(Tools.integer(arguments, "x", 0), Tools.integer(arguments, "y", 0),
                Tools.integer(arguments, "z", 0));
    }

    private static List<BuildTask.Placement> placements(JsonObject arguments) {
        List<BuildTask.Placement> placements = new ArrayList<>();
        if (arguments.has("fills")) {
            for (JsonElement element : arguments.getAsJsonArray("fills")) {
                fill(element.getAsJsonObject(), placements);
            }
        }
        if (arguments.has("blocks")) {
            for (JsonElement element : arguments.getAsJsonArray("blocks")) {
                JsonObject block = element.getAsJsonObject();
                Direction facing = block.has("facing")
                        ? Direction.byName(block.get("facing").getAsString()) : null;
                placements.removeIf(placement -> placement.pos().equals(position(block)));
                placements.add(new BuildTask.Placement(position(block), Items.block(Tools.text(block, "block")),
                        facing));
            }
        }
        if (placements.isEmpty() || placements.size() > MAX_BLOCKS) {
            throw new IllegalArgumentException("Give between 1 and " + MAX_BLOCKS + " blocks");
        }
        return placements;
    }

    private static void fill(JsonObject fill, List<BuildTask.Placement> placements) {
        JsonArray from = fill.getAsJsonArray("from");
        JsonArray to = fill.getAsJsonArray("to");
        int[] low = new int[3];
        int[] high = new int[3];
        long volume = 1;
        for (int axis = 0; axis < 3; axis++) {
            low[axis] = Math.min(from.get(axis).getAsInt(), to.get(axis).getAsInt());
            high[axis] = Math.max(from.get(axis).getAsInt(), to.get(axis).getAsInt());
            volume *= high[axis] - low[axis] + 1L;
        }
        if (volume > MAX_BLOCKS) {
            throw new IllegalArgumentException("A fill is limited to " + MAX_BLOCKS + " blocks");
        }
        boolean hollow = Tools.flag(fill, "hollow");
        for (int x = low[0]; x <= high[0]; x++) {
            for (int y = low[1]; y <= high[1]; y++) {
                for (int z = low[2]; z <= high[2]; z++) {
                    boolean shell = x == low[0] || x == high[0] || y == low[1] || y == high[1]
                            || z == low[2] || z == high[2];
                    if (shell || !hollow) {
                        placements.add(new BuildTask.Placement(new BlockPos(x, y, z),
                                Items.block(Tools.text(fill, "block")), null));
                    }
                }
            }
        }
    }

    private static String brief(MinecraftServer server, Companion companion) {
        ServerPlayer owner = Companion.owner(server);
        AiPlayer player = companion.player();
        String you = player == null ? "not spawned" : "hp " + Math.round(player.getHealth()) + " food "
                + player.getFoodData().getFoodLevel() + " at " + player.blockPosition().toShortString();
        String routines = companion.triggers().store().forWorld(server.getWorldData().getLevelName()).stream()
                .map(Trigger::name).collect(Collectors.joining(","));
        return " [you " + you + "; owner at " + (owner == null ? "?" : owner.blockPosition().toShortString())
                + "; routines " + (routines.isEmpty() ? "none" : routines) + "]";
    }

    private static ToolResult status(MinecraftServer server, Companion companion) {
        JsonObject json = new JsonObject();
        ServerPlayer owner = Companion.owner(server);
        if (owner != null) {
            json.addProperty("owner", owner.blockPosition().toShortString());
            json.addProperty("ownerFacing", owner.getDirection().getName());
        }
        AiPlayer player = companion.player();
        json.addProperty("spawned", player != null);
        json.addProperty("task", companion.task() == null ? "idle" : companion.task().describe());
        json.addProperty("lastResult", companion.lastResult());
        if (player != null) {
            json.addProperty("position", player.blockPosition().toShortString());
            json.addProperty("health", player.getHealth());
            json.addProperty("food", player.getFoodData().getFoodLevel());
            json.addProperty("gameMode", player.gameMode.getGameModeForPlayer().getName());
            JsonObject inventory = new JsonObject();
            Items.contents(player).forEach(inventory::addProperty);
            json.add("inventory", inventory);
        }
        return ToolResult.json(json);
    }

    private static ToolResult lookAround(AiPlayer player, int radius) {
        Map<String, Integer> counts = new TreeMap<>();
        Map<String, String> nearest = new TreeMap<>();
        Map<String, Double> distances = new TreeMap<>();
        BlockPos origin = player.blockPosition();
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-radius, -radius, -radius),
                origin.offset(radius, radius, radius))) {
            if (!player.level().hasChunkAt(pos)) {
                continue;
            }
            BlockState state = player.level().getBlockState(pos);
            if (state.isAir()) {
                continue;
            }
            String id = BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
            counts.merge(id, 1, Integer::sum);
            double distance = pos.distSqr(origin);
            if (distance < distances.getOrDefault(id, Double.MAX_VALUE)) {
                distances.put(id, distance);
                nearest.put(id, pos.toShortString());
            }
        }
        JsonObject blocks = new JsonObject();
        counts.forEach((id, count) -> blocks.addProperty(id, count + ", nearest " + nearest.get(id)));
        JsonArray entities = new JsonArray();
        for (Entity entity : player.level().getEntities(player, player.getBoundingBox().inflate(radius))) {
            JsonObject entry = new JsonObject();
            entry.addProperty("id", entity.getId());
            entry.addProperty("type", BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString());
            entry.addProperty("position", entity.blockPosition().toShortString());
            entities.add(entry);
        }
        JsonObject json = new JsonObject();
        json.addProperty("position", origin.toShortString());
        json.add("blocks", blocks);
        json.add("entities", entities);
        return ToolResult.json(json);
    }
}
