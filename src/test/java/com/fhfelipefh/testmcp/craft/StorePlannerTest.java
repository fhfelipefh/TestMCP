package com.fhfelipefh.testmcp.craft;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class StorePlannerTest {

    @Test
    void prefersTheChestHoldingMostAndSkipsUnknownItems() {
        Map<String, List<String>> targets = StorePlanner.chestsFor(List.of("iron", "sand"),
                Map.of("a", Map.of("iron", 2), "b", Map.of("iron", 30)));
        assertEquals(List.of("b", "a"), targets.get("iron"));
        assertEquals(List.of(), targets.get("sand"));
    }
}
