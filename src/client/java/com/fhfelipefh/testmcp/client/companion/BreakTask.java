package com.fhfelipefh.testmcp.client.companion;

import java.util.function.Predicate;
import com.fhfelipefh.testmcp.mcp.ToolResult;
import com.fhfelipefh.testmcp.path.Cell;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class BreakTask implements Task {

    private static final double REACH = 4.4;
    private static final int WALK_TICKS = 600;
    private static final double EYE = 1.62;

    private final BlockPos target;
    private Walker walker;
    private float progress;
    private int ticks;
    private int walking;

    public BreakTask(BlockPos target) {
        this.target = target;
        walker = reaching(target);
    }

    static Predicate<Cell> within(BlockPos target) {
        Cell aim = new Cell(target.getX(), target.getY(), target.getZ());
        Vec3 center = Vec3.atCenterOf(target);
        return cell -> !cell.equals(aim) && !cell.offset(0, 1, 0).equals(aim)
                && center.distanceTo(new Vec3(cell.x() + 0.5, cell.y() + EYE, cell.z() + 0.5)) <= REACH;
    }

    static Walker reaching(BlockPos target) {
        return new Walker(within(target), new Cell(target.getX(), target.getY(), target.getZ()));
    }

    BlockPos target() {
        return target;
    }

    @Override
    public void resume() {
        walker = reaching(target);
        walking = 0;
        ticks = 0;
        progress = 0;
    }

    @Override
    public String describe() {
        return "breaking " + target.toShortString();
    }

    @Override
    public ToolResult tick(AiPlayer player) {
        ServerLevel level = player.level();
        if (!level.hasChunkAt(target)) {
            return ToolResult.fail("Block is in an unloaded chunk");
        }
        BlockState state = level.getBlockState(target);
        if (state.isAir()) {
            return ToolResult.ok("Broken " + target.toShortString());
        }
        if (player.getEyePosition().distanceTo(Vec3.atCenterOf(target)) > REACH + 0.4) {
            if (walking++ > WALK_TICKS) {
                Walker.halt(player);
                return ToolResult.fail("Cannot reach " + target.toShortString());
            }
            return switch (walker.tick(player)) {
                case MOVING, ARRIVED -> null;
                case FAILED -> ToolResult.fail("Cannot reach " + target.toShortString());
            };
        }
        Walker.halt(player);
        Actions.face(player, Vec3.atCenterOf(target));
        if (ticks == 0) {
            holdBestTool(player, state);
        }
        progress += player.gameMode.isCreative() ? 1.0F : state.getDestroyProgress(player, level, target);
        if (ticks++ % 5 == 0) {
            player.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
        }
        if (progress <= 0 || ticks > 1200) {
            return ToolResult.fail("Cannot break " + target.toShortString());
        }
        level.destroyBlockProgress(player.getId(), target, (int) (progress * 10));
        if (progress < 1.0F) {
            return null;
        }
        level.destroyBlockProgress(player.getId(), target, -1);
        return player.gameMode.destroyBlock(target)
                ? ToolResult.ok("Broken " + target.toShortString())
                : ToolResult.fail("The game refused to break " + target.toShortString());
    }

    private static void holdBestTool(AiPlayer player, BlockState state) {
        Inventory inventory = player.getInventory();
        ItemStack best = player.getMainHandItem();
        for (int slot = 0; slot < 36; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.getDestroySpeed(state) > best.getDestroySpeed(state)) {
                best = stack;
            }
        }
        ItemStack chosen = best;
        Items.hold(player, stack -> stack == chosen);
    }
}
