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
        assertEquals(55, Factory.process.size)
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

    @Test fun everyRegionAndRecipeIsReachable() {
        f.plates=2000; f.gears=50; f.engines=100; f.alloy=100
        for(region in 1 until Factory.regions.size) {
            f.explore()
            val start=region*Factory.AREA
            assertEquals(region+1,f.surveyed)
            assertTrue(f.build(start,2).isNotEmpty())
            assertEquals(-1,f.next(start-41))
            assertTrue(Factory.ores[region] in f.deposit.slice(start until start+Factory.AREA))
            f.explore()
            assertEquals(start,f.next(start-41))
            assertEquals(start-41,f.next(start,2))
        }
        assertEquals(12,f.open)
        val before=f.plates
        f.explore()
        assertEquals(before,f.plates)
        val reachable=f.deposit.filter { it>0 }.toMutableSet()
        repeat(Factory.process.size) {
            for(r in Factory.process.filterNotNull())
                if(r.left in reachable && (r.right==0 || r.right in reachable)) reachable+=r.output
        }
        assertEquals((1 until Factory.goods.size).toSet(),reachable)
    }

    @Test fun copperCrossesBoundaryAndWarehousePaysOnce() {
        f.open=4; f.surveyed=4; f.plates=100
        f.deposit[149]=22
        f.build(149,1)
        f.build(190,33)
        f.build(191,12)
        val before=f.plates
        f.tick()
        assertEquals(1,f.a[190])
        f.tick()
        assertEquals(31,f.material[191])
        f.tick()
        assertEquals(before+2,f.plates)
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
