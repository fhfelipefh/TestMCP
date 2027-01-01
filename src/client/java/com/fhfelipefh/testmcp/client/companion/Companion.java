package com.fhfelipefh.testmcp.client.companion;

import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.animal.happyghast.HappyGhast;
import net.minecraft.world.entity.ItemSteerable;
import net.minecraft.world.item.FoodOnAStickItem;
import net.minecraft.tags.FluidTags;
import com.fhfelipefh.testmcp.trigger.TriggerParser;
import com.fhfelipefh.testmcp.trigger.Phrases;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EquipmentSlot;
import com.fhfelipefh.testmcp.trigger.Trigger;
import com.fhfelipefh.testmcp.mcp.ToolResult;
import com.fhfelipefh.testmcp.path.Cell;
import com.fhfelipefh.testmcp.path.PathFinder;
import com.fhfelipefh.testmcp.security.Consent;
import com.fhfelipefh.testmcp.security.ControlState;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.players.NameAndId;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.storage.TagValueInput;

import com.mojang.authlib.GameProfile;

import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

public class Companion {

    public static final String NAME = "IA_TestMCP";

    private final IdleCare care = new IdleCare();
    private final Survival survival = new Survival();
    private final ControlState control;
    private AiPlayer player;
    private static final double HOLD = 0.2;
    private Vec3 anchor;
    private Task task;
    private CompletableFuture<ToolResult> future;
    private String lastResult = "";
    private boolean pauseOnLostFocus;
    private boolean interrupted;
    private final LavaEscape lava = new LavaEscape();
    private final TriggerEngine triggers;

    public Companion(ControlState control, TriggerEngine triggers) {
        this.control = control;
        this.triggers = triggers;
    }

    private static final int REVIVE_TICKS = 100;
    private static final int DEADLY_TICKS = 2400;
    private int revivedAt = -DEADLY_TICKS;
    private boolean deadly;
    private int reviveIn;
    private BlockPos deathSpot;
    private Level deathLevel;
    private GameType deathMode;

    public void register() {
        ServerTickEvents.END_SERVER_TICK.register(this::tick);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> remove(server, "World closed"));
    }

    public AiPlayer player() {
        return player;
    }

    public TriggerEngine triggers() {
        return triggers;
    }

    public Task task() {
        return task;
    }

    public CompletableFuture<ToolResult> running() {
        return future == null ? CompletableFuture.completedFuture(null) : future;
    }

    public String lastResult() {
        return lastResult;
    }

    public static ServerPlayer owner(MinecraftServer server) {
        return server.getPlayerList().getPlayer(Minecraft.getInstance().getUser().getProfileId());
    }

    public ToolResult spawn(MinecraftServer server) {
        if (player != null) {
            return ToolResult.ok(NAME + " is already in the world");
        }
        ServerPlayer owner = owner(server);
        if (owner == null) {
            return ToolResult.fail("The player is not in the world yet");
        }
        GameProfile profile = UUIDUtil.createOfflineProfile(NAME);
        AiPlayer spawned = new AiPlayer(server, owner.level(), profile);
        server.getPlayerList().loadPlayerData(new NameAndId(profile)).ifPresent(tag -> spawned.load(
                TagValueInput.create(ProblemReporter.DISCARDING, server.registryAccess(), tag)));
        server.getPlayerList().placeNewPlayer(new SilentConnection(), spawned,
                CommonListenerCookie.createInitial(profile, false));
        Cell beside = beside(owner);
        spawned.teleportTo(owner.level(), beside.x() + 0.5, beside.y(), beside.z() + 0.5, Set.of(),
                owner.getYRot(), 0, true);
        spawned.setGameMode(owner.gameMode.getGameModeForPlayer());
        spawned.setHealth(spawned.getMaxHealth());
        spawned.deathTime = 0;
        player = spawned;
        Minecraft client = Minecraft.getInstance();
        pauseOnLostFocus = client.options.pauseOnLostFocus;
        client.options.pauseOnLostFocus = false;
        return ToolResult.ok(NAME + " joined next to the player in "
                + spawned.gameMode.getGameModeForPlayer().getName() + " mode");
    }

    private static Cell beside(ServerPlayer owner) {
        Cell origin = new Cell(owner.getBlockX(), owner.getBlockY(), owner.getBlockZ());
        LevelTerrain terrain = new LevelTerrain(owner.level());
        Direction right = owner.getDirection().getClockWise();
        for (Direction side : List.of(right, right.getOpposite(), owner.getDirection().getOpposite(),
                owner.getDirection())) {
            Cell candidate = origin.offset(side.getStepX() * 2, 0, side.getStepZ() * 2);
            if (PathFinder.standable(terrain, candidate)) {
                return candidate;
            }
        }
        return origin;
    }

    public CompletableFuture<ToolResult> routine(MinecraftServer server, Trigger trigger, Phrases.Slots slots) {
        ToolResult joined = spawn(server);
        return joined.error() ? CompletableFuture.completedFuture(joined) : triggers.run(trigger, slots);
    }

    public CompletableFuture<ToolResult> make(MinecraftServer server, String item, int count) {
        String id = Items.id(Items.item(item));
        return once(server, "make", id, Math.clamp(count, 1, 256));
    }

    public CompletableFuture<ToolResult> store(MinecraftServer server) {
        return once(server, "store", "", 1);
    }

    public CompletableFuture<ToolResult> guard(MinecraftServer server, int minutes) {
        return once(server, "guard", "", Math.clamp(minutes, 1, 120));
    }

    private CompletableFuture<ToolResult> once(MinecraftServer server, String action, String item, int count) {
        Trigger.Step step = new Trigger.Step(action, item, count, 0, 0, 0, "", false);
        return routine(server, new Trigger(action, new Trigger.Condition(TriggerParser.COMMAND, "", 16, 0, "self",
                List.of(action)), List.of(step), 0, 0), Phrases.Slots.NONE);
    }

    public ToolResult remove(MinecraftServer server, String reason) {
        reviveIn = 0;
        if (player == null) {
            return ToolResult.ok("No AI player in the world");
        }
        cancel(reason);
        server.getPlayerList().remove(player);
        player = null;
        Minecraft.getInstance().options.pauseOnLostFocus = pauseOnLostFocus;
        return ToolResult.ok(NAME + " left the world");
    }

    public CompletableFuture<ToolResult> start(Task next) {
        drop("Replaced by a new task");
        task = next;
        future = new CompletableFuture<>();
        return future;
    }

    public void cancel(String reason) {
        triggers.cancel(player);
        drop(reason);
    }

    private void drop(String reason) {
        if (task != null) {
            finish(ToolResult.fail(reason + " while " + task.describe()));
        }
        if (player != null) {
            Walker.halt(player);
        }
    }

    private void finish(ToolResult result) {
        CompletableFuture<ToolResult> done = future;
        lastResult = result.text();
        task = null;
        future = null;
        done.complete(result);
    }

    private void tick(MinecraftServer server) {
        if (player == null) {
            revive(server);
            return;
        }
        if (player.isDeadOrDying()) {
            BlockPos spot = player.blockPosition();
            Level level = player.level();
            GameType mode = player.gameMode.getGameModeForPlayer();
            remove(server, "The AI player died");
            lastResult = "The AI player died";
            deathSpot = spot;
            deathLevel = level;
            deathMode = mode;
            deadly = server.getTickCount() - revivedAt < DEADLY_TICKS;
            reviveIn = REVIVE_TICKS;
            return;
        }
        boolean permitted = !control.paused() && !control.readOnly() && control.granted(Consent.COMPANION);
        boolean escaping = permitted && !player.isPassenger() && lava.active(player);
        boolean surviving = permitted && !escaping && !player.isPassenger() && triggers.instincts().enabled()
                && survival.active(player, triggers.instincts());
        if (!permitted) {
            if (task != null || !triggers.active().isEmpty()) {
                cancel("Stopped by the player");
            }
        } else if (escaping) {
            interrupted = true;
        } else if (surviving) {
            interrupted = true;
        } else if (triggers.tick(player)) {
            interrupted = true;
        } else if (task != null) {
            runTask();
        }
        if (task == null && triggers.active().isEmpty() && player.isFallFlying()
                && player.getItemBySlot(EquipmentSlot.CHEST).has(DataComponents.GLIDER)) {
            start(FlyTask.touchDown(player));
        }
        if (task == null && triggers.active().isEmpty() && player.getVehicle() instanceof HappyGhast ghast) {
            anchor = anchor == null ? ghast.position() : anchor;
            ghast.setDeltaMovement(anchor.subtract(ghast.position()).scale(HOLD));
        } else {
            anchor = null;
        }
        if (task == null && player.getVehicle() instanceof ItemSteerable
                && player.getMainHandItem().getItem() instanceof FoodOnAStickItem) {
            Items.hold(player, stack -> !(stack.getItem() instanceof FoodOnAStickItem));
        }
        if (task == null && triggers.active().isEmpty() && !player.isPassenger() && triggers.instincts().enabled()) {
            player.setJumping(player.isEyeInFluid(FluidTags.WATER));
        }
        if (!permitted || task != null || !triggers.active().isEmpty() || player.isPassenger()
                || !triggers.instincts().enabled()) {
            care.busy();
        } else {
            Task rest = care.next(player, triggers.memory(), triggers.places(), triggers.instincts());
            if (rest != null) {
                start(rest);
            }
        }
        care.brace(player, permitted && triggers.instincts().on("ledge") && (task == null || task instanceof HuntTask));
        if (player.isChangingDimension()) {
            player.hasChangedDimension();
        }
        if (escaping) {
            lava.apply(player);
        }
        if (surviving) {
            survival.apply(player);
        }
        player.connection.resetPosition();
        player.doTick();
        player.level().getChunkSource().move(player);
    }

    private void revive(MinecraftServer server) {
        if (reviveIn == 0 || --reviveIn > 0 || control.paused() || control.readOnly()
                || !control.granted(Consent.COMPANION) || !triggers.instincts().enabled()) {
            return;
        }
        if (!spawn(server).error()) {
            player.setGameMode(deathMode);
            revivedAt = server.getTickCount();
            if (deadly) {
                lastResult = "Died twice in a row, so I am not going back. My items are at "
                        + deathSpot.toShortString();
            } else {
                start(new RecoverTask(deathSpot, deathLevel));
            }
        }
    }

    private void runTask() {
        try {
            if (interrupted) {
                interrupted = false;
                task.resume();
            }
            ToolResult result = task.tick(player);
            if (result != null) {
                Walker.halt(player);
                finish(result);
            }
        } catch (RuntimeException exception) {
            Walker.halt(player);
            finish(ToolResult.fail(String.valueOf(exception.getMessage())));
        }
    }
}
