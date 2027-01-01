package fabrika

import org.junit.Assert.*
import org.junit.Test

class BlastTest {
    @Test fun cameraRotationPreservesCloudAndSortsDepth() {
        val blast=Blast()
        val x=CityPoint(1f,0f)
        val y=CityPoint(0f,1f)
        blast.project(.25f,1.25f,5f,0f,x,y)
        val offsets=blast.puffs.associate { it.index to it.side }
        blast.project(.25f,1.25f,5f,0f,y,x)
        assertEquals(32,offsets.size)
        assertTrue(blast.puffs.first().depth>5f && blast.puffs.last().depth<5f)
        assertTrue(blast.puffs.asList().zipWithNext().all { (a,b) -> a.depth>=b.depth })
        for(p in blast.puffs) {
            assertEquals(5f+offsets.getValue(p.index),p.depth,.0001f)
            assertTrue(if(p.dust) p.z<.3f else p.z>1.25f)
        }
    }
}
