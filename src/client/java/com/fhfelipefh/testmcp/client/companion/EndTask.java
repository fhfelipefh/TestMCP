package com.fhfelipefh.testmcp.client.companion;

import com.fhfelipefh.testmcp.mcp.ToolResult;
import com.fhfelipefh.testmcp.path.Cell;
import com.fhfelipefh.testmcp.trigger.PlaceStore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.projectile.EyeOfEnder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EndPortalFrameBlock;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public class EndTask implements Task {

    private static final int HOP = 96;
    private static final int WATCH = 70;
    private static final double ABOVE = 8;
    private static final double REACH = 4.2;
    private static final double SLACK = 0.8;
    private static final int THROWS = 40;
    private static final int LEG_TICKS = 2400;
    private static final int ENTER_TICKS = 200;
    private static final int FRAMES = 3;
    private static final int DETOURS = 8;
    private static final double DETOUR = 20;
    private static final double TURN = 2.4;

    private final PlaceStore places;
    private Task errand;
    private Walker walker;
    private EyeOfEnder eye;
    private Vec3 seen;
    private BlockPos frame;
    private BlockPos centre;
    private boolean below;
    private int tunnels;
    private int stuck;
    private String blocked = "";
    private boolean arrived;
    private int ticks;
    private int throwsMade;

    public EndTask(PlaceStore places) {
        this.places = places;
    }

    @Override
    public String describe() {
        return frame != null ? "at the stronghold portal" : "following eyes of ender, " + throwsMade + " thrown"
                + (errand == null ? "" : ", " + errand.describe());
    }

    @Override
    public void resume() {
        walker = null;
        if (errand != null) {
            errand.resume();
        }
    }

    @Override
    public ToolResult tick(AiPlayer player) {
        if (player.level().dimension() == Level.END) {
            Walker.halt(player);
            return ToolResult.ok("Now in the End at " + player.blockPosition().toShortString());
        }
        if (player.level().dimension() != Level.OVERWORLD) {
            return ToolResult.fail("The stronghold is in the Overworld, go there first");
        }
        if (centre != null) {
            return enter(player);
        }
        if (errand != null) {
            ToolResult result = errand.tick(player);
            if (result == null) {
                return null;
            }
            boolean tunnel = errand instanceof MineTask;
            boolean walk = errand instanceof Leg leg && !leg.optional;
            errand = null;
            Walker.halt(player);
            if (tunnel && result.error()) {
                blocked = result.text();
                errand = aside(player, ++tunnels);
            } else if (walk && result.error()) {
                if (++stuck > DETOURS) {
                    return result;
                }
                errand = aside(player, stuck);
            } else if (result.error() && below) {
                return result;
            }
            return null;
        }
        if (frame == null && ticks % WATCH == 0) {
            frame = SearchTask.any("portal", List.of("minecraft:end_portal_frame"), HOP, places).seen(player)
                    .orElse(null);
        }
        if (frame != null) {
            return fill(player);
        }
        if (below) {
            errand = SearchTask.any("end_portal_frame", List.of("minecraft:end_portal_frame"), HOP * 2, places);
            return null;
        }
        return follow(player);
    }

    private ToolResult follow(AiPlayer player) {
        if (eye == null) {
            if (Items.count(player, Items.item("ender_eye")) == 0) {
                return ToolResult.fail("You need eyes of ender, make them with ai_make ender_eye");
            }
            if (throwsMade++ > THROWS) {
                return ToolResult.fail("Threw " + THROWS + " eyes without finding the stronghold");
            }
            Items.hold(player, stack -> stack.getItem() == Items.item("ender_eye"));
            player.setXRot(-30.0F);
            player.gameMode.useItem(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
            eye = player.level().getEntitiesOfClass(EyeOfEnder.class, player.getBoundingBox().inflate(4)).stream()
                    .findFirst().orElse(null);
            ticks = 1;
            if (eye == null) {
                return ToolResult.fail("The eye did not fly, there may be no stronghold in this world");
            }
            return null;
        }
        if (eye.isAlive() && ticks++ < WATCH) {
            seen = eye.position();
            return null;
        }
        eye = null;
        ticks = 0;
        double dx = seen.x - player.getX();
        double dz = seen.z - player.getZ();
        double away = Math.hypot(dx, dz);
        if (away < ABOVE || seen.y < player.getY()) {
            below = true;
            return null;
        }
        Cell next = new Cell((int) (player.getX() + dx / away * HOP), player.getBlockY(),
                (int) (player.getZ() + dz / away * HOP));
        errand = new Leg(next, false);
        return null;
    }

    private static Leg aside(AiPlayer player, int attempt) {
        double angle = attempt * TURN;
        return new Leg(new Cell((int) (player.getX() + Math.cos(angle) * DETOUR), player.getBlockY(),
                (int) (player.getZ() + Math.sin(angle) * DETOUR)), true);
    }

    private ToolResult fill(AiPlayer player) {
        BlockPos empty = BlockPos.betweenClosedStream(frame.offset(-5, 0, -5), frame.offset(5, 0, 5))
                .map(BlockPos::immutable).filter(pos -> player.level().getBlockState(pos).is(Blocks.END_PORTAL_FRAME)
                        && !player.level().getBlockState(pos).getValue(EndPortalFrameBlock.HAS_EYE))
                .min((first, second) -> Double.compare(first.distToCenterSqr(player.position()),
                        second.distToCenterSqr(player.position()))).orElse(null);
        BlockPos target = empty == null ? frame : empty;
        double distance = player.getEyePosition().distanceTo(Vec3.atCenterOf(target));
        if (distance > REACH && !(arrived && distance <= REACH + SLACK)) {
            return approach(player, target);
        }
        Walker.halt(player);
        walker = null;
        arrived = false;
        if (empty != null) {
            if (Items.count(player, Items.item("ender_eye")) == 0) {
                return ToolResult.fail("Not enough eyes of ender to fill the portal at " + empty.toShortString());
            }
            Hands.useBlock(player, empty, Direction.UP, false, Items.item("ender_eye"));
            return player.level().getBlockState(empty).getValue(EndPortalFrameBlock.HAS_EYE) ? null
                    : ToolResult.fail("Could not put an eye in the frame at " + empty.toShortString());
        }
        centre = BlockPos.betweenClosedStream(frame.offset(-FRAMES, 0, -FRAMES), frame.offset(FRAMES, 0, FRAMES))
                .map(BlockPos::immutable).filter(pos -> player.level().getBlockState(pos).is(Blocks.END_PORTAL)
                        && Direction.Plane.HORIZONTAL.stream()
                        .allMatch(side -> player.level().getBlockState(pos.relative(side)).is(Blocks.END_PORTAL)))
                .findFirst().orElse(null);
        ticks = 0;
        return centre != null ? null : ToolResult.fail("All frames near have eyes but the portal is not open");
    }

    private ToolResult approach(AiPlayer player, BlockPos target) {
        if (walker == null) {
            walker = BreakTask.reaching(target);
        }
        Walker.State state = walker.tick(player);
        if (state == Walker.State.MOVING) {
            return null;
        }
        walker = null;
        if (state == Walker.State.ARRIVED) {
            arrived = true;
            return null;
        }
        if (tunnels >= DETOURS) {
            return ToolResult.fail("Found the portal room at " + target.toShortString()
                    + " but cannot dig to it. " + blocked);
        }
        errand = new MineTask(Blocks.END_PORTAL_FRAME, 1, target).sealing();
        return null;
    }

    private ToolResult enter(AiPlayer player) {
        if (ticks++ > ENTER_TICKS) {
            player.zza = 0.0F;
            return ToolResult.fail("The portal at " + centre.toShortString() + " is open, step into it");
        }
        Actions.face(player, Vec3.atCenterOf(centre));
        player.zza = 1.0F;
        player.setJumping(player.horizontalCollision);
        return null;
    }

    private static final class Leg implements Task {

        private final Cell next;
        private Walker walker;
        private int ticks;

        private final boolean optional;

        private Leg(Cell next, boolean optional) {
            this.next = next;
            this.optional = optional;
        }

        @Override
        public String describe() {
            return "walking towards " + next.x() + ", " + next.z();
        }

        @Override
        public void resume() {
            walker = null;
        }

        @Override
        public ToolResult tick(AiPlayer player) {
            if (walker == null) {
                walker = new Walker(cell -> Math.hypot(cell.x() - next.x(), cell.z() - next.z()) <= 8,
                        new Cell(next.x(), Walker.cell(player).y(), next.z()));
            }
            Walker.State state = walker.tick(player);
            if (state == Walker.State.MOVING && ticks++ < LEG_TICKS) {
                return null;
            }
            return state == Walker.State.ARRIVED || optional ? ToolResult.ok("there")
                    : ToolResult.fail("Cannot walk further towards the stronghold");
        }
    }
}
