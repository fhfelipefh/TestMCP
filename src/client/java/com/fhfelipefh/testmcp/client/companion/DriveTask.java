package com.fhfelipefh.testmcp.client.companion;

import net.minecraft.world.entity.animal.pig.Pig;
import com.fhfelipefh.testmcp.mcp.ToolResult;
import com.fhfelipefh.testmcp.path.Cell;
import com.fhfelipefh.testmcp.pilot.RoutePlanner;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ItemSteerable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.animal.happyghast.HappyGhast;
import net.minecraft.world.entity.monster.Strider;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import net.minecraft.world.item.FoodOnAStickItem;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

public class DriveTask implements Task {

    private static final double ARRIVED = 2.5;
    private static final double CLOSE_ENOUGH = 8;
    private static final double HOVER_ARRIVED = 5;
    private static final double BOAT_SPEED = 0.3;
    private static final double CART_SPEED = 0.25;
    private static final double SWIM_SPEED = 0.15;
    private static final double SWIM_LIFT = 0.08;
    private static final double BANK_HOP = 0.35;
    private static final int SAFE_DROP = 3;
    private static final int ESCAPE_DROP = 8;
    private static final int RANGE = 40;
    private static final int REPLAN_TICKS = 20;
    private static final int STUCK_TICKS = 40;
    private static final int RETRIES = 10;
    private static final int PATIENCE = 900;
    private static final double RIDER_ROOM = 1.0;
    private static final double HOVER_WIDTH = 3;
    private static final double HOVER_LOOK = 24;
    private static final double HOVER_CLEARANCE = 3;
    private static final double HOVER_SPEED = 0.3;
    private static final double HOVER_CLIMB = 0.1;
    private static final double HOVER_SLOWDOWN = 24;
    private static final int HOVER_PATIENCE = 60;
    private static final int HOVER_TURN = 45;
    private static final int HOVER_HEADINGS = 8;

    private final double x;
    private final double z;
    private final Set<Cell> avoided = new HashSet<>();
    private List<Cell> route = List.of();
    private Vec3 anchor;
    private double best;
    private double left;
    private int ticks;
    private int stalled;
    private int retries;

    public DriveTask(double x, double z) {
        this.x = x;
        this.z = z;
        resume();
    }

    @Override
    public String describe() {
        return "driving to " + (int) x + ", " + (int) z + ", " + (int) left + " blocks left";
    }

    @Override
    public void resume() {
        avoided.clear();
        route = List.of();
        anchor = null;
        best = Double.MAX_VALUE;
        ticks = 0;
        stalled = 0;
        retries = 0;
    }

    @Override
    public ToolResult tick(AiPlayer player) {
        Entity vehicle = player.getVehicle();
        if (vehicle == null) {
            return ToolResult.fail("Not riding anything, use ai_use on the mount first");
        }
        left = Math.hypot(x - vehicle.getX(), z - vehicle.getZ());
        if (left < best - 1) {
            best = left;
            stalled = 0;
        }
        if (left < (vehicle instanceof HappyGhast ? HOVER_ARRIVED : ARRIVED)) {
            stop(player, vehicle);
            if (vehicle instanceof Pig) {
                player.stopRiding();
                return ToolResult.ok("Arrived riding and got off the pig, so it does not carry you away");
            }
            return ToolResult.ok("Arrived riding");
        }
        if (stalled++ > PATIENCE || retries > RETRIES) {
            stop(player, vehicle);
            if (left < CLOSE_ENOUGH) {
                return ToolResult.ok("Stopped " + (int) left + " blocks away, as close as the ground allows");
            }
            String where = wet(player) ? ", the target is in water this mount cannot cross" : "";
            return ToolResult.fail("No way found, stopped " + (int) left + " blocks away" + where);
        }
        if (vehicle instanceof AbstractMinecart) {
            push(player, vehicle, x, z, CART_SPEED);
            return null;
        }
        if (vehicle instanceof ItemSteerable) {
            Items.hold(player, stack -> stack.getItem() instanceof FoodOnAStickItem);
        }
        if (vehicle instanceof LivingEntity mount && mount.getControllingPassenger() != player) {
            stop(player, vehicle);
            return ToolResult.fail("That mount cannot be steered, it may need a saddle or harness");
        }
        if (vehicle instanceof HappyGhast) {
            fly(player, vehicle);
            return null;
        }
        return follow(player, vehicle);
    }

    private ToolResult follow(AiPlayer player, Entity vehicle) {
        Cell here = new Cell(vehicle.getBlockX(), (int) Math.floor(vehicle.getY() + 0.5), vehicle.getBlockZ());
        boolean stuck = ticks % STUCK_TICKS == STUCK_TICKS - 1 && anchor != null
                && anchor.distanceTo(vehicle.position()) < 1;
        if (stuck && !route.isEmpty()) {
            avoided.add(route.getFirst());
            retries++;
        }
        if (ticks % STUCK_TICKS == 0 || anchor == null) {
            anchor = vehicle.position();
        }
        if (stuck || ticks % REPLAN_TICKS == 0) {
            route = plan(player, vehicle, here, SAFE_DROP);
            if (route.isEmpty()) {
                route = plan(player, vehicle, here, ESCAPE_DROP);
            }
            if (route.isEmpty()) {
                retries++;
                avoided.clear();
            }
        }
        ticks++;
        while (route.size() > 1 && near(vehicle, route.getFirst())) {
            route = route.subList(1, route.size());
        }
        if (route.isEmpty()) {
            player.zza = 0.0F;
            return null;
        }
        Cell next = route.get(Math.min(1, route.size() - 1));
        if (vehicle instanceof AbstractHorse && vehicle.isInWater() && !vehicle.onGround()) {
            swim(player, vehicle, next.x() + 0.5, next.z() + 0.5);
            return null;
        }
        push(player, vehicle, next.x() + 0.5, next.z() + 0.5,
                vehicle instanceof AbstractBoat ? BOAT_SPEED : 0);
        return null;
    }

    private static void swim(AiPlayer player, Entity vehicle, double towardX, double towardZ) {
        push(player, vehicle, towardX, towardZ, SWIM_SPEED);
        Vec3 motion = vehicle.getDeltaMovement();
        double lift = vehicle.horizontalCollision ? BANK_HOP
                : vehicle.isEyeInFluid(FluidTags.WATER) ? SWIM_LIFT : motion.y;
        vehicle.setDeltaMovement(motion.x, lift, motion.z);
    }

    private boolean wet(AiPlayer player) {
        int column = (int) Math.floor(x);
        int row = (int) Math.floor(z);
        int top = player.level().getHeight(Heightmap.Types.WORLD_SURFACE, column, row) - 1;
        return player.level().getFluidState(new BlockPos(column, top, row)).is(FluidTags.WATER);
    }

    private List<Cell> plan(AiPlayer player, Entity vehicle, Cell here, int drop) {
        MountGround ground = new MountGround(player.level(), vehicle instanceof AbstractBoat,
                vehicle instanceof AbstractHorse, vehicle instanceof Strider, (int) Math.ceil(vehicle.getBbHeight() + RIDER_ROOM), drop);
        return RoutePlanner.plan(ground, here, (int) Math.floor(x), (int) Math.floor(z), RANGE, avoided);
    }

    private static boolean near(Entity vehicle, Cell cell) {
        return Math.hypot(cell.x() + 0.5 - vehicle.getX(), cell.z() + 0.5 - vehicle.getZ()) < 1.3;
    }

    private void fly(AiPlayer player, Entity vehicle) {
        LevelAirspace air = new LevelAirspace(player.level(), vehicle.getBlockY());
        double dx = x - vehicle.getX();
        double dz = z - vehicle.getZ();
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        double needed = vehicle.getY();
        if (left > HOVER_ARRIVED) {
            double sideX = -dz / left * HOVER_WIDTH;
            double sideZ = dx / left * HOVER_WIDTH;
            double ground = Double.NEGATIVE_INFINITY;
            for (double ahead = 0; ahead <= Math.min(HOVER_LOOK, left); ahead += 3) {
                for (int side = -1; side <= 1; side++) {
                    int column = (int) Math.floor(vehicle.getX() + dx / left * ahead + sideX * side);
                    int row = (int) Math.floor(vehicle.getZ() + dz / left * ahead + sideZ * side);
                    int surface = air.surface(column, row);
                    if (surface > air.bottom()) {
                        ground = Math.max(ground, surface + HOVER_CLEARANCE);
                    }
                }
            }
            needed = ground > Double.NEGATIVE_INFINITY ? ground : vehicle.getY();
        }
        look(player, yaw, 0);
        double lift = Math.clamp((needed - vehicle.getY()) * HOVER_CLIMB, -HOVER_SPEED, HOVER_SPEED);
        double pace = vehicle.getY() < needed - HOVER_CLEARANCE
                ? 0 : HOVER_SPEED * Math.clamp(left / HOVER_SLOWDOWN, 0.2, 1.0);
        vehicle.setYRot(yaw);
        if (stalled > HOVER_PATIENCE) {
            slip(vehicle, yaw, lift);
            return;
        }
        vehicle.setDeltaMovement(dx / left * pace, lift, dz / left * pace);
    }

    private void slip(Entity vehicle, float yaw, double lift) {
        int turn = stalled / HOVER_PATIENCE % HOVER_HEADINGS * HOVER_TURN;
        double heading = Math.toRadians(yaw + turn);
        vehicle.setDeltaMovement(-Math.sin(heading) * HOVER_SPEED, lift, Math.cos(heading) * HOVER_SPEED);
    }

    private static void push(AiPlayer player, Entity vehicle, double towardX, double towardZ, double speed) {
        double dx = towardX - vehicle.getX();
        double dz = towardZ - vehicle.getZ();
        double length = Math.max(0.001, Math.hypot(dx, dz));
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        look(player, yaw, 0);
        player.zza = 1.0F;
        if (speed > 0) {
            vehicle.setYRot(yaw);
            vehicle.setDeltaMovement(dx / length * speed, vehicle.getDeltaMovement().y, dz / length * speed);
        }
    }

    private static void look(AiPlayer player, float yaw, float pitch) {
        player.setYRot(yaw);
        player.setYHeadRot(yaw);
        player.setXRot(pitch);
    }

    private static void stop(AiPlayer player, Entity vehicle) {
        player.zza = 0.0F;
        player.setJumping(false);
        vehicle.setDeltaMovement(Vec3.ZERO);
    }
}
