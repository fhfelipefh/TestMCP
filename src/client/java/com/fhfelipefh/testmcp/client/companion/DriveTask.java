package com.fhfelipefh.testmcp.client.companion;

import com.fhfelipefh.testmcp.mcp.ToolResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import net.minecraft.world.phys.Vec3;

public class DriveTask implements Task {

    private static final double ARRIVED = 2.5;
    private static final double BOAT_SPEED = 0.3;
    private static final double CART_SPEED = 0.25;
    private static final int STUCK_TICKS = 100;

    private final double x;
    private final double z;
    private double best = Double.MAX_VALUE;
    private int stalled;

    public DriveTask(double x, double z) {
        this.x = x;
        this.z = z;
    }

    @Override
    public String describe() {
        return "driving to " + (int) x + ", " + (int) z;
    }

    @Override
    public void resume() {
        stalled = 0;
        best = Double.MAX_VALUE;
    }

    @Override
    public ToolResult tick(AiPlayer player) {
        Entity vehicle = player.getVehicle();
        if (vehicle == null) {
            return ToolResult.fail("Not riding anything, use ai_use on the mount first");
        }
        double dx = x - vehicle.getX();
        double dz = z - vehicle.getZ();
        double distance = Math.hypot(dx, dz);
        if (distance < best - 0.2) {
            best = distance;
            stalled = 0;
        }
        boolean arrived = distance < ARRIVED;
        if (arrived || stalled++ > STUCK_TICKS) {
            player.zza = 0.0F;
            vehicle.setDeltaMovement(Vec3.ZERO);
            return arrived ? ToolResult.ok("Arrived riding") : ToolResult.fail("The mount stopped "
                    + (int) distance + " blocks away");
        }
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        player.setYRot(yaw);
        player.setYHeadRot(yaw);
        player.setXRot(0);
        player.zza = 1.0F;
        if (vehicle instanceof AbstractBoat || vehicle instanceof AbstractMinecart) {
            double speed = vehicle instanceof AbstractBoat ? BOAT_SPEED : CART_SPEED;
            vehicle.setYRot(yaw);
            vehicle.setDeltaMovement(dx / distance * speed, vehicle.getDeltaMovement().y, dz / distance * speed);
        } else if (vehicle instanceof LivingEntity mount && mount.getControllingPassenger() != player) {
            return ToolResult.fail("That mount cannot be steered, it may need a saddle");
        }
        return null;
    }
}
