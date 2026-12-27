package com.fhfelipefh.testmcp.blueprint;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AnchorTest {

    @Test
    void understandsEveryWayOfSayingWhere() {
        assertEquals(Anchor.HERE, Anchor.parse(""));
        assertEquals(Anchor.HERE, Anchor.parse("com o centro onde eu estou posicionado agora no mapa."));
        assertEquals(new Anchor(Anchor.Kind.COORDINATES, -10, 64, 20, ""), Anchor.parse("em -10, 64, 20"));
        assertEquals(Anchor.Kind.PORTAL, Anchor.parse("no portal do nether mais perto de mim").kind());
        assertEquals(new Anchor(Anchor.Kind.FRONT, 10, 0, 0, ""), Anchor.parse("10 blocos na minha frente"));
        assertEquals(new Anchor(Anchor.Kind.NORTH, 20, 0, 0, ""), Anchor.parse("20 blocos ao norte de mim"));
        assertEquals(new Anchor(Anchor.Kind.PLACE, 0, 0, 0, "fazenda"), Anchor.parse("na fazenda"));
    }

    @Test
    void turningMovesTheSouthSideToTheWest() {
        Schematic schematic = new Schematic("", 3, 1, 2, List.of(new Schematic.Voxel(0, 0, 1, "a")));
        Schematic turned = schematic.turned(1);
        assertEquals("2x1x3", turned.size());
        assertEquals(new Schematic.Voxel(0, 0, 0, "a"), turned.voxels().getFirst());
        assertEquals(schematic, schematic.turned(4));
    }
}
