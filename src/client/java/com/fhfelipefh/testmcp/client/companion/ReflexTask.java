package com.fhfelipefh.testmcp.client.companion;

import net.minecraft.world.entity.LivingEntity;
import com.google.gson.JsonParser;
import com.google.gson.JsonObject;
import com.fhfelipefh.testmcp.trigger.ChestMemory;
import com.fhfelipefh.testmcp.trigger.PlaceStore;
import com.fhfelipefh.testmcp.trigger.Phrases;
import java.util.concurrent.CompletableFuture;
import com.fhfelipefh.testmcp.mcp.ToolResult;
import com.fhfelipefh.testmcp.path.Cell;
import com.fhfelipefh.testmcp.trigger.Trigger;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.List;

public class ReflexTask implements Task {

    private static final double MELEE = 3.0;
    private static final int FLEE_MARGIN = 5;
    private static final int FLEE_REPATH = 10;
    private static final double NEAR_OWNER = 3.0;
    private static final double DROP_RADIUS = 8.0;
    private static final int STEP_TIMEOUT = 600;
    private static final int SEARCH_RADIUS = 256;
    private static final int ERRAND_TIMEOUT = 12000;
    private static final int DEFAULT_COUNT = 1;
    private static final int MAX_REPEATS = 64;
    private static final int DROP_DELAY = 10;
    private static final int EAT_TICKS = 40;
    private static final int REPATH_TICKS = 10;

    private final Trigger trigger;
    private final Entity target;
    private final Phrases.Slots slots;
    private final PlaceStore places;
    private final ChestMemory memory;
    private Trigger.Step current;
    private int repeats;
    private final CompletableFuture<ToolResult> outcome = new CompletableFuture<>();
    private Task errand;
    private BlockPos scene;
    private Walker walker;
    private HuntTask defence;
    private int index;
    private int ticks;
    private final StringBuilder notes = new StringBuilder();

    ReflexTask(Trigger trigger, Entity target, Phrases.Slots slots, PlaceStore places, ChestMemory memory) {
        this.memory = memory;
        this.slots = slots;
        this.places = places;
        this.trigger = trigger;
        this.target = target;
    }

    Trigger trigger() {
        return trigger;
    }

    CompletableFuture<ToolResult> outcome() {
        return outcome;
    }

    @Override
    public void resume() {
        walker = null;
        if (errand != null) {
            errand.resume();
        }
    }

    @Override
    public String describe() {
        return "trigger " + trigger.name() + ", action "
                + trigger.actions().get(Math.min(index, trigger.actions().size() - 1)).action();
    }

    @Override
    public ToolResult tick(AiPlayer player) {
        if (scene == null) {
            scene = target == null ? player.blockPosition() : target.blockPosition();
        }
        Trigger.Step raw = trigger.actions().get(index);
        if (ticks == 0) {
            if (repeats == 0 && !holds(player, raw.only()) || !holds(player, raw.loop())) {
                return advance(player);
            }
            try {
                current = resolve(player, raw);
            } catch (IllegalArgumentException exception) {
                return ToolResult.fail("step " + (index + 1) + ": " + exception.getMessage());
            }
        }
        Trigger.Step step = current;
        if (ticks++ > (errand == null ? STEP_TIMEOUT : ERRAND_TIMEOUT) && !step.action().equals("guard") && !step.action().equals("sleep")) {
            return ToolResult.fail(step.action() + " took too long");
        }
        ToolResult result = run(player, step);
        if (result == null) {
            return null;
        }
        if (result.error()) {
            return ToolResult.fail("step " + (index + 1) + " of " + trigger.actions().size() + ", " + step.action()
                    + " " + step.item() + ": " + result.text() + ". Done before: " + notes);
        }
        notes.append(step.action()).append(": ").append(result.text()).append("; ");
        if (raw.loop() != null && holds(player, raw.loop()) && ++repeats < MAX_REPEATS) {
            reset(player);
            return null;
        }
        return advance(player);
    }

    private void reset(AiPlayer player) {
        walker = null;
        errand = null;
        ticks = 0;
        Walker.halt(player);
    }

    private ToolResult advance(AiPlayer player) {
        reset(player);
        repeats = 0;
        return ++index < trigger.actions().size() ? null : ToolResult.ok(notes.toString());
    }

    private static boolean holds(AiPlayer player, Trigger.Condition condition) {
        return condition == null || TriggerEngine.situation(player, -1).matches(condition);
    }

    private Trigger.Step resolve(AiPlayer player, Trigger.Step step) {
        String item = step.item().equals(Phrases.ITEM) ? Items.resolve(slots.item()) : step.item();
        int x = step.x();
        int y = step.y();
        int z = step.z();
        if (!step.place().isEmpty()) {
            String name = step.place().equals(Phrases.PLACE) ? slots.place() : step.place();
            PlaceStore.Place place = places.forWorld(player.level().getServer().getWorldData().getLevelName())
                    .get(name);
            if (place == null) {
                throw new IllegalArgumentException("Unknown place " + name);
            }
            x = place.x();
            y = place.y();
            z = place.z();
        }
        return new Trigger.Step(step.action(), item, step.count(), x, y, z, step.message(), step.deliver(), "",
                null, null, step.data());
    }

    private ToolResult run(AiPlayer player, Trigger.Step step) {
        return switch (step.action()) {
            case "equip" -> equip(player, step);
            case "attack" -> attack(player);
            case "defend" -> defend(player);
            case "collect_drops" -> collect(player, step);
            case "give_owner" -> give(player, step);
            case "eat" -> eat(player, step);
            case "heal_owner" -> heal(player);
            case "flee" -> flee(player);
            case "goto_owner" -> approach(player, owner(player), NEAR_OWNER);
            case "goto" -> walk(player, new Cell(step.x(), step.y(), step.z()), 1.5);
            case "deposit" -> deposit(player, step);
            case "take" -> withdraw(player, step);
            case "fell", "mine", "collect", "portal", "fill_bucket", "farm", "breed", "fish", "break", "make", "build", "hunt", "follow", "store", "guard", "search", "sleep", "light" -> errand(player, step);
            case "use" -> click(player, step);
            case "craft" -> Interactions.craft(player, Items.item(step.item()), count(step));
            default -> say(player, step);
        };
    }

    private int count(Trigger.Step step) {
        if (step.count() > 0) {
            return step.count();
        }
        return slots.number() > 0 ? slots.number() : DEFAULT_COUNT;
    }

    private ToolResult errand(AiPlayer player, Trigger.Step step) {
        if (errand == null) {
            errand = switch (step.action()) {
                case "fell" -> new FellTask(Math.min(count(step), 256), step.deliver());
                case "mine" -> new MineTask(Items.block(step.item()), Math.min(count(step), 64));
                case "collect" -> new CollectTask(Items.block(step.item()), Math.min(count(step), 256));
                case "fill_bucket" -> new BucketTask(step.item().substring(step.item().indexOf(':') + 1));
                case "farm" -> new FarmTask(memory, places);
                case "break" -> new BreakTask(new BlockPos(step.x(), step.y(), step.z()));
                case "breed" -> new BreedTask(step.item(), count(step));
                case "fish" -> new FishTask(count(step));
                case "make" -> new MakeTask(step.item(), Math.min(count(step), 256), memory, places);
                case "search" -> new SearchTask(step.item(), SEARCH_RADIUS, places);
                case "sleep" -> new SleepTask();
                case "light" -> new LightTask(Math.clamp(count(step), 4, 48), memory, places);
                case "build" -> build(player, step);
                case "hunt" -> new HuntTask(step.item(), Math.min(count(step), 64));
                case "follow" -> new TimedTask(new FollowTask(() -> owner(player)), Math.min(count(step), 590));
                case "store" -> new StoreTask(memory);
                case "guard" -> new TimedTask(new GuardTask(places.forWorld(
                        player.level().getServer().getWorldData().getLevelName())),
                        Math.min(count(step), 120) * 60);
                default -> new PortalTask();
            };
        }
        return errand.tick(player);
    }

    private static Task build(AiPlayer player, Trigger.Step step) {
        ServerPlayer owner = owner(player);
        BlockPos anchor = owner == null ? player.blockPosition() : owner.blockPosition();
        JsonObject data = JsonParser.parseString(step.data()).getAsJsonObject();
        return new BuildTask(Blueprint.placements(data).stream().map(placement -> new BuildTask.Placement(
                placement.pos().offset(anchor), placement.block(), placement.facing())).toList(),
                data.has("replace") && data.get("replace").getAsBoolean());
    }

    private static ServerPlayer owner(AiPlayer player) {
        return Companion.owner(player.level().getServer());
    }

    private static ToolResult equip(AiPlayer player, Trigger.Step step) {
        return Items.hold(player, stack -> !stack.isEmpty() && Items.id(stack.getItem()).equals(step.item()))
                ? ToolResult.ok(step.item()) : ToolResult.fail("no " + step.item() + " in the inventory");
    }

    private ToolResult attack(AiPlayer player) {
        if (target instanceof Player) {
            return ToolResult.fail("players are never attacked");
        }
        if (target.isRemoved() || !target.isAlive()) {
            return ToolResult.ok(target.isAlive() ? "target lost" : "killed");
        }
        scene = target.blockPosition();
        if (player.distanceTo(target) > MELEE) {
            ToolResult moved = approach(player, target, MELEE - 0.5);
            return moved != null && moved.error() ? moved : null;
        }
        Walker.halt(player);
        walker = null;
        Actions.face(player, target.getEyePosition());
        if (player.getAttackStrengthScale(0.5F) >= 1.0F) {
            player.attack(target);
            player.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
        }
        return null;
    }

    private ToolResult collect(AiPlayer player, Trigger.Step step) {
        List<ItemEntity> drops = player.level().getEntitiesOfClass(ItemEntity.class,
                player.getBoundingBox().inflate(DROP_RADIUS), drop -> drop.isAlive()
                        && (step.item().isEmpty() || Items.id(drop.getItem().getItem()).equals(step.item()))
                        && Vec3.atCenterOf(scene).distanceTo(drop.position()) <= DROP_RADIUS);
        if (drops.isEmpty()) {
            return ticks > DROP_DELAY ? ToolResult.ok("ground is clear") : null;
        }
        ItemEntity drop = drops.stream().min(Comparator.comparingDouble(player::distanceTo)).orElseThrow();
        if (Math.hypot(drop.getX() - player.getX(), drop.getZ() - player.getZ()) < 1.6) {
            walker = null;
            Actions.face(player, drop.position());
            player.zza = 0.6F;
            return null;
        }
        ToolResult moved = approach(player, drop, 1.0);
        return moved != null && moved.error() ? moved : null;
    }

    private ToolResult give(AiPlayer player, Trigger.Step step) {
        if (Items.count(player, Items.item(step.item())) == 0) {
            return ToolResult.ok("no " + step.item() + " to deliver");
        }
        ToolResult moved = approach(player, owner(player), NEAR_OWNER);
        if (moved == null || moved.error()) {
            return moved;
        }
        return Interactions.give(player, owner(player), Items.item(step.item()), count(step));
    }

    private ToolResult eat(AiPlayer player, Trigger.Step step) {
        if (ticks > 1) {
            return ticks > EAT_TICKS && !player.isUsingItem() ? ToolResult.ok("ate") : null;
        }
        boolean held = Items.hold(player, stack -> !stack.isEmpty() && stack.has(DataComponents.FOOD)
                && (step.item().isEmpty() || Items.id(stack.getItem()).equals(step.item())));
        if (!held) {
            return ToolResult.fail("no food");
        }
        ItemStack food = player.getMainHandItem();
        player.gameMode.useItem(player, player.level(), food, InteractionHand.MAIN_HAND);
        return player.isUsingItem() ? null : ToolResult.ok("not hungry");
    }

    private ToolResult heal(AiPlayer player) {
        ServerPlayer owner = owner(player);
        ToolResult moved = approach(player, owner, NEAR_OWNER);
        if (moved == null || moved.error()) {
            return moved;
        }
        if (!Items.hold(player, ReflexTask::healing)) {
            return ToolResult.fail("no splash healing potion in the inventory");
        }
        Actions.face(player, owner.position());
        player.gameMode.useItem(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
        return ToolResult.ok("threw a healing potion");
    }

    private static boolean healing(ItemStack stack) {
        PotionContents contents = stack.get(DataComponents.POTION_CONTENTS);
        if (contents == null || !Items.id(stack.getItem()).equals("minecraft:splash_potion")) {
            return false;
        }
        for (MobEffectInstance effect : contents.getAllEffects()) {
            if (effect.is(MobEffects.INSTANT_HEALTH)) {
                return true;
            }
        }
        return false;
    }

    private ToolResult defend(AiPlayer player) {
        if (defence == null) {
            LivingEntity attacker = Instincts.attacker(player);
            if (attacker == null) {
                return ToolResult.ok("nobody attacking");
            }
            defence = new HuntTask(attacker);
        }
        return defence.tick(player);
    }

    private ToolResult flee(AiPlayer player) {
        Vec3 threat = target != null && target.isAlive() ? target.position() : Vec3.atCenterOf(scene);
        double wanted = trigger.when().radius() + FLEE_MARGIN;
        if (player.position().distanceTo(threat) >= wanted) {
            return ToolResult.ok("away");
        }
        if (walker == null || ticks % FLEE_REPATH == 0) {
            Vec3 away = player.position().subtract(threat).multiply(1, 0, 1);
            Vec3 heading = away.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : away.normalize();
            Vec3 goal = threat.add(heading.scale(wanted + 2));
            Cell aim = new Cell((int) Math.floor(goal.x), player.getBlockY(), (int) Math.floor(goal.z));
            walker = new Walker(cell -> Math.hypot(cell.x() + 0.5 - threat.x, cell.z() + 0.5 - threat.z) >= wanted,
                    aim);
        }
        Walker.State state = walker.tick(player);
        player.setSprinting(true);
        return state == Walker.State.FAILED ? ToolResult.fail("no way out") : null;
    }

    private ToolResult click(AiPlayer player, Trigger.Step step) {
        BlockPos pos = new BlockPos(step.x(), step.y(), step.z());
        if (player.getEyePosition().distanceTo(Vec3.atCenterOf(pos)) > 5.0) {
            if (walker == null) {
                walker = BreakTask.reaching(pos);
            }
            return walker.tick(player) == Walker.State.FAILED ? ToolResult.fail("cannot reach the block") : null;
        }
        return Interactions.use(player, pos, step.item().isEmpty() ? null : Items.item(step.item()));
    }

    private ToolResult deposit(AiPlayer player, Trigger.Step step) {
        BlockPos chest = new BlockPos(step.x(), step.y(), step.z());
        if (Items.count(player, Items.item(step.item())) == 0) {
            return ToolResult.ok("no " + step.item() + " to store");
        }
        if (player.getEyePosition().distanceTo(Vec3.atCenterOf(chest)) > 5.0) {
            if (walker == null) {
                walker = BreakTask.reaching(chest);
            }
            return walker.tick(player) == Walker.State.FAILED ? ToolResult.fail("cannot reach the chest") : null;
        }
        return Interactions.container(player, chest, "put", Items.item(step.item()), count(step));
    }

    private ToolResult withdraw(AiPlayer player, Trigger.Step step) {
        BlockPos chest = new BlockPos(step.x(), step.y(), step.z());
        if (player.getEyePosition().distanceTo(Vec3.atCenterOf(chest)) > 5.0) {
            if (walker == null) {
                walker = BreakTask.reaching(chest);
            }
            return walker.tick(player) == Walker.State.FAILED ? ToolResult.fail("cannot reach the chest") : null;
        }
        return Interactions.container(player, chest, "take", Items.item(step.item()), count(step));
    }

    private static ToolResult say(AiPlayer player, Trigger.Step step) {
        ServerPlayer owner = owner(player);
        if (owner != null) {
            owner.sendSystemMessage(Component.translatable("testmcp.companion.reply", step.message()));
        }
        return ToolResult.ok("said");
    }

    private ToolResult approach(AiPlayer player, Entity goal, double distance) {
        if (goal == null || goal.level() != player.level()) {
            return ToolResult.fail("not in this dimension");
        }
        if (player.distanceTo(goal) <= distance) {
            Walker.halt(player);
            walker = null;
            return ToolResult.ok("there");
        }
        Cell aim = new Cell(goal.getBlockX(), goal.getBlockY(), goal.getBlockZ());
        if (walker == null || ticks % REPATH_TICKS == 0) {
            walker = new Walker(cell -> cell.distance(aim) <= Math.max(1.0, distance - 1), aim);
        }
        return walker.tick(player) == Walker.State.FAILED
                ? ToolResult.fail("no path to " + BuiltInRegistries.ENTITY_TYPE.getKey(goal.getType())) : null;
    }

    private ToolResult walk(AiPlayer player, Cell aim, double distance) {
        if (walker == null) {
            walker = new Walker(cell -> cell.distance(aim) <= distance, aim);
        }
        return switch (walker.tick(player)) {
            case MOVING -> null;
            case ARRIVED -> ToolResult.ok("arrived");
            case FAILED -> ToolResult.fail("no path");
        };
    }
}
