package fabrika

import org.junit.Assert.*
import org.junit.Test

class QuarryTest {
    private val map=Frontier()
    private val f=Factory()
    private val q=Quarry(map)
    private val iron=Frontier.BASE+6-512
    private val coal=Frontier.BASE-3-1280

    @Test fun deliverySurvivesReassignmentAndSave() {
        assertFalse(q.assign(0))
        assertTrue(q.assign(iron))
        repeat(60) { q.step(.1f,f) }
        assertTrue(q.trucks.any { it.cargo==1 })
        assertEquals(0,q.stock[1])
        assertTrue(q.assign(coal))
        val restored=Quarry(map)
        restored.restore(q.encode())
        repeat(200) { restored.step(.1f,f) }
        assertEquals(3,restored.stock[1])
        assertTrue(restored.stock[3]>0)
    }

    @Test fun furnacePaysOnceAndProcessesDeliveredStock() {
        q.build(iron,f)
        assertEquals(18,f.plates)
        q.build(Frontier.BASE+4,f)
        q.build(Frontier.BASE+5,f)
        assertEquals(13,f.plates)
        q.assign(iron)
        repeat(150) { q.step(.1f,f) }
        assertEquals(13,f.plates)
        q.assign(coal)
        repeat(200) { q.step(.1f,f) }
        assertTrue(f.plates>13)
        q.copper=true
        q.assign(Frontier.BASE-6+3*256)
        repeat(240) { q.step(.1f,f) }
        assertTrue(f.gears>0)
    }
}
