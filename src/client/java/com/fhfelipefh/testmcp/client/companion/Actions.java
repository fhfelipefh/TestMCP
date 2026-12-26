package com.fhfelipefh.testmcp.client.companion;

import net.minecraft.world.phys.Vec3;

final class Actions {

    private Actions() {
    }

    static void face(AiPlayer player, Vec3 target) {
        Vec3 delta = target.subtract(player.getEyePosition());
        float yaw = (float) Math.toDegrees(Math.atan2(-delta.x, delta.z));
        player.setYRot(yaw);
        player.setYHeadRot(yaw);
        player.setXRot((float) -Math.toDegrees(Math.atan2(delta.y, Math.hypot(delta.x, delta.z))));
    }
}
