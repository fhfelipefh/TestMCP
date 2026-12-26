package com.fhfelipefh.testmcp.client.companion;

import com.fhfelipefh.testmcp.path.Cell;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.Vec3;

final class Pickup {

    private static final int DELAY = 15;
    private static final int TIMEOUT = 900;
    private static final int CHASE = 100;
    private static final int REPATH_TICKS = 20;

    private final Vec3 center;
    private final double radius;
    private Walker walker;
    private final Set<Integer> ignored = new HashSet<>();
    private BreakTask shaking;
    private int chasing = -1;
    private int chased;
    private int ticks;

    Pickup(Vec3 center, double radius) {
        this.center = center;
        this.radius = radius;
    }

    boolean tick(AiPlayer player) {
        if (shaking != null) {
            if (shaking.tick(player) != null) {
                shaking = null;
            }
            return ++ticks > TIMEOUT;
        }
        List<ItemEntity> drops = player.level().getEntitiesOfClass(ItemEntity.class,
                player.getBoundingBox().inflate(radius + 8),
                drop -> drop.isAlive() && !ignored.contains(drop.getId())
                        && drop.position().distanceTo(center) <= radius);
        if (++ticks > TIMEOUT || drops.isEmpty() && ticks > DELAY) {
            Walker.halt(player);
            return true;
        }
        if (drops.isEmpty()) {
            return false;
        }
        ItemEntity drop = drops.stream().min(Comparator.comparingDouble(player::distanceTo)).orElseThrow();
        if (drop.getId() != chasing) {
            chasing = drop.getId();
            chased = 0;
        }
        if (chased++ > CHASE) {
            ignored.add(drop.getId());
            walker = null;
            return false;
        }
        BlockPos under = drop.blockPosition().below();
        if (drop.getY() - player.getY() > 1.5 && player.level().getBlockState(under).is(BlockTags.LEAVES)
                && player.getEyePosition().distanceTo(Vec3.atCenterOf(under)) <= 4.8) {
            shaking = new BreakTask(under);
            chased = 0;
            return false;
        }
        if (Math.hypot(drop.getX() - player.getX(), drop.getZ() - player.getZ()) < 1.6
                && Math.abs(drop.getY() - player.getY()) < 1.5) {
            walker = null;
            Actions.face(player, drop.position());
            player.zza = 0.6F;
            return false;
        }
        if (walker == null || ticks % REPATH_TICKS == 0) {
            Cell aim = new Cell(drop.getBlockX(), drop.getBlockY(), drop.getBlockZ());
            walker = new Walker(cell -> cell.distance(aim) <= 1.0, aim);
        }
        if (walker.tick(player) == Walker.State.FAILED) {
            ignored.add(drop.getId());
            walker = null;
        }
        return false;
    }
}
