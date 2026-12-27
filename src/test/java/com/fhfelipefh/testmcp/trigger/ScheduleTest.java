package com.fhfelipefh.testmcp.trigger;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScheduleTest {

    private static Trigger.Condition condition(String type, int value) {
        return new Trigger.Condition(type, "", 16, value, "self");
    }

    @Test
    void readsSpokenSchedules() {
        assertEquals(new Schedule.Request("at_time", 6, "colha a fazenda"),
                Schedule.parse("todo amanhecer colha a fazenda").orElseThrow());
        assertEquals(new Schedule.Request("every_minutes", 10, "guarde tudo"),
                Schedule.parse("a cada 10 minutos guarde tudo").orElseThrow());
        assertTrue(Schedule.parse("colha a fazenda").isEmpty());
    }

    @Test
    void firesOncePerDayAtTheHour() {
        Schedule schedule = new Schedule();
        assertTrue(schedule.due("a", condition("at_time", 6), 0, 0));
        assertFalse(schedule.due("a", condition("at_time", 6), 500, 500));
        assertFalse(schedule.due("a", condition("at_time", 6), 12000, 12000));
        assertTrue(schedule.due("a", condition("at_time", 6), 24000, 24000));
    }

    @Test
    void intervalWaitsBeforeTheFirstRun() {
        Schedule schedule = new Schedule();
        assertFalse(schedule.due("b", condition("every_minutes", 1), 0, 100));
        assertTrue(schedule.due("b", condition("every_minutes", 1), 0, 1300));
    }
}
