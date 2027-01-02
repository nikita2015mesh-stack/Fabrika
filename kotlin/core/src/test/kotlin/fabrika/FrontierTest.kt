package fabrika

import org.junit.Assert.*
import org.junit.Test

class FrontierTest {
    @Test fun explorationSurvivesReload() {
        val f=Frontier()
        val count=f.discovered
        val end=Frontier.BASE+9
        assertTrue(f.scoutTo(end))
        f.step(5f)
        assertEquals(end,f.scout.cell)
        assertTrue(f.discovered>count)
        val restored=Frontier()
        restored.restore(f.encode())
        assertArrayEquals(f.seen,restored.seen)
        assertEquals(end,restored.scout.cell)
    }

    @Test fun avoidsObstaclesAndMapWrap() {
        val f=Frontier()
        val start=Frontier.BASE
        f.terrain[start+1]=Frontier.WATER
        assertFalse(f.scoutTo(start+1))
        assertEquals(4,f.path(start,start+2)!!.size)
        f.terrain.fill(0)
        assertEquals(255,f.path(255,256)!!.size-1)
        assertNull(f.path(start,-1))
    }
}
