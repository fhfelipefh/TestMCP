package com.fhfelipefh.testmcp.client.companion;

import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.Level;
import com.fhfelipefh.testmcp.mcp.ToolResult;
import com.fhfelipefh.testmcp.path.Cell;
import com.fhfelipefh.testmcp.path.PathFinder;
import com.fhfelipefh.testmcp.pilot.Flight;
import com.fhfelipefh.testmcp.pilot.FlightPilot;
import com.fhfelipefh.testmcp.pilot.Heading;
import com.fhfelipefh.testmcp.pilot.LaunchShaft;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

public class FlyTask implements Task {

    private static final double MARGIN = 1.2;
    private static final double LANDED = 64;
    private static final int TAKEOFF_TICKS = 60;
    private static final int LAUNCH_SEARCH = 24;
    private static final int SKY = 24;
    private static final int ROOFED_SKY = 6;
    private static final int ROOFED_SEARCH = 40;
    private static final int ROOFED_PITCH = -20;
    private static final int OPEN_PITCH = -45;
    private static final int SPOTS_TRIED = 8;
    private static final int HOPS = 5;
    private static final int DIG_SEARCH = 8;
    private static final int DIG_REACH = 5;
    private static final int WIDE_BUDGET = 12;
    private static final int DIGS = 3;
    private static final int LAUNCH_TRIES = 24;
    private static final int SETTLE = 10;
    private static final double AT_REST = 0.1;
    private static final int BOUNCE = 5;
    private static final double HOP_GAIN = 16;
    private static final int ROCKET_REACH = 40;
    private static final int ROCKET_RESERVE = 3;
    private static final int SWIM_SEARCH = 64;
    private static final int PATIENCE = 800;
    private static final int WEAR_RESERVE = 45;
    private static final int ROOFED_ROCKETS = 12;

    private double x;
    private double z;
    private final int altitude;
    private FlightPilot pilot;
    private Walker walker;
    private double best;
    private double left;
    private int height;
    private int ticks;
    private int stalled;
    private boolean airborne;
    private String ending;
    private final Set<Cell> unreachable = new HashSet<>();
    private Cell goingTo;
    private double launched;
    private boolean narrow;
    private final List<BlockPos> clearing = new ArrayList<>();
    private Cell digSpot;
    private BreakTask breaking;
    private int digs;
    private int broken;
    private int settled;
    private int aloft;
    private int hops;
    private boolean risky;

    public FlyTask(double x, double z, int altitude) {
        this.x = x;
        this.z = z;
        this.altitude = altitude;
        resume();
    }

    private void hop() {
        pilot = new FlightPilot(x, z, altitude, MARGIN);
        walker = null;
        unreachable.clear();
        airborne = false;
        ending = null;
        settled = 0;
        ticks = 0;
        stalled = 0;
        best = Double.MAX_VALUE;
    }

    public FlyTask risking(boolean accepted) {
        risky = accepted;
        return this;
    }

    public void redirect(double nextX, double nextZ) {
        x = nextX;
        z = nextZ;
        pilot = new FlightPilot(x, z, altitude, MARGIN);
        best = Double.MAX_VALUE;
        stalled = 0;
        ending = null;
    }

    public static FlyTask touchDown(AiPlayer player) {
        FlyTask task = new FlyTask(player.getX(), player.getZ(), player.level().getMinY());
        task.airborne = true;
        return task;
    }

    @Override
    public String describe() {
        return "flying to " + (int) x + ", " + (int) z + ", " + (int) left + " blocks left at y " + height
                + (pilot.landing() ? ", landing" : "")
                + (digSpot == null ? "" : ", clearing space to take off");
    }

    @Override
    public void resume() {
        pilot = new FlightPilot(x, z, altitude, MARGIN);
        walker = null;
        best = Double.MAX_VALUE;
        ticks = 0;
        stalled = 0;
        airborne = false;
        ending = null;
        settled = 0;
        unreachable.clear();
        launched = Double.MAX_VALUE;
        hops = 0;
        narrow = false;
        stopDigging();
        digs = 0;
    }

    @Override
    public ToolResult tick(AiPlayer player) {
        if (!player.getItemBySlot(EquipmentSlot.CHEST).is(Items.ELYTRA)) {
            return ToolResult.fail("Equip an elytra first");
        }
        left = Math.hypot(x - player.getX(), z - player.getZ());
        airborne = airborne || player.isFallFlying();
        height = player.getBlockY();
        if (player.isInLava()) {
            settled = 0;
            return null;
        }
        if (airborne && (player.onGround() || player.isInWater())) {
            aloft = 0;
            player.stopFallFlying();
            if (!player.isInWater()) {
                player.setShiftKeyDown(true);
                if (settled++ < SETTLE || player.getDeltaMovement().horizontalDistance() > AT_REST) {
                    return null;
                }
                player.setShiftKeyDown(false);
            }
            String where = player.blockPosition().toShortString() + ", health " + (int) player.getHealth()
                    + (player.isInWater() ? ", in water" : "");
            if (pilot.diverted()) {
                return ToolResult.fail("No safe way to the target, turned back and landed at " + where);
            }
            if (left >= LANDED && air(player).roofed() && !player.isInWater() && left < launched - HOP_GAIN
                    && ++hops < HOPS) {
                hop();
                return null;
            }
            String dug = broken == 0 ? "" : ", broke " + broken + " blocks to take off";
            return left < LANDED
                    ? ToolResult.ok("Landed " + (int) left + " blocks from the target, at " + where + dug)
                    : ToolResult.fail("Came down " + (int) left + " blocks short, at " + where
                    + (ending == null ? "" : ", " + ending));
        }
        if (!airborne) {
            return takeOff(player);
        }
        if (settled > 0 && aloft++ < BOUNCE) {
            return null;
        }
        settled = 0;
        player.setShiftKeyDown(false);
        if (!player.isFallFlying()) {
            if (player.getDeltaMovement().y < 0) {
                player.tryToStartFallFlying();
            }
            return null;
        }
        if (left < best - 4) {
            best = left;
            stalled = 0;
        }
        Vec3 motion = player.getDeltaMovement();
        Flight flight = new Flight(player.getX(), player.getY(), player.getZ(), motion.x, motion.y, motion.z);
        LevelAirspace air = air(player);
        if (stalled++ > PATIENCE && !pilot.landing()) {
            stalled = 0;
            pilot.abandon(flight);
        }
        boolean deadly = air.surface(player.getBlockX(), player.getBlockZ()) <= air.bottom()
                || air.roofed() && !air.landable(player.getBlockX(), player.getBlockZ());
        if (deadly && rockets(player) < pilot.refugeDistance(flight) / ROCKET_REACH + ROCKET_RESERVE) {
            pilot.divert();
        }
        if (ending == null && (wear(player) <= WEAR_RESERVE || lowOnRockets(player, air))) {
            ending = wear(player) <= WEAR_RESERVE ? "the elytra is about to break" : "keeping the last rockets";
            pilot.comeDown(flight, air);
        }
        apply(player, pilot.steer(flight, air));
        return null;
    }

    private ToolResult takeOff(AiPlayer player) {
        if (!player.isFallFlying() && player.level().dimension() == Level.NETHER && FireWard.drinking(player)) {
            return null;
        }
        if (!risky && hops == 0 && player.level().dimension() == Level.NETHER && !player.gameMode.isCreative()
                && !player.hasEffect(MobEffects.FIRE_RESISTANCE)) {
            return ToolResult.fail("Flying over Nether lava without fire resistance can kill me and lose my items. "
                    + "Give me a fire resistance potion, walk with ai_goto, or call ai_fly with risky true");
        }
        if (digSpot != null) {
            return excavate(player);
        }
        if (walker != null || player.isInWater()
                || player.onGround() && (unreachable.contains(Walker.cell(player))
                || !openSky(player, player.getBlockX(), player.getBlockY(), player.getBlockZ()))) {
            return walkOut(player);
        }
        if (wear(player) <= WEAR_RESERVE) {
            return ToolResult.fail("Your elytra is about to break, " + (int) left + " blocks short");
        }
        if (lowOnRockets(player, air(player))) {
            return ToolResult.fail("Only " + rockets(player) + " rockets left, carry more than " + ROOFED_ROCKETS
                    + " to fly under a roof, " + (int) left + " blocks short");
        }
        if (Hands.hold(player, Items.FIREWORK_ROCKET) != null) {
            return ToolResult.fail(hops == 0 ? "You need firework rockets"
                    : "Ran out of firework rockets, " + (int) left + " blocks short");
        }
        if (ticks++ > TAKEOFF_TICKS) {
            return ToolResult.fail("Could not take off");
        }
        launched = left;
        Flight flight = new Flight(player.getX(), player.getY(), player.getZ(), 0, 0, 0);
        Heading aim = pilot.launch(flight, air(player), air(player).roofed() ? ROOFED_PITCH : OPEN_PITCH);
        if (player.onGround() && !aim.boost()) {
            unreachable.add(Walker.cell(player));
            return unreachable.size() < LAUNCH_TRIES ? null : squeeze(player, "No clear way to take off from here");
        }
        player.setYRot(aim.yaw());
        player.setYHeadRot(aim.yaw());
        player.setXRot(aim.pitch());
        player.setJumping(player.onGround());
        if (!player.onGround() && player.getDeltaMovement().y < 0 && player.tryToStartFallFlying()) {
            player.setJumping(false);
            airborne = true;
            if (aim.boost()) {
                rocket(player);
            }
        }
        return null;
    }

    private ToolResult walkOut(AiPlayer player) {
        if (walker == null) {
            Cell spot = openSpot(player);
            if (spot == null) {
                return squeeze(player, "No open sky nearby to take off from, and no safe roof to break");
            }
            goingTo = spot;
            walker = new Walker(cell -> cell.x() == spot.x() && cell.z() == spot.z(), spot);
        }
        switch (walker.tick(player)) {
            case ARRIVED -> walker = null;
            case FAILED -> {
                unreachable.add(goingTo);
                walker = null;
                if (unreachable.size() >= SPOTS_TRIED) {
                    return squeeze(player, "Cannot walk to open sky to take off");
                }
            }
            case MOVING -> {
            }
        }
        return null;
    }

    private static LevelAirspace air(AiPlayer player) {
        return new LevelAirspace(player.level(), player.getBlockY());
    }

    private static int wear(AiPlayer player) {
        ItemStack elytra = player.getItemBySlot(EquipmentSlot.CHEST);
        return elytra.isDamageableItem() ? elytra.getMaxDamage() - elytra.getDamageValue() : Integer.MAX_VALUE;
    }

    private static boolean lowOnRockets(AiPlayer player, LevelAirspace air) {
        return air.roofed() && !player.gameMode.isCreative() && rockets(player) <= ROOFED_ROCKETS;
    }

    private static int rockets(AiPlayer player) {
        Inventory inventory = player.getInventory();
        int count = 0;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            if (inventory.getItem(slot).is(Items.FIREWORK_ROCKET)) {
                count += inventory.getItem(slot).getCount();
            }
        }
        return count;
    }

    private ToolResult squeeze(AiPlayer player, String failure) {
        if (!narrow && air(player).roofed()) {
            narrow = true;
            unreachable.clear();
            return null;
        }
        return digs++ < DIGS && planDig(player) ? null : ToolResult.fail(failure);
    }

    private static void explore(AiPlayer player, Predicate<Cell> goal) {
        Cell start = Walker.cell(player);
        PathFinder.find(new LevelTerrain(player.level()), start, goal, start, PathFinder.DEFAULT_NODES);
    }

    private boolean planDig(AiPlayer player) {
        LevelAirspace air = air(player);
        LevelCeiling ceiling = new LevelCeiling(player.level());
        int sky = air.roofed() ? ROOFED_SKY : SKY;
        Shaft best = new Shaft();
        explore(player, feet -> {
            int away = Math.abs(feet.x() - player.getBlockX()) + Math.abs(feet.z() - player.getBlockZ());
            if (away > DIG_SEARCH || unreachable.contains(feet)) {
                return false;
            }
            for (int width = 1; width >= 0; width--) {
                Optional<List<Cell>> plan = LaunchShaft.plan(ceiling, feet, width, DIG_REACH, sky);
                if (plan.isEmpty() || width == 1 && plan.get().size() > WIDE_BUDGET) {
                    continue;
                }
                best.offer(feet, plan.get(), width == 0, plan.get().size() + away + (width == 0 ? WIDE_BUDGET : 0));
            }
            return false;
        });
        if (best.spot == null) {
            return false;
        }
        Cell chosen = best.spot;
        digSpot = chosen;
        narrow = best.thin;
        walker = new Walker(cell -> cell.x() == chosen.x() && cell.z() == chosen.z(), chosen);
        clearing.clear();
        best.blocks.forEach(cell -> clearing.add(new BlockPos(cell.x(), cell.y(), cell.z())));
        return true;
    }

    private static final class Shaft {

        private Cell spot;
        private List<Cell> blocks = List.of();
        private boolean thin;
        private int price = Integer.MAX_VALUE;

        private void offer(Cell feet, List<Cell> plan, boolean narrowed, int cost) {
            if (cost < price) {
                price = cost;
                spot = feet;
                blocks = plan;
                thin = narrowed;
            }
        }
    }

    private ToolResult excavate(AiPlayer player) {
        if (walker != null) {
            Walker.State walked = walker.tick(player);
            if (walked == Walker.State.FAILED) {
                unreachable.add(digSpot);
                stopDigging();
            } else if (walked == Walker.State.ARRIVED) {
                walker = null;
            }
            return null;
        }
        if (breaking != null) {
            ToolResult result = breaking.tick(player);
            if (result == null) {
                return null;
            }
            breaking = null;
            if (result.error()) {
                return ToolResult.fail("Cannot clear space to take off: " + result.text());
            }
            broken++;
            return null;
        }
        if (!clearing.isEmpty()) {
            breaking = new BreakTask(clearing.removeFirst());
            return null;
        }
        digSpot = null;
        return null;
    }

    private void stopDigging() {
        digSpot = null;
        breaking = null;
        walker = null;
        clearing.clear();
    }

    private Cell openSpot(AiPlayer player) {
        LevelAirspace air = air(player);
        Set<Cell> reachable = player.isInWater() ? Set.of() : reachable(player);
        int reach = player.isInWater() ? SWIM_SEARCH : air.roofed() ? ROOFED_SEARCH : LAUNCH_SEARCH;
        for (int radius = 0; radius <= reach; radius++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    int column = player.getBlockX() + dx;
                    int row = player.getBlockZ() + dz;
                    int surface = air.surface(column, row);
                    Cell cell = new Cell(column, surface, row);
                    if (Math.max(Math.abs(dx), Math.abs(dz)) == radius
                            && (player.isInWater() || Math.abs(surface - player.getBlockY()) < 6
                            && reachable.contains(cell))
                            && air.landable(column, row) && openSky(player, column, surface, row)
                            && !unreachable.contains(cell)) {
                        return cell;
                    }
                }
            }
        }
        return null;
    }

    private static Set<Cell> reachable(AiPlayer player) {
        Set<Cell> cells = new HashSet<>();
        explore(player, cell -> {
            cells.add(cell);
            return false;
        });
        return cells;
    }

    private boolean openSky(AiPlayer player, int column, int from, int row) {
        LevelAirspace air = air(player);
        int sky = air.roofed() ? ROOFED_SKY : SKY;
        int width = narrow ? 0 : 1;
        for (int dx = -width; dx <= width; dx++) {
            for (int dz = -width; dz <= width; dz++) {
                for (int up = 2; up < sky; up++) {
                    if (air.solid(column + dx, from + up, row + dz)) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    private void apply(AiPlayer player, Heading heading) {
        player.setYRot(heading.yaw());
        player.setYHeadRot(heading.yaw());
        player.setXRot(heading.pitch());
        if (heading.boost() && Hands.hold(player, Items.FIREWORK_ROCKET) == null) {
            rocket(player);
        }
    }

    private static void rocket(AiPlayer player) {
        player.gameMode.useItem(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
    }
}
