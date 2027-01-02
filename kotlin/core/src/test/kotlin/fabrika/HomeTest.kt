package fabrika

import org.junit.Assert.*
import org.junit.Test

class HomeTest {
    private val map=Frontier()
    private val q=Quarry(map)
    private val home=Home()
    private val f=Factory()
    private val site=Frontier.BASE-5

    @Test fun eachBuildingHasReachableRooms() {
        for(b in Building.entries) {
            val room=Home(b)
            for(i in room.tiles.indices) {
                if(room.tiles[i]==Home.FLOOR) assertNotNull("$b floor $i",room.route(i))
                if(room.tiles[i] in 4..11) assertNotNull("$b object $i",room.approach(i))
            }
            assertTrue(room.tiles.count { it==Home.FLOOR }>100)
        }
    }

    @Test fun migrateOldRoom() {
        val old=IntArray(104)
        for(y in 2..6) for(x in 3..9) old[y*13+x]=Home.FLOOR
        old[30]=5
        home.restore("$site,84,"+old.joinToString("") { it.toString(16) },map)
        assertEquals(Home.ENTRY,home.player)
        assertEquals(5,home.tiles[Home.oldCell(30)])
        assertEquals(35,home.tiles.count { it!=0 })
    }

    @Test fun siteCostsOnceAndIsReserved() {
        assertFalse(home.build(Frontier.BASE,map,q,f))
        assertTrue(home.build(site,map,q,f))
        assertFalse(home.build(site,map,q,f))
        assertEquals(14,f.plates)
        assertFalse(map.passable(site))
        assertFalse(map.scoutTo(site))
        q.build(site,f)
        assertEquals(-1,q.furnace)
    }

    @Test fun expansionFurniturePathAndRestore() {
        assertTrue(home.build(site,map,q,f))
        val room=Home.oldCell(4*13+2)
        assertTrue(home.edit(room,Home.FLOOR).isEmpty())
        assertTrue(home.edit(room+1,Home.WALL).isNotEmpty())
        assertTrue(home.edit(room,5).isEmpty())
        assertNull(home.route(room))
        for(i in home.route(room+1)!!) assertTrue(home.move(i))
        assertFalse(home.move(room))
        assertTrue(home.edit(home.player,Home.WALL).isNotEmpty())
        val restored=Home()
        val second=Frontier()
        restored.restore(home.encode(),second)
        assertEquals(home.encode(),restored.encode())
        assertFalse(second.passable(site))
        assertTrue(restored.edit(room,Home.REMOVE).isEmpty())
        assertTrue(restored.move(room))
    }

    @Test fun cannotTrapPlayerOrBlockTrucks() {
        assertTrue(home.edit(Home.ENTRY-1,Home.WALL).isEmpty())
        assertTrue(home.edit(Home.ENTRY+1,Home.WALL).isEmpty())
        assertTrue(home.edit(Home.ENTRY-Home.W,Home.WALL).isNotEmpty())
        assertTrue(home.edit(Home.ENTRY,Home.REMOVE).isNotEmpty())
        assertTrue(map.scoutTo(site))
        assertFalse(home.build(site,map,q,f))
        assertEquals(18,f.plates)
    }
}
