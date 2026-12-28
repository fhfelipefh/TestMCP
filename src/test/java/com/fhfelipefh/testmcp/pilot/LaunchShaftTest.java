package com.fhfelipefh.testmcp.pilot;

import com.fhfelipefh.testmcp.path.Cell;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.fhfelipefh.testmcp.pilot.LaunchShaft.Rock.FLOWING;
import static com.fhfelipefh.testmcp.pilot.LaunchShaft.Rock.KEPT;
import static com.fhfelipefh.testmcp.pilot.LaunchShaft.Rock.NATURAL;
import static com.fhfelipefh.testmcp.pilot.LaunchShaft.Rock.OPEN;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LaunchShaftTest {

    private static final Cell FEET = new Cell(0, 0, 0);

    @Test
    void asksForNothingUnderAnOpenSky() {
        assertEquals(List.of(), LaunchShaft.plan((x, y, z) -> OPEN, FEET, 1, 5, 6).orElseThrow());
    }

    @Test
    void clearsOnlyWhatIsInTheWayFromTheBottomUp() {
        List<Cell> blocks = LaunchShaft.plan((x, y, z) -> y >= 4 && y < 6 ? NATURAL : OPEN, FEET, 0, 5, 6)
                .orElseThrow();
        assertEquals(List.of(new Cell(0, 4, 0), new Cell(0, 5, 0)), blocks);
    }

    @Test
    void neverOpensTheWayForLavaOrFallingBlocks() {
        assertTrue(LaunchShaft.plan((x, y, z) -> y == 6 ? FLOWING : y == 5 ? NATURAL : OPEN, FEET, 0, 5, 6)
                .isEmpty());
        assertTrue(LaunchShaft.plan((x, y, z) -> x == 1 && y == 3 ? FLOWING : x == 0 && y == 3 ? NATURAL : OPEN,
                FEET, 0, 5, 6).isEmpty());
    }

    @Test
    void leavesBuildingsAlone() {
        assertTrue(LaunchShaft.plan((x, y, z) -> y == 4 ? KEPT : OPEN, FEET, 0, 5, 6).isEmpty());
    }

    @Test
    void givesUpWhenTheRoofIsOutOfReach() {
        assertTrue(LaunchShaft.plan((x, y, z) -> y == 7 ? NATURAL : OPEN, FEET, 0, 5, 24).isEmpty());
    }
}
