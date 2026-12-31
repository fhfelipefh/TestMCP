package com.fhfelipefh.testmcp.client.companion;

import com.fhfelipefh.testmcp.mcp.ToolResult;
import com.fhfelipefh.testmcp.path.Cell;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public class MineTask implements Task {

    private static final int RADIUS = 24;
    private static final double REACH = 4.4;
    private static final int MAX_STEPS = 160;

    private final Block block;
    private final int wanted;
    private final List<BlockPos> clearing = new ArrayList<>();
    private BlockPos target;
    private BlockPos step;
    private BreakTask breaking;
    private Walker walker;
    private Pickup pickup;
    private int collected;
    private int steps;

    public MineTask(Block block, int wanted) {
        this.block = block;
        this.wanted = wanted;
    }

    public MineTask(Block block, int wanted, BlockPos known) {
        this(block, wanted);
        this.target = known;
    }

    @Override
    public String describe() {
        return "mining " + BuiltInRegistries.BLOCK.getKey(block) + " " + collected + "/" + wanted
                + (target == null ? "" : " at " + target.toShortString());
    }

    @Override
    public void resume() {
        breaking = null;
        walker = null;
        step = null;
        clearing.clear();
    }

    @Override
    public ToolResult tick(AiPlayer player) {
        if (pickup != null) {
            if (pickup.tick(player)) {
                pickup = null;
                target = null;
            }
            return null;
        }
        if (breaking != null) {
            ToolResult result = breaking.tick(player);
            if (result != null) {
                boolean wasTarget = breaking.target().equals(target);
                breaking = null;
                if (result.error()) {
                    return result;
                }
                if (wasTarget) {
                    collected++;
                    pickup = new Pickup(Vec3.atCenterOf(target), 4);
                }
            }
            return null;
        }
        if (!clearing.isEmpty()) {
            BlockPos next = clearing.removeFirst();
            if (!player.level().getBlockState(next).getCollisionShape(player.level(), next).isEmpty()) {
                breaking = new BreakTask(next);
            }
            return null;
        }
        if (collected >= wanted) {
            return ToolResult.ok("Mined " + collected + ". Inventory: " + Items.contents(player));
        }
        if (target == null) {
            target = nearest(player);
            steps = 0;
            if (target == null) {
                return ToolResult.fail("None found in loaded chunks nearby, mined " + collected);
            }
        }
        BlockState state = player.level().getBlockState(target);
        if (!matches(state)) {
            target = null;
            return null;
        }
        if (!player.gameMode.isCreative() && state.requiresCorrectToolForDrops() && !Toolsmith.has(player, state)) {
            ToolResult crafted = Toolsmith.craftStonePickaxe(player);
            if (!Toolsmith.has(player, state)) {
                List<String> chests = Toolsmith.chestsWithPickaxe(player);
                return ToolResult.fail("No suitable pickaxe. " + crafted.text()
                        + (chests.isEmpty() ? " Ask the owner for one with reply_request"
                        : " Ask the owner with reply_request before taking one with ai_container: " + chests));
            }
        }
        if (step != null) {
            Walker.State walked = walker.tick(player);
            if (walked != Walker.State.MOVING) {
                step = null;
                if (walked == Walker.State.FAILED) {
                    return ToolResult.fail("Cannot advance the tunnel towards " + target.toShortString());
                }
            }
            return null;
        }
        if (visible(player, target) && target.getY() >= player.blockPosition().getY() - 1) {
            Walker.halt(player);
            breaking = new BreakTask(target);
            return null;
        }
        return tunnel(player);
    }

    private static boolean visible(AiPlayer player, BlockPos pos) {
        Vec3 eye = player.getEyePosition();
        Vec3 center = Vec3.atCenterOf(pos);
        if (eye.distanceTo(center) > REACH) {
            return false;
        }
        BlockHitResult hit = player.level().clip(new ClipContext(eye, center, ClipContext.Block.OUTLINE,
                ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(pos);
    }

    private ToolResult tunnel(AiPlayer player) {
        if (steps++ > MAX_STEPS) {
            return ToolResult.fail("Tunnel too long towards " + target.toShortString());
        }
        BlockPos here = player.blockPosition();
        int dx = target.getX() - here.getX();
        int dz = target.getZ() - here.getZ();
        int sx = Math.abs(dx) >= Math.abs(dz) ? Integer.signum(dx) : 0;
        int sz = sx == 0 ? Integer.signum(dz) : 0;
        int dy = target.getY() < here.getY() ? -1 : target.getY() > here.getY() + 2 ? 1 : 0;
        if (sx == 0 && sz == 0) {
            sx = 1;
        }
        BlockPos next = here.offset(sx, dy, sz);
        List<BlockPos> blocks = new ArrayList<>(List.of(next.above(), next));
        if (dy < 0) {
            blocks.addFirst(next.above(2));
        }
        if (dy > 0) {
            blocks.addFirst(here.above(2));
        }
        for (BlockPos pos : blocks) {
            for (Direction side : Direction.values()) {
                if (!player.level().getFluidState(pos.relative(side)).isEmpty()) {
                    return ToolResult.fail("Liquid next to the tunnel at " + pos.relative(side).toShortString()
                            + ", not digging further");
                }
            }
        }
        if (player.level().getBlockState(next.below()).getCollisionShape(player.level(), next.below()).isEmpty()) {
            return ToolResult.fail("A drop is ahead of the tunnel at " + next.toShortString());
        }
        boolean arrived = blocks.remove(target);
        clearing.addAll(blocks);
        if (arrived) {
            return null;
        }
        step = next;
        Cell aim = new Cell(next.getX(), next.getY(), next.getZ());
        walker = new Walker(cell -> cell.equals(aim), aim);
        return null;
    }

    private boolean matches(BlockState state) {
        String wantedName = BuiltInRegistries.BLOCK.getKey(block).getPath();
        String name = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        return state.is(block) || name.equals("deepslate_" + wantedName);
    }

    private BlockPos nearest(AiPlayer player) {
        BlockPos origin = player.blockPosition();
        BlockPos found = null;
        double best = Double.MAX_VALUE;
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-RADIUS, -RADIUS, -RADIUS),
                origin.offset(RADIUS, RADIUS, RADIUS))) {
            double distance = pos.distSqr(origin);
            if (distance < best && player.level().hasChunkAt(pos) && matches(player.level().getBlockState(pos))) {
                best = distance;
                found = pos.immutable();
            }
        }
        return found;
    }
}
