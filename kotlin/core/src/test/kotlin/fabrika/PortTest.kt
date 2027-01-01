package fabrika

import org.junit.Assert.*
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class PortTest {
    private val f=Factory().apply { plates=10000; gears=1000; engines=100 }
    private val shop=Workshop()

    @Test fun classicAssemblyAndRelease() {
        assertFalse(shop.release(f))
        for(p in shop.current.parts) {
            assertTrue(p.name,shop.ready(p))
            val pieces=Kit.pieces(p)
            assertFalse(pieces.isEmpty())
            assertTrue(pieces.all { it.description.isNotBlank() })
            shop.current.work[p.id]=pieces.size
            assertTrue(p.name,shop.fasten(f,p))
        }
        assertEquals(9966,f.plates)
        assertEquals(995,f.gears)
        assertEquals(98,f.engines)
        assertTrue(Balance.check(shop.current).toString(),shop.release(f))
        assertEquals(1,shop.tanks)
        assertTrue(shop.current.paid.isEmpty())
        assertFalse(shop.release(f))
    }

    @Test fun cascadeRefundAndHistory() {
        val d=shop.current
        for(id in listOf(1,3,5)) assertTrue(shop.install(f,d.find(id)!!))
        val next=d.copy()
        next.find(1)!!.x+=1
        assertEquals(setOf(1,3,5),shop.removeSet(next))
        assertFalse(shop.commit(f,next))
        assertTrue(shop.commit(f,next,true))
        assertEquals(10000,f.plates)
        assertEquals(1000,f.gears)
        assertTrue(shop.commit(f,shop.history(-1),history=-1))
        assertEquals(d.parts,shop.current.parts)
        assertTrue(shop.commit(f,shop.history(1),history=1))
        assertEquals(next.parts,shop.current.parts)
    }

    @Test fun workshopRoundTrip() {
        for(n in 1..4) shop.add(Plan.sample(n))
        shop.add(Hull().variant(1).build(4))
        shop.scheme=Paint(2,1,7,30,1)
        shop.tanks=4
        shop.current.work[1]=1
        val copy=Workshop.decode(shop.encode())
        assertEquals(shop.encode(),copy.encode())
        assertEquals(6,copy.plans.size)
    }

    @Test fun legacyBinary() {
        val data=ByteBuffer.allocate(65536).order(ByteOrder.LITTLE_ENDIAN)
        data.putInt(123).putInt(5).putInt(6).putInt(19)
        data.put(ByteArray(200)).putInt(0).putInt(3).putInt(6)
        val json=shop.encode().toByteArray()
        var length=json.size
        while(length>=128) { data.put((length or 128).toByte()); length=length ushr 7 }
        data.put(length.toByte()).put(json)
        data.putInt(2).putInt(3).putInt(13).putInt(4)
        data.put(ByteArray(400)).put(ByteArray(600))
        val (factory,garage)=loadLegacy(data.array().copyOf(data.position()))
        assertEquals(123,factory.plates)
        assertEquals(3,factory.surveyed)
        assertEquals(3,garage.tanks)
        assertEquals(shop.current.parts,garage.current.parts)
    }

    @Test fun hullAndContour() {
        val hull=Hull().moveCorner(0,1,Vec(57,-25)).variant(1)
        assertEquals(114,hull.build(0).parts.first().l)
        assertEquals(6,hull.build(4).parts.size)
        val shape=Templates.stamp(0,Vec(100,100),Vec(500,350)).dropLast(1)
        val p=Part(Kind.Днище)
        assertEquals("",Templates.fit(p,shape))
        assertEquals(4,p.points.size)
        assertTrue(Templates.fit(p,listOf(Vec(1,1),Vec(3,4))).isNotEmpty())
    }

    @Test fun meshAndRay() {
        val grid=VoxelGrid(1,intArrayOf(-2,-2,-2),intArrayOf(4,4,4))
        for(x in 0..3) for(y in 0..3) for(z in 0..3) grid.fill(x,y,z,1)
        var faces=0
        grid.mesh { _,_,_,_,_,_ -> faces++ }
        assertEquals(6,faces)
        val origin=floatArrayOf(-1f,.01f,.01f)
        val direction=floatArrayOf(1f,0f,0f)
        val hit=grid.cast(origin,direction)!!
        assertEquals(.75f,hit.distance,.0001f)
        grid.crater(hit.x,hit.y,hit.z,1)
        assertTrue(grid.cast(origin,direction)!!.distance>hit.distance)
        assertNull(grid.cast(origin,floatArrayOf(-1f,0f,0f)))
    }

    @Test fun realTankDamage() {
        val tank=VoxelHull(Plan.sample(1))
        val count=tank.count
        val n=tank.fire(floatArrayOf(7f,.02f,.8f),floatArrayOf(-1f,0f,0f))
        assertTrue(n>0)
        assertEquals(count-n,tank.count)
        assertTrue(tank.chips.size in 1..n)
    }

    @Test fun smallFragmentsUseRotatedChipStreamOnly() {
        val plan=Plan.sample(1)
        val hull=VoxelHull(plan)
        val turret=plan.parts.first { it.k==Kind.Башня }
        val grid=VoxelGrid(plan.parts.last().id,intArrayOf(10,0,10),intArrayOf(3,1,1))
        repeat(3) { grid.fill(it,0,0,0x345678) }
        hull.separate(grid,turret,CITY_PI/2,detach=true)
        assertTrue(hull.fragments.isEmpty())
        assertEquals(3,hull.chips.size)
        val chip=hull.chips.first()
        val pivot=turret.x*CELL_METRES/3
        assertEquals(pivot-.5f*CELL_METRES,chip.x,.0001f)
        assertEquals(10.5f*CELL_METRES-pivot,chip.y,.0001f)
        assertEquals(0x345678,chip.rgb)
    }
}
