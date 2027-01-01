package fabrika

import org.junit.Assert.*
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class ParityTest {
    @Test fun previousVersionSave() {
        val bytes=javaClass.getResourceAsStream("/legacy-v6.bin")!!.use { it.readBytes() }
        val (f,w)=loadLegacy(bytes)
        assertEquals(33,f.steps)
        assertEquals(8,w.tanks)
        assertEquals(2,w.current.work[1])
        assertEquals(4,w.index)
        for(i in 0..4) assertEquals(Plan.sample(i).parts,w.plans[i].parts)
        val before=f.plates
        repeat(8) { f.tick() }
        assertTrue(f.plates>before)
    }

    @Test fun earlierVersions() {
        for(version in 2..5) for(stage in 0..30) {
            val b=ByteBuffer.allocate(512).order(ByteOrder.LITTLE_ENDIAN)
            b.putInt(34).putInt(5).putInt(2).putInt(81).put(ByteArray(200))
            if(version>=3) b.putInt(stage).putInt(7)
            if(version>=4) b.putInt(version)
            if(version==5) {
                val json="""{"Plans":[{"Name":"ТЕСТ","Parts":[]}],"Index":0}""".toByteArray()
                b.put(json.size.toByte()).put(json)
            }
            val (factory,w)=loadLegacy(b.array().copyOf(b.position()))
            assertEquals(34,factory.plates)
            when(version) {
                3 -> assertEquals(listOf(0,8,16,22,0)[minOf(4,stage)],w.current.paid.size)
                4 -> {
                    assertEquals(stage%30,w.current.paid.size)
                    if(stage<30) assertTrue(w.install(factory,w.current.parts[stage]))
                }
                5 -> assertEquals("ТЕСТ",w.current.name)
            }
        }
    }

    @Test fun contourLibrary() {
        assertEquals(24,Templates.all.size)
        for((name,path) in Templates.all) if(name!="ЛИНИЯ")
            assertEquals(name,"",Templates.fit(Part(Kind.Днище),path.map { it*280 }))
        val path=mutableListOf<Vec>()
        for(pt in listOf(Vec(50,50),Vec(200,50),Vec(50,50),Vec(200,200),Vec(50,200)))
            assertFalse(Templates.placeVertex(path,pt).first)
        assertTrue(Templates.placeVertex(path,Vec(55,55)).first)
        assertEquals(4,path.size)
    }

    @Test fun hullExtremes() {
        for(h in listOf(Hull(),Hull(36,20,12,20,20,8,8),Hull(60,30,30,0,0,0,0,5))) {
            for(step in 0..4) {
                val d=h.build(step)
                assertEquals(if(step==0) 1 else step+2,d.parts.size)
                assertTrue(d.parts.all { bakeVoxels(it,false).isNotEmpty() })
                assertTrue(Balance.check(d).all { it.id==0 })
            }
            val shop=Workshop()
            shop.add(Plan())
            assertTrue(shop.commit(Factory(),h.build(4)))
            assertEquals(h.build(4).parts,Workshop.decode(shop.encode()).current.parts)
        }
    }

    @Test fun manualResume() {
        val f=Factory().apply { plates=34; gears=5; engines=2 }
        var shop=Workshop()
        var steps=0
        for(k in Kind.entries) for(piece in Kit.pieces(Part(k,classic=0)))
            assertTrue(piece.name,piece.description.length in 1..81)
        for(i in 1..30) {
            val p=shop.current.find(i)!!
            val n=Kit.pieces(p).size
            steps+=n
            shop.current.work[i]=n-1
            assertFalse(shop.fasten(f,p))
            shop=Workshop.decode(shop.encode())
            assertEquals(n-1,shop.current.work[i])
            shop.current.work[i]=n
            assertTrue(shop.fasten(f,shop.current.find(i)!!))
        }
        assertEquals(246,steps)
        assertTrue(shop.release(f))
        assertEquals(0,f.plates+f.gears+f.engines)
    }

    @Test fun allSamplesTwice() {
        for(i in 0..4) {
            val w=Workshop()
            w.add(Plan.sample(i))
            val f=Factory().apply { plates=10000; gears=100; engines=100 }
            assertFalse(Balance.check(w.current).any { it.critical })
            repeat(2) {
                for(p in w.current.parts) {
                    assertTrue(w.install(f,p))
                    assertFalse(w.install(f,p))
                }
                assertTrue(w.release(f))
                assertFalse(w.release(f))
            }
        }
    }

    @Test fun productionAndJunctions() {
        for(d in 0..3) for(side in listOf(1,-1)) {
            val f=Factory()
            f.build(22,2,d)
            val input=f.next(22,4+side)
            f.build(input,2,(d+2+side)%4)
            assertEquals(side,f.curve(22))
            f.build(input,0)
            assertEquals(0,f.curve(22))
        }
        with(Factory()) {
            build(12,1); build(13,2); build(14,3)
            repeat(80) { tick() }
            assertEquals(44,plates)
            build(13,0); build(13,4); build(0,6); build(1,7)
            repeat(180) { tick() }
            assertTrue(engines>=3)
            build(31,8); build(32,5); build(33,9); build(42,3)
            repeat(2) { tick() }; assertEquals(2,cargo[33])
            repeat(2) { tick() }; assertEquals(2,cargo[42])
            val before=engines
            build(33,0); assertEquals(before+2,engines)
        }
    }

    @Test fun miningAcrossPlots() {
        with(Factory()) {
            plates=500; gears=3; engines=4
            explore()
            assertTrue(build(50,2).isNotEmpty())
            assertEquals(-1,next(9))
            explore()
            assertEquals(50,next(9))
            deposit[18]=1; deposit[9]=2
            build(18,1); build(9,1,1); build(19,10); build(60,2); build(61,12)
            repeat(20) { tick() }
            assertTrue(alloy>=5)
            explore(); explore()
            assertEquals(3,open)
            deposit[51]=3
            build(61,0); build(61,11); build(51,1,1); build(62,12)
            repeat(12) { tick() }
            assertTrue(precision>0)
            val before=engines
            build(0,7); repeat(6) { tick() }
            assertEquals(before+2,engines)
        }
    }
}
