package com.fhfelipefh.testmcp.client.companion;

import com.fhfelipefh.testmcp.mcp.ToolResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Items;

public class FlyTask implements Task {

    private static final int BOOST_TICKS = 30;
    private static final int TAKEOFF_TICKS = 40;
    private static final double LANDING = 14;

    private final double x;
    private final double z;
    private final int altitude;
    private int ticks;
    private int boost;
    private boolean airborne;

    public FlyTask(double x, double z, int altitude) {
        this.x = x;
        this.z = z;
        this.altitude = altitude;
    }

    @Override
    public String describe() {
        return "flying to " + (int) x + ", " + (int) z;
    }

    @Override
    public void resume() {
        ticks = 0;
        airborne = false;
    }

    @Override
    public ToolResult tick(AiPlayer player) {
        if (!player.getItemBySlot(EquipmentSlot.CHEST).is(Items.ELYTRA)) {
            return ToolResult.fail("Equip an elytra first");
        }
        double dx = x - player.getX();
        double dz = z - player.getZ();
        double distance = Math.hypot(dx, dz);
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        player.setYRot(yaw);
        player.setYHeadRot(yaw);
        if (airborne && player.onGround()) {
            player.stopFallFlying();
        }
        if (!player.isFallFlying()) {
            if (player.onGround() && distance < LANDING) {
                return ToolResult.ok("Landed at " + player.blockPosition().toShortString());
            }
            if (player.onGround() && airborne) {
                return ToolResult.fail("Came down " + (int) distance + " blocks short");
            }
            if (player.onGround() && ticks++ > TAKEOFF_TICKS) {
                return ToolResult.fail("Could not take off");
            }
            player.setJumping(player.onGround());
            if (!player.onGround() && player.getDeltaMovement().y < 0) {
                player.tryToStartFallFlying();
            }
            return null;
        }
        airborne = true;
        player.setJumping(false);
        boolean climbing = distance > LANDING && player.getY() < altitude;
        player.setXRot(distance <= LANDING ? 35 : climbing ? -35 : 5);
        if (climbing && boost-- <= 0 && Hands.hold(player, Items.FIREWORK_ROCKET) == null) {
            player.gameMode.useItem(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
            boost = BOOST_TICKS;
        }
        return null;
    }
}
