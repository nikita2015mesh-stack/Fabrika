package fabrika

import org.junit.Assert.*
import org.junit.Test

class AssemblyTest {
    private val shop=Workshop()
    private val f=Factory().apply { plates=500; gears=50; engines=50 }

    @Test fun chargesOnlyUnfinishedPartsAndPersistsOneRelease() {
        val total=Balance.total(shop.current.parts)
        assertTrue(shop.install(f,shop.current.parts.first()))
        assertTrue(shop.assemble(f))
        assertEquals(500-total.p,f.plates)
        assertEquals(50-total.g,f.gears)
        assertEquals(50-total.e,f.engines)
        val saved=Workshop.decode(shop.encode())
        assertEquals(1,saved.tanks)
        assertTrue(saved.current.paid.isEmpty())
        assertTrue(saved.current.work.isEmpty())
        assertEquals(total,saved.remaining())
    }

    @Test fun insufficientStockPreservesBenchAndInventory() {
        val part=shop.current.parts.first()
        shop.current.work[part.id]=1
        val before=shop.encode()
        f.engines=0
        assertFalse(shop.assemble(f))
        assertEquals(before,shop.encode())
        assertEquals(500,f.plates)
        assertEquals(50,f.gears)
    }

    @Test fun missingMountCannotConsumeStock() {
        shop.current.parts.first().mounts.add(99999)
        assertFalse(shop.assemble(f))
        assertEquals(0,shop.tanks)
        assertEquals(500,f.plates)
    }
}
