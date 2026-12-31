package com.fhfelipefh.testmcp.client.companion;

import com.fhfelipefh.testmcp.mcp.ToolResult;
import com.fhfelipefh.testmcp.path.Cell;
import java.util.ArrayDeque;
import java.util.Deque;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;

public class FenceTask implements Task {

    private static final double CLOSE = 1.4;
    private static final double FAR = 3.6;
    private static final int WALK_TICKS = 400;

    private final Paddock pen;
    private Deque<BlockPos> posts;
    private Walker walker;
    private int ticks;
    private boolean leaving;

    FenceTask(Paddock pen) {
        this.pen = pen;
    }

    @Override
    public String describe() {
        return "fencing, " + (posts == null ? 0 : posts.size()) + " posts left";
    }

    @Override
    public void resume() {
        walker = null;
    }

    @Override
    public ToolResult tick(AiPlayer player) {
        if (posts == null) {
            plan();
        }
        BlockPos post = posts.peek();
        if (post == null) {
            return leave(player);
        }
        boolean gate = pen.gated(post);
        if (player.level().getBlockState(post).is(gate ? BlockTags.FENCE_GATES : BlockTags.FENCES)) {
            posts.poll();
            walker = null;
            ticks = 0;
            return null;
        }
        if (!reaches(Walker.cell(player), post)) {
            if (walker == null) {
                Cell aim = new Cell(gate ? post.getX() : pen.inside().getX(), pen.y(),
                        gate ? post.getZ() - 2 : pen.inside().getZ());
                walker = new Walker(cell -> reaches(cell, post), aim);
            }
            if (walker.tick(player) == Walker.State.FAILED || ticks++ > WALK_TICKS) {
                return ToolResult.fail("Cannot reach the fence post at " + post.toShortString());
            }
            return null;
        }
        Walker.halt(player);
        walker = null;
        if (!Items.hold(player, stack -> wanted(stack, gate))) {
            return ToolResult.fail("Ran out of " + (gate ? "fence gates" : "fences"));
        }
        if (Interactions.use(player, post.below(), player.getMainHandItem().getItem()).error()) {
            return ToolResult.fail("Cannot place a post at " + post.toShortString());
        }
        return ticks++ > WALK_TICKS ? ToolResult.fail("The post at " + post.toShortString() + " stays empty") : null;
    }

    private static boolean wanted(ItemStack stack, boolean gate) {
        return !stack.isEmpty() && stack.typeHolder().is(gate ? ItemTags.FENCE_GATES : ItemTags.WOODEN_FENCES);
    }

    private boolean reaches(Cell cell, BlockPos post) {
        double away = Math.hypot(cell.x() - post.getX(), cell.z() - post.getZ());
        boolean within = cell.x() >= pen.minX() && cell.x() <= pen.maxX() && cell.z() >= pen.minZ()
                && cell.z() <= pen.maxZ();
        boolean facing = !pen.gated(post) || cell.x() == post.getX();
        return within && facing && away >= CLOSE && away <= FAR;
    }

    private ToolResult leave(AiPlayer player) {
        if (!leaving) {
            if (walker == null) {
                walker = Gates.to(pen.gate().north(), 0.5);
            }
            Walker.State state = walker.tick(player);
            if (state == Walker.State.MOVING) {
                return null;
            }
            Gates.set(player, pen, true);
            leaving = true;
            walker = null;
            return null;
        }
        if (walker == null) {
            walker = Gates.to(pen.outside(), 0.5);
        }
        if (walker.tick(player) == Walker.State.MOVING && ticks++ < WALK_TICKS) {
            return null;
        }
        Gates.set(player, pen, false);
        return ToolResult.ok("Fence closed around " + (pen.maxX() - pen.minX() + 1) + "x"
                + (pen.maxZ() - pen.minZ() + 1) + " with a gate at " + pen.gate().toShortString());
    }

    private void plan() {
        posts = new ArrayDeque<>();
        posts.add(pen.gate());
        posts.add(pen.second());
        for (int x = pen.minX() - 1; x <= pen.maxX() + 1; x++) {
            posts.add(new BlockPos(x, pen.y(), pen.minZ() - 1));
        }
        for (int z = pen.minZ(); z <= pen.maxZ(); z++) {
            posts.add(new BlockPos(pen.maxX() + 1, pen.y(), z));
        }
        for (int x = pen.maxX() + 1; x >= pen.minX() - 1; x--) {
            BlockPos pos = new BlockPos(x, pen.y(), pen.maxZ() + 1);
            if (!pen.gated(pos)) {
                posts.add(pos);
            }
        }
        for (int z = pen.maxZ(); z >= pen.minZ(); z--) {
            posts.add(new BlockPos(pen.minX() - 1, pen.y(), z));
        }
    }
}
