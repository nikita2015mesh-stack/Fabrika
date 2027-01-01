package fabrika

import org.junit.Test
import org.junit.Assert.*

class FactoryTest {
    private val f = Factory()

    @Test fun construction() {
        assertTrue(f.build(0,1).isNotEmpty())
        f.build(11,1)
        f.build(11,1)
        assertEquals(1, f.dir[11])
        assertEquals(12, f.plates)
        f.build(11,0)
        assertEquals(18, f.plates)
    }

    @Test fun production() {
        f.build(11,1)
        f.build(12,2)
        f.build(13,3)
        repeat(2) { f.tick() }
        assertEquals(5, f.plates)
        f.tick()
        assertEquals(6, f.plates)
    }

    @Test fun blocked() {
        f.build(11,1)
        f.build(12,2)
        repeat(50) { f.tick() }
        assertEquals(1, f.cargo[12])
        assertEquals(1, f.cargo[11])
    }

    @Test fun recipes() {
        assertEquals(33, Factory.process.size)
        Factory.process.forEachIndexed { k, r ->
            if (r != null) {
                val line = Factory().apply { plates = 100; engines = 5 }
                line.build(0,k)
                line.a[0] = 1
                line.tick()
                if (r.right != 0) {
                    assertEquals(0, line.cargo[0])
                    line.b[0] = 1
                    line.tick()
                }
                assertEquals(r.output, line.material[0])
            }
        }
    }

    @Test fun expansion() {
        f.plates = 50
        f.gears = 3
        f.explore()
        assertEquals(8, f.deposit.drop(50).count { it > 0 })
        f.explore()
        assertEquals(50, f.next(9))
        assertEquals(12, f.plates)
    }
}
