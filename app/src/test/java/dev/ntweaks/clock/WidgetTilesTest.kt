package dev.ntweaks.clock

import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetTilesTest {
    @Test fun malformedInfosGiveNoTiles() {
        listOf(null, "null", "[{", "", "[]").forEach { assertEquals(emptyList<Tile>(), WidgetTiles.parse(it, 246, 48, 900, false)) }
    }

    @Test fun tilesOnGrid() = assertEquals(
        listOf(Tile(48, 900, 540, 1392), Tile(540, 900, 1032, 1146)),
        WidgetTiles.parse("""[{"id":1,"cellX":0,"cellY":0,"spanX":2,"spanY":2},{"id":2,"cellX":2,"cellY":0,"spanX":2,"spanY":1}]""", 246, 48, 900, false),
    )

    @Test fun thirdRowDroppedUnlessExpanded() {
        val json = """[{"cellX":0,"cellY":0,"spanX":1,"spanY":1},{"cellX":0,"cellY":2,"spanX":1,"spanY":1}]"""
        assertEquals(1, WidgetTiles.parse(json, 246, 48, 900, false).size)
        assertEquals(2, WidgetTiles.parse(json, 246, 48, 900, true).size)
    }

    @Test fun deviceInfosParse() = assertEquals(3, WidgetTiles.parse(
        """[{"cellX":0,"cellY":0,"id":8,"seq":1793120974422,"spanX":1,"spanY":1},{"cellX":1,"cellY":0,"id":9,"seq":1793120974422,"spanX":1,"spanY":1},{"cellX":2,"cellY":0,"id":10,"seq":1793120974422,"spanX":2,"spanY":2}]""",
        246, 48, 900, false,
    ).size)
}
