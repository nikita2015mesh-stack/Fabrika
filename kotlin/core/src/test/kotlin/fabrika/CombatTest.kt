package fabrika

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class CombatTest {
    @Test fun availableModelsAndDamage() {
        for (i in 0..4) {
            val p = Plan.sample(i)
            assertTrue(p.duelReady())
            assertTrue(p.duelDamage() in 20..42)
            assertTrue(p.duelHealth() in 90..150)
            assertTrue(p.parts.all { bakeVoxels(it,false).isNotEmpty() })
        }
        assertFalse(Plan().duelReady())
    }

    @Test fun travelAndCooldown() {
        val duel = CombatDuel(Plan.sample(1),Plan.sample(2),Random(4))
        duel.move(1)
        val moved = duel.pos[0]
        duel.move(-1)
        assertEquals(moved,duel.pos[0])
        duel.adjust(-200)
        assertEquals(15,duel.power[0])
        duel.adjust(300)
        assertEquals(100,duel.power[0])
        duel.adjust((duel.distance-duel.wind)/10-duel.power[0])
        duel.shoot()
        assertFalse(duel.ready)
        duel.tick(.5f)
        assertEquals(duel.health[1],duel.hp[1])
        duel.tick(.5f)
        assertEquals(duel.health[1]-duel.left.duelDamage(),duel.hp[1])
        duel.tick(1f)
        assertEquals(1,duel.turn)
        assertTrue(duel.ready)
        assertFalse(duel.moved)
        duel.adjust((duel.distance+duel.wind)/10-duel.power[1])
        duel.shoot()
        duel.tick(1f)
        assertEquals(duel.health[0]-duel.right.duelDamage(),duel.hp[0])
    }

    @Test fun hitThresholdsAndVictory() {
        val duel = CombatDuel(Plan.sample(3),Plan.sample(0),Random(1))
        duel.adjust((duel.distance-50-duel.wind)/10-duel.power[0])
        duel.shoot()
        duel.tick(1f)
        assertEquals(duel.health[1]-duel.left.duelDamage()/2,duel.hp[1])
        duel.tick(1f)
        repeat(10) {
            if (!duel.won) {
                duel.adjust(if (duel.turn == 0) (duel.distance-duel.wind)/10-duel.power[0] else -100)
                duel.shoot()
                duel.tick(1f)
                duel.tick(1f)
            }
        }
        assertTrue(duel.won)
        assertFalse(duel.ready)
        assertEquals(0,duel.turn)
        assertEquals(0,duel.hp[1])
        assertEquals(duel.health[0],duel.hp[0])
    }

    @Test fun damageReplayAndMobility() {
        val plan = Plan.sample(1)
        val damage = CombatDamage(plan)
        assertEquals(1f,damage.mobility,0f)
        damage.carve(CombatPoint(0f,-33f,7f))
        assertEquals(1,damage.tracks)
        assertTrue(damage.wheels > 0)
        assertTrue(damage.mobility < .37f)
        damage.carve(CombatPoint(-31f,0f,12f))
        assertTrue(damage.engine)
        damage.carve(CombatPoint(0f,33f,7f))
        assertEquals(3,damage.tracks)
        assertEquals(0f,damage.mobility,0f)
        val packet = ByteBuffer.allocate(100).order(ByteOrder.LITTLE_ENDIAN)
        damage.write(packet)
        assertEquals(100,packet.position())
        val peer = CombatDamage(plan)
        repeat(2) {
            packet.rewind()
            peer.read(packet)
            assertEquals(100,packet.position())
            assertEquals(3,peer.count)
            assertEquals(damage.tracks,peer.tracks)
            assertEquals(damage.engine,peer.engine)
            assertEquals(damage.wheels,peer.wheels)
            assertArrayEquals(damage.impacts,peer.impacts)
            assertEquals(damage.hull.modules.map { it.count },peer.hull.modules.map { it.count })
        }
    }

    @Test fun perforationDoesNotDamageEmptySpace() {
        val d=CityDriver(Plan.sample(1),0)
        repeat(8) { d.wreck.strike(0f,0f) }
        assertFalse(d.wreck.strike(0f,0f))
        val before=d.life
        d.impact(0,30,1f,0f,0f)
        assertEquals(before,d.life)
        // A longitudinal split can release either side of the floor.
        assertTrue(d.wreck.strike(0f,22f) || d.wreck.strike(0f,-22f))
    }

    @Test fun impactLimitAndTurretSplash() {
        val plan = Plan.sample(1)
        val wreck = CombatDamage(plan)
        val turret = plan.parts.first { it.k == Kind.Башня }
        val count = wreck.hull.modules.first { it.part==turret.id }.count
        repeat(12) { wreck.strike(0f,if(it%2==0) -14f else 14f) }
        assertEquals(8,wreck.count)
        assertTrue(count>wreck.hull.modules.first { it.part==turret.id }.count)
        assertTrue(wreck.hull.modules.any { it.scorchCount>0 })
    }

    @Test fun rotatedBarrelAndJamReplay() {
        val plan=Plan.sample(1)
        val driver=CityDriver(plan,0)
        val damage=driver.wreck
        val angle=CITY_PI/2
        assertTrue(damage.strike(0f,40f,31f,angle))
        assertFalse(driver.canFire)
        damage.carve(CombatPoint(10f,0f,31f),angle)
        assertTrue(damage.jammed(damage.main))
        val packet=ByteBuffer.allocate(164)
        damage.writeAngles(packet)
        damage.write(packet)
        packet.flip()
        val peer=CombatDamage(plan)
        peer.readAngles(packet)
        peer.read(packet)
        assertEquals(angle,peer.rotation(peer.main,0f,0f),.001f)
        assertEquals(damage.hull.modules.map { it.count },peer.hull.modules.map { it.count })
    }

    @Test fun splitKeepsBreechAndConservesCells() {
        val grid=VoxelGrid(1,intArrayOf(-2,0,0),intArrayOf(10,1,1))
        repeat(10) { grid.fill(it,0,0,0x123456) }
        grid.crater(3,0,0,0)
        val pieces=mutableListOf<VoxelGrid>()
        grid.split(CombatPoint(-6f,0f,0f)) { pieces.add(it) }
        assertEquals(3,grid.count)
        assertEquals(6,pieces.single().count)
        assertEquals(2,pieces.single().start[0])
        pieces.single().mesh { _,_,_,_,_,rgb -> assertEquals(0x123456,rgb) }
    }

    @Test fun disabledPrimaryDoesNotFireOrDisableRearGun() {
        val match=CityMatch(Plan.sample(2),Plan.sample(1),bot=false)
        val d=match.self
        d.wreck.carve(CombatPoint(52f,0f,31f))
        assertFalse(d.canFire)
        assertEquals(1,d.extra)
        match.commands[0]=CityCommand(fire=true)
        match.simulate(.05f)
        assertTrue(d.reload<=0f)
        assertEquals(match.other.maxLife,match.other.life)
    }
}
