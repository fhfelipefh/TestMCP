package com.fhfelipefh.testmcp.craft;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class StorePlanner {

    private StorePlanner() {
    }

    public static Map<String, List<String>> chestsFor(Iterable<String> items, Map<String, Map<String, Integer>> chests) {
        Map<String, List<String>> targets = new LinkedHashMap<>();
        for (String item : items) {
            targets.put(item, chests.entrySet().stream()
                    .filter(chest -> chest.getValue().getOrDefault(item, 0) > 0)
                    .sorted(Comparator.comparingInt((Map.Entry<String, Map<String, Integer>> chest) ->
                            chest.getValue().get(item)).reversed())
                    .map(Map.Entry::getKey).toList());
        }
        return targets;
    }
}
