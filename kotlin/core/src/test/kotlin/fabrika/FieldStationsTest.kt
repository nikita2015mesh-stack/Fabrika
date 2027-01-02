package fabrika

import org.junit.Assert.*
import org.junit.Test

class FieldStationsTest {
    private val map=Frontier()
    private val q=Quarry(map)
    private val factory=Factory()
    private val line=factory.onMap(map)
    private val iron=Frontier.BASE+6-512

    @Test fun productionSharesStockAndSavesCargo() {
        for(k in 1..3) assertEquals("",line.place(iron+k-1,k,0,q))
        assertEquals(5,factory.plates)
        assertFalse(map.passable(iron))
        assertTrue(map.passable(iron+1))
        line.tick()
        val second=Frontier()
        val restored=factory.onMap(second)
        restored.restoreStations(line.encodeStations())
        assertFalse(second.passable(iron))
        repeat(2) { restored.tick() }
        assertEquals(6,factory.plates)
        restored.place(iron,0,0,Quarry(second))
        assertTrue(second.passable(iron))
        assertEquals(12,factory.plates)
    }

    @Test fun smelterCannotCoverBelt() {
        assertEquals("",line.place(iron+1,2,0,q))
        q.build(iron+2,line)
        assertEquals(-1,q.furnace)
        assertEquals(17,factory.plates)
    }

    @Test fun boundsFogAndReservedRoutes() {
        assertTrue(line.place(0,2,0,q).isNotEmpty())
        assertTrue(line.place(Frontier.BASE,2,0,q).isNotEmpty())
        assertTrue(q.assign(iron))
        assertTrue(line.place(iron,1,0,q).isNotEmpty())
        assertEquals(18,factory.plates)
        assertEquals(-1,line.next(255))
        assertEquals(-1,line.next(256,2))
        assertEquals(iron+256,line.next(iron,1))
        assertTrue(Factory.ores.all { it in line.deposit })
    }
}
