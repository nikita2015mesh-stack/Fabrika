package fabrika

import org.junit.Assert.*
import org.junit.Test
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

class CityMatchTest {
    @Test fun carvePassageAndCrater() {
        val m=CityMatch(Plan.sample(0),Plan.sample(1),false)
        m.self.p=CityPoint(3f,8.5f)
        m.other.p=CityPoint(14f,8.5f)
        m.commands[0]=CityCommand(fire=true,ammo=2)
        assertFalse(m.streets.clear(m.self.p,m.other.p))
        var shots=0
        while(!m.streets.clear(m.self.p,m.other.p) && shots<12) {
            shots++
            m.self.reload=0f
            m.simulate(.05f)
        }
        assertTrue(shots>2)
        assertTrue(m.streets.clear(m.self.p,m.other.p))
        assertTrue(m.streets.free(CityPoint(8f,8.5f)))
        assertEquals(1,m.streets.revisions.count { it>0 })
        assertEquals(m.other.maxLife,m.other.life)
        assertTrue(Streets().wall(5f,8.5f))
        val road=CityMatch(Plan.sample(0),Plan.sample(1),false)
        road.commands[0]=CityCommand(ammo=2,fire=true,ground=1)
        road.simulate(.05f)
        assertTrue(road.streets.depth(21f,26.5f)>.9f)
        assertEquals(0f,road.streets.depth(24f,26.5f),0f)
        assertEquals(road.other.maxLife,road.other.life)
        road.streets.blast(CityPoint(30f,26f),6)
        assertEquals(1,road.streets.revision)
    }

    @Test fun localDamage() {
        val s=Streets()
        val p=CityPoint(5f,8.5f)
        s.blast(p,2)
        assertFalse(s.masonry.at(5f,8.5f,1.25f))
        assertTrue(s.wall(p))
        assertTrue(s.masonry.at(5f,8.5f,2.25f))
        assertTrue(s.masonry.at(5f,8.5f,.125f))
        assertEquals(0f,s.depth(5f,8.5f),0f)
        val count=s.masonry.chips.size
        assertTrue(count in 1..60)
        s.blast(p,2)
        assertTrue(s.masonry.chips.size>count)
        assertTrue(s.masonry.at(5f,8.5f,4f))
        assertTrue(s.masonry.at(11.9f,8.5f,1.25f))
    }

    @Test fun streetsAndCover() {
        val start = CityPoint(2.5f,7.5f)
        val end = CityPoint(14.5f,7.5f)
        assertFalse(Streets().clear(start,end))
        val next = Streets().waypoint(start,end)
        assertTrue(Streets().free(next))
        assertEquals(1f,(next-start).length(),.001f)
        assertFalse(Streets().free(CityPoint(.7f,25f)))
        assertTrue(Streets().clear(CityPoint(14f,26.5f),CityPoint(38f,26.5f)))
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

    @Test fun independentLauncher() {
        val plan = Plan.sample(0)
        plan.add(Kind.Ракетница,0,0,28,12,8,6)
        val m = CityMatch(plan,Plan.sample(1),false)
        m.commands[0] = CityCommand(launch=true)
        m.simulate(.05f)
        assertEquals(12,m.other.maxLife-m.other.life)
        assertTrue(m.self.reload <= 0f)
        assertEquals(6f,m.self.salvo,0f)
        m.simulate(.05f)
        assertEquals(12,m.other.maxLife-m.other.life)
        m.self.salvo = 0f
        m.commands[0] = CityCommand(fire=true)
        m.simulate(.05f)
        assertEquals(0f,m.self.salvo,0f)
        assertTrue(m.self.reload > 0f)
        m.commands[0] = CityCommand(launch=true)
        m.simulate(.05f)
        assertEquals(6f,m.self.salvo,0f)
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
        samples[1].add(Kind.Ракетница,0,0,28,12,8,6)
        CityNetwork(samples,2,port=0).use { host ->
            DatagramSocket().use { socket ->
                val data = ByteArray(33)
                socket.send(DatagramPacket(data,data.size,InetAddress.getByName("127.0.0.1"),host.localPort))
            }
            host.tick(.04f)
            assertFalse(host.connected)
            CityNetwork(samples,1,"127.0.0.1",host.localPort).use { client ->
                host.match.streets.blast(CityPoint(5f,8f),2)
                host.match.streets.blast(CityPoint(8f,8f),5)
                host.match.commands[0] = CityCommand(.35f,aim=0f,ammo=1,fire=true)
                client.match.commands[1] = CityCommand(.35f,aim=CITY_PI,ammo=1,fire=true,launch=true)
                repeat(100) {
                    client.tick(.04f)
                    host.tick(.04f)
                    Thread.sleep(2)
                }
                client.tick(.04f)
                assertTrue(host.connected && client.connected)
                assertEquals(2,client.match.streets.revision)
                assertEquals(host.match.streets.depth(8f,8f),client.match.streets.depth(8f,8f),0f)
                assertFalse(client.match.streets.masonry.at(5f,8f,1.25f))
                assertTrue(client.match.self.salvo > 0f)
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
                    assertEquals(a.wreck.hull.modules.map { it.count },b.wreck.hull.modules.map { it.count })
                }
            }
        }
    }
}
