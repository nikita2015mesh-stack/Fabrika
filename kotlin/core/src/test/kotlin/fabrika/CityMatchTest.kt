package fabrika

import org.junit.Assert.*
import org.junit.Test
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

class CityMatchTest {
    @Test fun streetsAndCover() {
        val start = CityPoint(2.5f,7.5f)
        val end = CityPoint(14.5f,7.5f)
        assertFalse(Streets.clear(start,end))
        val next = Streets.waypoint(start,end)
        assertTrue(Streets.free(next))
        assertEquals(1f,(next-start).length(),.001f)
        assertFalse(Streets.free(CityPoint(.7f,25f)))
        assertTrue(Streets.clear(CityPoint(14f,26.5f),CityPoint(38f,26.5f)))
    }

    @Test fun tracksAndMobility() {
        val d = CityDriver(Plan.sample(0),0)
        repeat(6) { d.impact(6,20,1f,0f,-1f) }
        assertEquals(1,d.wreck.tracks)
        repeat(6) { d.impact(6,20,1f,0f,1f) }
        assertEquals(3,d.wreck.tracks)
        assertEquals(0f,d.wreck.mobility,0f)
        assertEquals(12,d.maxLife-d.life)
    }

    @Test fun guidedMissileFlight() {
        val m = CityMatch(Plan.sample(0),Plan.sample(1),false)
        m.commands[0] = CityCommand(ammo=3,fire=true)
        m.simulate(.05f)
        assertEquals(5f,m.self.missileTime,0f)
        assertEquals(m.other.maxLife,m.other.life)
        repeat(43) { m.simulate(.05f) }
        assertEquals(0f,m.self.missileTime,0f)
        assertTrue(m.other.life<m.other.maxLife)
        assertEquals(1,m.other.wreck.count)
    }

    @Test fun botFiresAndStopsAfterDefeat() {
        val m = CityMatch(Plan.sample(0),Plan.sample(0))
        repeat(180) { m.simulate(.04f) }
        assertTrue(m.self.life<m.self.maxLife)
        m.self.hit(999)
        val time = m.elapsed
        m.simulate(.05f)
        assertTrue(m.over)
        assertEquals(time,m.elapsed,0f)
    }

    @Test fun invalidIp() {
        for (ip in listOf("localhost","1.2.3","1.2.3.400","224.1.1.1","01.0.0.1","0.0.0.0")) {
            assertThrows(IllegalArgumentException::class.java) { CityNetwork.ipv4(ip) }
        }
    }

    @Test fun localDuelSynchronizesDamageAndMovement() {
        val samples = List(3) { Plan.sample(it) }
        CityNetwork(samples,2,port=0).use { host ->
            DatagramSocket().use { socket ->
                val data = ByteArray(33)
                socket.send(DatagramPacket(data,data.size,InetAddress.getByName("127.0.0.1"),host.localPort))
            }
            host.tick(.04f)
            assertFalse(host.connected)
            CityNetwork(samples,1,"127.0.0.1",host.localPort).use { client ->
                host.match.commands[0] = CityCommand(.35f,aim=0f,ammo=1,fire=true)
                client.match.commands[1] = CityCommand(.35f,aim=CITY_PI,ammo=1,fire=true)
                repeat(100) {
                    client.tick(.04f)
                    host.tick(.04f)
                    Thread.sleep(2)
                }
                client.tick(.04f)
                assertTrue(host.connected && client.connected)
                assertTrue(client.match.self.x<38f)
                assertTrue(client.match.other.x>14f)
                for (i in 0..1) {
                    val a = host.match.drivers[i]
                    val b = client.match.drivers[i]
                    assertSame(a.plan,b.plan)
                    assertTrue(a.life<a.maxLife)
                    assertEquals(a.life,b.life)
                    assertTrue(a.wreck.count>0)
                    assertEquals(a.wreck.count,b.wreck.count)
                    assertEquals(a.wreck.cells.mapValues { it.value.size },b.wreck.cells.mapValues { it.value.size })
                }
            }
        }
    }
}
