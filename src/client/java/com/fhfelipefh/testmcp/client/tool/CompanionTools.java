package com.fhfelipefh.testmcp.client.tool;

import com.fhfelipefh.testmcp.client.companion.StairTask;
import com.fhfelipefh.testmcp.client.companion.TotemTask;
import com.fhfelipefh.testmcp.client.companion.AnimalTask;
import com.fhfelipefh.testmcp.client.companion.EndTask;
import java.util.List;
import com.fhfelipefh.testmcp.client.companion.TradeTask;
import com.fhfelipefh.testmcp.client.companion.SmithTask;
import com.fhfelipefh.testmcp.client.companion.ShelterTask;
import com.fhfelipefh.testmcp.client.companion.GearTask;
import com.fhfelipefh.testmcp.client.companion.PortalBuildTask;
import com.fhfelipefh.testmcp.client.companion.FieldTask;
import com.fhfelipefh.testmcp.client.companion.AreaTask;
import com.fhfelipefh.testmcp.client.companion.HerdTask;
import com.fhfelipefh.testmcp.client.companion.PenTask;
import com.fhfelipefh.testmcp.client.companion.BrewTask;
import com.fhfelipefh.testmcp.client.companion.LightTask;
import com.fhfelipefh.testmcp.client.companion.SleepTask;
import com.fhfelipefh.testmcp.client.companion.SearchTask;
import com.fhfelipefh.testmcp.client.companion.Writing;
import com.fhfelipefh.testmcp.client.companion.FlyTask;
import com.fhfelipefh.testmcp.client.companion.DriveTask;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.item.Item;
import net.minecraft.core.Direction;
import java.util.Locale;
import com.google.gson.JsonElement;
import com.fhfelipefh.testmcp.client.companion.OnceTask;
import com.fhfelipefh.testmcp.client.companion.Menus;
import com.fhfelipefh.testmcp.client.companion.HoldTask;
import com.fhfelipefh.testmcp.client.companion.Hands;
import com.fhfelipefh.testmcp.client.companion.Blueprint;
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
import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Supplier;

public final class CompanionTools {

    private static final int WAIT_SECONDS = 45;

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
                arguments -> new BuildTask(Blueprint.placements(arguments), Tools.flag(arguments, "replace")));
        task(runtime, "ai_search", "Walk out in a growing spiral until a block or creature such as iron_ore, "
                + "sheep or water is seen, then go to it. No tokens are spent while it searches. It rides the mount you are on or flies "
                + "with elytra and 16 rockets, and remembers where it found things. radius is up to "
                + "1024 blocks, 256 by default. dig true tunnels to a buried block and takes one",
                ToolSpec.schema("target!:string", "radius:integer", "dig:boolean"),
                arguments -> new SearchTask(Tools.text(arguments, "target"),
                        Math.clamp(Tools.integer(arguments, "radius", 256), 80, 1024),
                        runtime.companion().triggers().places()).digging(Tools.flag(arguments, "dig")));
        task(runtime, "ai_sleep", "Sleep through the night in a bed nearby, or put down the bed you carry and take "
                + "it back in the morning. The night only passes if the owner sleeps too",
                ToolSpec.schema(), arguments -> new SleepTask());
        task(runtime, "ai_light", "Place torches until no spot within radius of you is dark enough to spawn monsters "
                + "from block light, making torches when they run out. radius is 16 by default, 48 at most",
                ToolSpec.schema("radius:integer"),
                arguments -> new LightTask(Math.clamp(Tools.integer(arguments, "radius", 16), 4, 48),
                        runtime.chestMemory(), runtime.companion().triggers().places()));
        task(runtime, "ai_brew", "Brew count potions, 3 at most, for example potion healing or swiftness. form is "
                + "potion, splash_potion or lingering_potion. Takes ingredients from your inventory or known chests, "
                + "fills bottles at water and places the brewing stand",
                ToolSpec.schema("potion!:string", "form:string", "count:integer"),
                arguments -> new BrewTask(Tools.text(arguments, "potion"),
                        arguments.has("form") ? Tools.text(arguments, "form") : "potion",
                        Tools.integer(arguments, "count", 1), runtime.chestMemory(),
                        runtime.companion().triggers().places()));
        task(runtime, "ai_fell", "Cut down whole natural trees, leaving no floating logs, until count logs are "
                + "gathered. deliver true brings them to the owner",
                ToolSpec.schema("count!:integer", "deliver:boolean"),
                arguments -> new FellTask(Math.clamp(Tools.integer(arguments, "count", 1), 1, 256),
                        Tools.flag(arguments, "deliver")));
        task(runtime, "ai_mine", "Mine count ore blocks, digging a tunnel to buried ones. Crafts a stone pickaxe if "
                + "needed, otherwise says which chest has one",
                ToolSpec.schema("block!:string", "count:integer"),
                arguments -> new MineTask(Items.block(Tools.text(arguments, "block")),
                        Math.clamp(Tools.integer(arguments, "count", 1), 1, 64)).sealing());
        task(runtime, "ai_portal", "Walk into the nearest nether portal and go to the other dimension",
                ToolSpec.schema(), arguments -> new PortalTask());
        task(runtime, "ai_portal_build", "Build and light a nether portal on flat ground nearby. Needs 10 obsidian "
                + "or else casts it by pouring water on lava with two buckets; flint and steel is made if missing",
                ToolSpec.schema(), arguments -> new PortalBuildTask(runtime.chestMemory(),
                        runtime.companion().triggers().places()));
        task(runtime, "ai_gear", "Equip yourself: sword, pickaxe, shield, bow, arrows and armor of tier (diamond, iron, "
                + "stone, wooden; default iron), or the next lower one that can be made or taken from chests",
                ToolSpec.schema("tier:string"), arguments -> new GearTask(arguments.has("tier") ? Tools.text(arguments, "tier") : "iron",
                        runtime.chestMemory(), runtime.companion().triggers().places()));
        task(runtime, "ai_shelter", "Close yourself in a small hut with a roof and a torch to pass the night safely",
                ToolSpec.schema(), arguments -> new ShelterTask(runtime.chestMemory(),
                        runtime.companion().triggers().places()));
        task(runtime, "ai_enchant", "Enchant an item you carry at an enchanting table with the best offer your "
                + "levels and lapis allow",
                ToolSpec.schema("item!:string"), arguments -> new SmithTask(Items.item(Tools.text(arguments, "item")),
                        false, runtime.chestMemory(), runtime.companion().triggers().places()));
        task(runtime, "ai_repair", "Repair a damaged item you carry at an anvil, using its material or a second one",
                ToolSpec.schema("item!:string"), arguments -> new SmithTask(Items.item(Tools.text(arguments, "item")),
                        true, runtime.chestMemory(), runtime.companion().triggers().places()));
        task(runtime, "ai_sell", "Sell an item you carry to nearby villagers for emeralds, as much as they take",
                ToolSpec.schema("item!:string"), arguments -> new TradeTask(
                        Items.item(Tools.text(arguments, "item")), true, 0));
        task(runtime, "ai_buy", "Buy count of an item from nearby villagers with the emeralds you carry",
                ToolSpec.schema("item!:string", "count:integer"), arguments -> new TradeTask(
                        Items.item(Tools.text(arguments, "item")), false,
                        Math.clamp(Tools.integer(arguments, "count", 1), 1, 64)));
        task(runtime, "ai_fortress", "Look for a nether fortress from the Nether, walking or flying in a growing spiral "
                + "until nether bricks are seen, then go there",
                ToolSpec.schema("radius:integer"), arguments -> SearchTask.any("nether fortress",
                        List.of("minecraft:nether_bricks", "minecraft:nether_brick_fence"),
                        Math.clamp(Tools.integer(arguments, "radius", 768), 80, 1024),
                        runtime.companion().triggers().places()));
        task(runtime, "ai_end", "Go to the End: follow eyes of ender to the stronghold, fill the portal frames and jump "
                + "in. Carry at least 16 eyes of ender, a pickaxe and blocks to close water on the way down",
                ToolSpec.schema(), arguments -> new EndTask(runtime.companion().triggers().places()));
        task(runtime, "ai_village", "Find the nearest village by looking for its bell, go there and report the "
                + "coordinates. radius is up to 1024 blocks", ToolSpec.schema("radius:integer"),
                arguments -> SearchTask.any("village", List.of("minecraft:bell"),
                        Math.clamp(Tools.integer(arguments, "radius", 768), 80, 1024),
                        runtime.companion().triggers().places()));
        task(runtime, "ai_stairs", "Dig a walkable staircase from where the owner is: to=\"mine\" goes to the nearest "
                + "mineshaft, to=\"bedrock\" goes down to bedrock, or give x y z. spiral=true digs a square spiral "
                + "down to bedrock. Needs a pickaxe; blocks cover holes and torches light the way",
                ToolSpec.schema("to:string", "x:integer", "y:integer", "z:integer", "spiral:boolean"),
                arguments -> stairs(arguments));
        task(runtime, "ai_totem", "Get a totem of undying and bring it to the owner: hunt an evoker in sight, start "
                + "a raid at a village with a carried ominous bottle, or travel to the mansion on a carried "
                + "woodland explorer map", ToolSpec.schema(),
                arguments -> new TotemTask(runtime.companion().triggers().places()));
        task(runtime, "ai_fill_bucket", "Find the nearest source of lava or water and fill an empty bucket",
                ToolSpec.schema("fluid!:string"), arguments -> new BucketTask(Tools.text(arguments, "fluid")));
        task(runtime, "ai_farm", "Harvest ripe crops, sugar cane, cactus, pumpkins and melons nearby, pick them up and replant. With a hoe and seeds it also tills dirt near water. Spare seeds go into a seed chest, made if needed",
                ToolSpec.schema(), arguments -> new FarmTask(runtime.chestMemory(), runtime.companion().triggers().places()));
        task(runtime, "ai_field", "Plant a new field around you: flattens width x depth, digs and fills a water hole "
                + "in the middle if needed, tills and sows crop (wheat, carrot, potato, beetroot, pumpkin, melon) "
                + "from seeds you carry, making a hoe and bucket. sugar_cane is planted along nearby water and nether_wart on "
                + "nearby soul sand",
                ToolSpec.schema("crop!:string", "width:integer", "depth:integer"),
                arguments -> new FieldTask(Tools.text(arguments, "crop"),
                        Math.clamp(Tools.integer(arguments, "width", 7), 3, 9),
                        Math.clamp(Tools.integer(arguments, "depth", 7), 3, 9), runtime.chestMemory(),
                        runtime.companion().triggers().places()));
        task(runtime, "ai_level", "Flatten a width x depth area around you at the height of your feet: break what "
                + "sticks out and fill holes with dirt or cobblestone you carry",
                ToolSpec.schema("width!:integer", "depth!:integer"), arguments -> {
                    int width = Math.clamp(Tools.integer(arguments, "width", 5), 1, 24);
                    int depth = Math.clamp(Tools.integer(arguments, "depth", 5), 1, 24);
                    return new AreaTask(width, depth);
                });
        task(runtime, "ai_pen", "Build an animal pen around you: flattens the ground, crafts wooden fences and a double "
                + "gate, closes the ring with the gate on the south side and saves it under name, default cercado",
                ToolSpec.schema("width:integer", "depth:integer", "name:string"),
                arguments -> new PenTask(Math.clamp(Tools.integer(arguments, "width", 7), 3, 16),
                        Math.clamp(Tools.integer(arguments, "depth", 7), 3, 16), pen(arguments),
                        runtime.chestMemory(), runtime.companion().triggers().places()));
        task(runtime, "ai_herd", "Bring count animals, for example sheep, into the pen called name, with a lead or "
                + "by holding their food, closing the gate behind them",
                ToolSpec.schema("animal!:string", "count:integer", "name:string"),
                arguments -> new HerdTask(Tools.text(arguments, "animal"),
                        Math.clamp(Tools.integer(arguments, "count", 2), 1, 16), pen(arguments),
                        runtime.companion().triggers().places()));
        task(runtime, "ai_breed", "Feed pairs of nearby adult animals, for example cow, using food you carry",
                ToolSpec.schema("animal!:string", "pairs:integer"),
                arguments -> new BreedTask(Tools.text(arguments, "animal"),
                        Math.clamp(Tools.integer(arguments, "pairs", 1), 1, 16)));
        task(runtime, "ai_shear", "Shear up to count nearby sheep with the shears you carry and pick up the wool",
                ToolSpec.schema("count:integer"), arguments -> new AnimalTask(AnimalTask.Job.SHEAR,
                        Math.clamp(Tools.integer(arguments, "count", 1), 1, 32)));
        task(runtime, "ai_milk", "Milk nearby cows, mooshrooms or goats into the empty buckets you carry",
                ToolSpec.schema("count:integer"), arguments -> new AnimalTask(AnimalTask.Job.MILK,
                        Math.clamp(Tools.integer(arguments, "count", 1), 1, 16)));
        task(runtime, "ai_tame", "Tame a nearby wolf with bones, cat with raw cod or salmon, or parrot with seeds, or a horse, donkey or mule, saddled "
                + "if you carry a saddle. animal is wolf, cat, parrot or horse", ToolSpec.schema("animal!:string"), arguments -> new AnimalTask(
                        AnimalTask.Job.valueOf(Tools.text(arguments, "animal").replace("minecraft:", "")
                                .toUpperCase(Locale.ROOT)), 1));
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
        task(runtime, "ai_use", "Right click like a player with any item. x y z uses it on a block, on the "
                + "face given (up, down, north, south, east, west); entity_id uses it on an entity, such as a "
                + "villager, animal, boat or minecart; neither uses it in the air. sneak crouches. hold_ticks keeps "
                + "the button pressed, for bows, food, potions, shields, tridents and spyglasses, aiming at x y z or "
                + "the entity. item picks what to hold", ToolSpec.schema("x:integer", "y:integer", "z:integer",
                "item:string", "face:string", "entity_id:integer", "sneak:boolean", "hold_ticks:integer"),
                arguments -> new OnceTask(player -> use(player, arguments), arguments.has("hold_ticks")
                        ? held(arguments) : null));
        act(runtime, "ai_menu", "Work any screen: villager trades, anvil, enchanting table, stonecutter, loom, "
                + "smithing, brewing, furnace, hopper, or your own inventory to equip armor and the off hand. action "
                + "is open (x y z or entity_id), read, click (slot, button, mode pickup, quick_move, swap, throw, "
                + "clone or pickup_all), button (button, for enchanting and stonecutter choices), trade (button is "
                + "the trade number), rename (text, at an anvil), beacon (text is the effect, or effect,second) or close", ToolSpec.schema("action!:string",
                "x:integer", "y:integer", "z:integer", "entity_id:integer", "slot:integer", "button:integer",
                "mode:string", "text:string"), true, CompanionTools::menu);
        act(runtime, "ai_sign", "Write on the sign at x y z, up to 4 lines", ToolSpec.schema("x!:integer",
                "y!:integer", "z!:integer", "lines!:array"), true, (player, arguments) -> Hands.sign(player,
                position(arguments), arguments.getAsJsonArray("lines").asList().stream()
                        .map(JsonElement::getAsString).toList()));
        task(runtime, "ai_drive", "Steer what you are riding to x z, going around walls, cliffs, water and lava by "
                + "itself: boat, horse with saddle, camel, pig with a carrot on a stick in hand, happy ghast with a "
                + "harness. Minecarts follow their rails. Mount with ai_use first", ToolSpec.schema("x!:integer",
                "z!:integer"), arguments -> new DriveTask(Tools.integer(arguments, "x", 0) + 0.5,
                Tools.integer(arguments, "z", 0) + 0.5));
        task(runtime, "ai_fly", "Fly with the equipped elytra and firework rockets to x z, avoiding terrain and "
                + "obstacles by itself and landing near the target. With no room to take off it breaks natural blocks "
                        + "overhead, never built ones nor under lava. altitude is a minimum height. In the Nether it needs fire "
                        + "resistance; risky true flies without it",
                ToolSpec.schema("x!:integer", "z!:integer", "altitude:integer", "risky:boolean"),
                arguments -> new FlyTask(Tools.integer(arguments, "x", 0) + 0.5,
                        Tools.integer(arguments, "z", 0) + 0.5, Tools.integer(arguments, "altitude", -64))
                        .risking(arguments.has("risky") && arguments.get("risky").getAsBoolean()));
        act(runtime, "ai_book", "Write the pages into the book and quill you carry. With title it is signed",
                ToolSpec.schema("pages!:array", "title:string"), true, (player, arguments) -> Writing.book(player,
                arguments.getAsJsonArray("pages").asList().stream().map(JsonElement::getAsString).toList(),
                arguments.has("title") ? Tools.text(arguments, "title") : ""));
        act(runtime, "ai_command_block", "Set the command of the command block at x y z; always_active runs it "
                + "without redstone. Only works when the owner has cheats on and you are in creative, and only do "
                + "what the owner asked", ToolSpec.schema("x!:integer", "y!:integer", "z!:integer",
                "command!:string", "always_active:boolean"), true, (player, arguments) -> {
                    ServerPlayer owner = Companion.owner(player.level().getServer());
                    return Writing.command(player, owner != null && owner.canUseGameMasterBlocks(),
                            position(arguments), Tools.text(arguments, "command"),
                            Tools.flag(arguments, "always_active"));
                });
        act(runtime, "ai_leave", "Get off what you are riding, or get out of bed", ToolSpec.schema(), true,
                (player, arguments) -> Hands.leave(player));
        act(runtime, "ai_container", "Read the chest or machine at x y z, or move item between it and your inventory "
                + "with mode take or put", ToolSpec.schema("x!:integer", "y!:integer", "z!:integer", "mode:string",
                "item:string", "count:integer"), true, (player, arguments) -> Interactions.container(player,
                position(arguments), arguments.has("mode") ? Tools.text(arguments, "mode") : "read",
                arguments.has("item") ? Items.item(Tools.text(arguments, "item")) : null,
                Tools.integer(arguments, "count", 64)));
        act(runtime, "ai_attack", "Hit the entity with this id when in reach; players are refused",
                ToolSpec.schema("entity_id!:integer"), true,
                (player, arguments) -> {
                    int id = Tools.integer(arguments, "entity_id", -1);
                    Entity target = player.level().getEntity(id);
                    if (target != null) {
                        runtime.recorder().hunted(id,
                                BuiltInRegistries.ENTITY_TYPE.getKey(target.getType()).toString());
                    }
                    return Interactions.attack(player, id);
                });
        Tools.inWorld(runtime, "wait_for_request", "Wait for the next thing the owner asks with the /ia command. "
                + "Call it again after each answer to keep serving the owner", ToolSpec.schema("wait_seconds:integer"),
                false, Consent.COMPANION, (minecraft, arguments) -> runtime.requests()
                        .take(TimeUnit.SECONDS.toMillis(Math.clamp(
                                Tools.integer(arguments, "wait_seconds", WAIT_SECONDS), 1, WAIT_SECONDS)))
                        .thenCompose(text -> text.isEmpty()
                        ? Tools.done(ToolResult.ok("No request yet, call again"))
                        : onServer(minecraft, server -> {
                            ServerPlayer owner = Companion.owner(server);
                            BlockPos at = owner == null ? BlockPos.ZERO : owner.blockPosition();
                            runtime.recorder().begin(text, at.getX(), at.getY(), at.getZ());
                            return ToolResult.ok(text + brief(server, companion));
                        })));
        Tools.inWorld(runtime, "reply_request", "Answer the owner, shown only on their screen",
                ToolSpec.schema("message!:string"), true, Consent.COMPANION, (minecraft, arguments) -> {
                    minecraft.player.sendSystemMessage(Component.translatable("testmcp.companion.reply",
                            Tools.text(arguments, "message")));
                    return Tools.ok("Shown");
                });
    }

    private static String pen(JsonObject arguments) {
        return arguments.has("name") ? Tools.text(arguments, "name") : "cercado";
    }

    private static Task stairs(JsonObject arguments) {
        boolean spiral = Tools.flag(arguments, "spiral");
        BlockPos point = arguments.has("x") && arguments.has("y") && arguments.has("z")
                ? new BlockPos(Tools.integer(arguments, "x", 0), Tools.integer(arguments, "y", 0),
                        Tools.integer(arguments, "z", 0))
                : null;
        String to = arguments.has("to") ? Tools.text(arguments, "to") : "bedrock";
        return new StairTask(to, spiral ? null : point, spiral);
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

    private static Direction face(JsonObject arguments) {
        return arguments.has("face") ? Direction.valueOf(Tools.text(arguments, "face").toUpperCase(Locale.ROOT))
                : Direction.UP;
    }

    private static Item chosen(JsonObject arguments) {
        return arguments.has("item") ? Items.item(Tools.text(arguments, "item")) : null;
    }

    private static ToolResult use(AiPlayer player, JsonObject arguments) {
        boolean sneak = Tools.flag(arguments, "sneak");
        if (arguments.has("entity_id")) {
            return Hands.useEntity(player, Tools.integer(arguments, "entity_id", -1), sneak, chosen(arguments));
        }
        return arguments.has("x")
                ? Hands.useBlock(player, position(arguments), face(arguments), sneak, chosen(arguments))
                : Interactions.use(player, null, chosen(arguments));
    }

    private static Function<AiPlayer, Task> held(JsonObject arguments) {
        int ticks = Math.clamp(Tools.integer(arguments, "hold_ticks", 1), 1, 1200);
        return player -> {
            Entity target = arguments.has("entity_id")
                    ? player.level().getEntity(Tools.integer(arguments, "entity_id", -1)) : null;
            Vec3 aim = target != null ? target.getBoundingBox().getCenter()
                    : arguments.has("x") ? Vec3.atCenterOf(position(arguments)) : null;
            return new HoldTask(chosen(arguments), aim, ticks);
        };
    }

    private static ToolResult menu(AiPlayer player, JsonObject arguments) {
        int button = Tools.integer(arguments, "button", 0);
        return switch (Tools.text(arguments, "action")) {
            case "open" -> use(player, arguments);
            case "read" -> Menus.read(player);
            case "click" -> Menus.click(player, Tools.integer(arguments, "slot", -1), button,
                    arguments.has("mode") ? Tools.text(arguments, "mode") : "");
            case "button" -> Menus.button(player, button);
            case "trade" -> Menus.trade(player, button);
            case "rename" -> Menus.rename(player, Tools.text(arguments, "text"));
            case "beacon" -> Menus.beacon(player, Tools.text(arguments, "text"));
            case "close" -> Menus.close(player);
            default -> ToolResult.fail("Unknown action");
        };
    }

    private static BlockPos position(JsonObject arguments) {
        return new BlockPos(Tools.integer(arguments, "x", 0), Tools.integer(arguments, "y", 0),
                Tools.integer(arguments, "z", 0));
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
        json.addProperty("routine", companion.triggers().active());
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
