package com.fhfelipefh.testmcp.client.companion;

import net.minecraft.SharedConstants;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class EveryPropertyTest {

    @BeforeAll
    static void minecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void everyBlockPropertyIsEitherBuiltOrKnownToBeSetByTheGame() {
        Set<String> unclassified = new TreeSet<>();
        BuiltInRegistries.BLOCK.forEach(block -> block.getStateDefinition().getProperties().forEach(property -> {
            String name = property.getName();
            if (Stream.of(Placing.AIMED, Placing.SHAPED_BY_NEIGHBORS, Placing.CLICKED, Placing.STACKED,
                    Placing.DERIVED).noneMatch(known -> known.contains(name))) {
                unclassified.add(name);
            }
        }));
        assertEquals(Set.of(), unclassified);
    }
}
