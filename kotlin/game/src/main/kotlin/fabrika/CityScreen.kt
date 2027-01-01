package fabrika

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Input.Keys
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.math.Vector2
import java.io.IOException
import java.util.Locale
import kotlin.math.*

class CityScreen {
    private val voxels=VoxelRenderer()
    private val ink = Color.valueOf("0d1922")
    private val panel = Color.valueOf("203447")
    private val gold = Color.valueOf("ffcc63")
    private val mint = Color.valueOf("6ce4b8")
    private val red = Color.valueOf("fa8072")
    private val green = Color.valueOf("419a4e")
    private val shadow = Color.valueOf("13171a99")
    private val padColor = Color.valueOf("17272fcc")
    private val ammoNames = listOf("БРОНЕБОЙНЫЙ","ПОДКАЛИБЕРНЫЙ","ОФ","ПТУР","НУРС","РАКЕТА","ПУЛЕМЕТ","КУМУЛЯТИВНЫЙ")
    private var background: CityBackdrop? = null
    private var session: CityMatch? = null
    private var physics:VehiclePhysics?=null
    private var link: CityNetwork? = null
    private var address = ""
    private var myIp = ""
    private var netMessage = ""
    private var chosen: Plan? = null
    private var inspectEnemy = false
    private var inspectAngle = .85f
    private var ammo = 0
    private var look = 0f
    private val pad = Vector2()
    private var trigger = 0f
    private var ground=0
    private var seenImpact=0
    private var dust=0f
    private var launcher = 0f
    private var padId = -1
    private var lookId = -1
    private var lastX = 0f
    private var waitForRelease = true

    fun start(a: Plan, b: Plan, network: Boolean) {
        closeSession()
        if (network) {
            chosen = a
            myIp = CityNetwork.addresses()
            netMessage = ""
        } else enter(CityMatch(a,b))
    }

    private fun enter(match: CityMatch) {
        session = match
        if(match.local==0) {
            val world=VehiclePhysics(true,match.streets)
            physics=world
            match.movement=world::drive
        }
        inspectEnemy = false
        inspectAngle = .85f
        ammo = 0
        look = match.self.aim
        trigger = 0f
        ground=0
        seenImpact=0
        dust=0f
        launcher = 0f
        padId = -1
        lookId = -1
        pad.setZero()
        waitForRelease = true
    }

    private fun closeSession() {
        session?.movement=null
        physics?.close()
        physics=null
        voxels.dispose()
        link?.close()
        link = null
        session = null
    }

    private fun exit(g: FactoryGame) {
        closeSession()
        g.arena()
    }

    fun dropTexture() {
        voxels.dispose()
        background?.dispose()
        background = null
    }

    fun dispose() {
        closeSession()
        background?.dispose()
        background = null
    }

    private fun lobby(g: FactoryGame) = with(g) {
        val choice = samples.indexOf(chosen).coerceAtLeast(0)
        fun connect(host: Boolean) {
            try {
                val conn = CityNetwork(samples,choice,if (host) null else address)
                link = conn
                enter(conn.match)
            } catch (_: IllegalArgumentException) {
                netMessage = "ПРОВЕРЬ IP"
            } catch (_: IOException) {
                netMessage = "СЕТЬ НЕДОСТУПНА"
            } catch (_: SecurityException) {
                netMessage = "НЕТ РАЗРЕШЕНИЯ СЕТИ"
            }
        }
        text("ЛОКАЛЬНАЯ СЕТЬ / 1 НА 1",600,80,21,gold)
        text("МОЙ IP  "+myIp,600,135,15,mint)
        text("ВЫБЕРИ СВОЮ МАШИНУ",300,210,16)
        tank(samples[choice],45,230,510,245,.48f,.4f,zoom=1.42f)
        btn(40,480,520,62,samples[choice].name+" >") { chosen = samples[(choice+1)%samples.size] }
        btn(40,550,520,70,"СОЗДАТЬ БОЙ") { connect(true) }
        text("IP ХОЗЯИНА",890,200,16)
        text(address+"_",890,245,19,mint)
        "123456789.0<".forEachIndexed { i,key ->
            btn(620+i%3*180,280+i/3*65,178,63,key.toString()) {
                if (key == '<') address = address.dropLast(1)
                else if (address.length < 15) address += key
            }
        }
        btn(620,550,540,70,"ПОДКЛЮЧИТЬСЯ") { connect(false) }
        btn(40,640,280,65,"НАЗАД") { exit(g) }
        text(netMessage,740,673,14,red)
    }

    fun draw(g: FactoryGame, dt: Float) {
        if (Gdx.input.isKeyJustPressed(Keys.ESCAPE)) {
            exit(g)
            return
        }
        val m = session
        if (m == null) {
            lobby(g)
            return
        }
        m.effects(dt)
        dust=max(0f,dust-dt)
        if (g.fingers.isEmpty()) waitForRelease = false
        controls(g,m,dt)
        if (m.bot) m.simulate(dt) else link?.tick(dt)
        for(d in m.drivers) voxels.update(d.wreck.hull,voxels.world(d),dt)
        if (m.over) inspect(g,m) else battle(g,m)
        badge(g,m.other)
    }

    private fun controls(g: FactoryGame, m: CityMatch, dt: Float) {
        val touches = g.fingers
        if (padId !in touches) { padId = -1; pad.setZero() }
        if (lookId !in touches) lookId = -1
        var fire = false
        if (!waitForRelease) for ((id,p) in touches) {
            if (id != lookId && id != padId) {
                when {
                    m.over -> if (p.y < 630 && lookId < 0) { lookId = id; lastX = p.x }
                    p.x < 390 && p.y > 355 -> if (padId < 0) padId = id
                    p.x >= 870 && p.y in 280f..450f -> continue
                    p.x >= 945 && p.y >= 610 -> if (m.self.rockets) launcher = .12f
                    p.x >= 945 && p.y > 450 -> fire = true
                    lookId < 0 -> { lookId = id; lastX = p.x }
                }
            }
            if (id == padId) pad.set(p).sub(194f,542f).scl(1f/108).limit(1f)
            if (id == lookId) {
                if (m.over) inspectAngle += (p.x-lastX)*.012f
                else look = wrapAngle(look+(p.x-lastX)*.006f)
                lastX = p.x
            }
        }
        if (m.over) return
        val keyboard = Gdx.input
        val gas = when {
            keyboard.isKeyPressed(Keys.S) -> -1f
            keyboard.isKeyPressed(Keys.W) -> 1f
            else -> -pad.y
        }
        val steer = when {
            keyboard.isKeyPressed(Keys.D) -> 1f
            keyboard.isKeyPressed(Keys.A) -> -1f
            else -> pad.x
        }
        if (keyboard.isKeyPressed(Keys.LEFT)) look = wrapAngle(look-dt*1.6f)
        if (keyboard.isKeyPressed(Keys.RIGHT)) look = wrapAngle(look+dt*1.6f)
        if (keyboard.isKeyJustPressed(Keys.Q)) ammo = (ammo+7)%8
        if (keyboard.isKeyJustPressed(Keys.E)) ammo = (ammo+1)%8
        if (keyboard.isKeyJustPressed(Keys.G)) ground=(ground+1)%3
        if (fire || keyboard.isKeyPressed(Keys.SPACE)) trigger = .12f
        if (keyboard.isKeyPressed(Keys.R) && m.self.rockets) launcher = .12f
        m.commands[m.local] = CityCommand(gas,steer,look,ammo,trigger>0,launcher>0,ground)
        launcher = max(0f,launcher-dt)
        trigger = max(0f,trigger-dt)
    }

    private fun inspect(g: FactoryGame, m: CityMatch) = with(g) {
        val d = if (inspectEnemy) m.other else m.self
        box(0,0,1200,720,ink)
        text(if (m.self.life>0) "ПОБЕДА" else "ПОРАЖЕНИЕ",600,54,25,gold)
        text((if (inspectEnemy) "ПРОТИВНИК / " else "ВАШ ТАНК / ")+d.plan.name,600,112,18)
        for (x in 48..1160 step 32) for (y in 154..540 step 32) box(x,y,3,3,panel)
        voxels.cityTank(g,d,inspectEnemy,600,339,840,inspectAngle,.42f)
        text(d.wreck.status+"  /  HP "+d.life+"  /  ПРОБОИН "+d.wreck.count,600,562,16,mint)
        text("ВЕДИ ПАЛЬЦЕМ ДЛЯ ПОВОРОТА",600,604,13)
        btn(28,637,365,65,"< АРЕНА") { exit(g) }
        btn(410,637,760,65,if (inspectEnemy) "СВОЯ МАШИНА" else "МАШИНА ПРОТИВНИКА") {
            inspectEnemy = !inspectEnemy
        }
    }

    private fun badge(g: FactoryGame, d: CityDriver) = with(g) {
        if (d.notice > 0) {
            val y = 150+(d.notice*38).toInt()
            box(457,y,286,54,ink)
            box(457,y,5,54,gold)
            text(if (d.lastDamage==0) "НЕ ПРОБИЛ" else "УРОН  "+d.lastDamage,600,y+27,19,gold)
            if (d.wreck.tracks!=0) text("ГУСЕНИЦА СБИТА",600,y+69,14,red)
        }
    }

    private fun drawDriver(g: FactoryGame, d: CityDriver, enemy: Boolean, x: Int, y: Int, size: Int) = with(g) {
        val angle = d.hull-look-CITY_PI/2
        box(x-size/4,y+size/12,size/2,size/14,shadow)
        voxels.cityTank(g,d,enemy,x,y,size,angle,if(enemy) .17f else .43f)
        if (d.wreck.effect>0 && d.wreck.count>0) {
            val hit = d.wreck.impacts[d.wreck.count-1]
            val t = 1-d.wreck.effect/.65f
            val scale = size*1.48f/256
            val ox = x+((hit.x*cos(angle)-hit.y*sin(angle))*scale).toInt()
            val oy = y+(((hit.x*sin(angle)+hit.y*cos(angle))*(if (enemy) .17f else .42f)+22-hit.z)*scale).toInt()
            for (j in 0 until 20) {
                val r = (28+j*4)*t
                val sx = ox+(cos(j*7f)*r).toInt()
                val sy = oy+(sin(j*7f)*r*.66f-185*t+205*t*t).toInt()
                val w = ((1-t)*(10+j%7)).toInt()+1
                box(sx,sy,w,w,when {
                    j%3==0 -> panel
                    t<.27f -> gold
                    t<.55f -> Color.ORANGE
                    else -> Color.DARK_GRAY
                })
            }
        }
        if (d.flash>0) box(x-12,y-30,24,24,gold)
        if (d.extra>0 && d.small>2.45f) box(x+14,y-14,10,10,Color.ORANGE)
    }

    private fun battle(g: FactoryGame, m: CityMatch) = with(g) {
        val self = m.self
        val other = m.other
        val f = heading(look)
        val right = CityPoint(-f.y,f.x)
        var eye = self.p
        for (i in 0 until 55) {
            val next = eye-f*.11f
            if (m.streets.wall(next)) break
            eye = next
        }
        val height = max(1f,(eye-self.p).length()*.46f)
        val scene = background ?: CityBackdrop().also { background = it }
        scene.draw(batch,m.streets,eye,f,right,height)
        if(seenImpact!=m.streets.revision) {
            seenImpact=m.streets.revision
            dust=.6f
        }
        if(dust>0) {
            val offset=m.streets.impact-eye
            val z=offset.dot(f)
            if(z>1f) {
                val t=1f-dust/.6f
                val scale=720f/z
                for(i in 0..47) {
                    val dx=cos(i*13f)*(1+i%6)*t*.65f
                    val rise=(1+i%5)*t*(1-t)*2.5f
                    val w=(scale*(.08f+i%4*.055f)*(1-t)).toInt()+1
                    box(600+((offset.dot(right)+dx)*scale).toInt(),257+((height-rise)*scale).toInt(),
                        w,w,if(t<.18f) gold else if(i%3==0) Color.DARK_GRAY else Color.TAN)
                }
            }
        }
        val delta = other.p-eye
        val depth = delta.dot(f)
        var aimY = 331
        if (depth>1 && m.streets.clear(other.p,self.p) && m.streets.clear(eye,other.p)) {
            val x = 600+(780*delta.dot(right)/depth).toInt()
            val y = 257+(708*(height-.48f)/depth).toInt()
            val size = (2450/depth).toInt().coerceIn(46,540)
            if (x in -100..1300) {
                drawDriver(g,other,true,x,y,size)
                val top = y-size/5-46
                box(x-84,top,168,24,ink)
                box(x-81,top+3,162*other.life/other.maxLife,18,red)
                text(other.life.toString()+"/"+other.maxLife,x,top+12,12)
                if (abs(x-600)<75) aimY = y
            }
        }
        if(ground!=0) {
            val point=m.streets.trace(self.p,heading(self.aim),if(ground==1) 7f else 14f)-eye
            aimY=(257+708*height/point.dot(f).coerceAtLeast(1f)).toInt().coerceIn(100,590)
        }
        drawDriver(g,self,false,600,521,475)
        if (self.wreck.count>0 || self.wreck.tracks!=0) {
            box(376,608,448,35,ink)
            text(self.wreck.status,600,625,15,gold)
        }
        val cx = 600+(wrapAngle(self.aim-look).coerceIn(-.62f,.62f)*780).toInt()
        for (i in 0 until 32) {
            val v = heading(i*CITY_PI/16)*32f
            box(cx+v.x.toInt(),aimY+v.y.toInt(),5,5,if (self.reload>0) gold else mint)
        }
        box(cx-3,aimY-3,7,7,Color.WHITE)
        box(0,0,1200,62,ink)
        text("< ВЫХОД",94,31,16)
        hit(0,0,183,74) { exit(g) }
        text(if (m.bot) "КВАРТАЛ / БОТ" else "КВАРТАЛ / СЕТЬ",600,31,17,gold)
        val sec = m.elapsed.toInt()
        text((sec/60).toString().padStart(2,'0')+":"+(sec%60).toString().padStart(2,'0'),1093,31,17,mint)
        box(987,78,196,196,ink)
        for(i in 0..15) {
            val x=5+i%4*12
            val y=5+i/4*12
            if(m.streets.revisions[i]==0) box(1006+y*3,250-(x+6)*3,21,21,panel)
            else for(a in x..x+6) for(b in y..y+6)
                if(m.streets.wall(a+.5f,b+.5f)) box(1006+b*3,250-a*3,3,3,panel)
        }
        for (d in m.drivers) {
            val x = 1006+(d.y*3).toInt()
            val y = 250-(d.x*3).toInt()
            box(x-5,y-5,11,11,if (d===self) mint else red)
            if (d===self) box(x+(f.y*15).toInt()-3,y-(f.x*15).toInt()-3,7,7,gold)
            if (d.missileTime>0) box(1002+(d.missileY*3).toInt(),246-(d.missileX*3).toInt(),8,8,gold)
        }
        for (i in 0 until 36) {
            val v = heading(i*CITY_PI/18)*104f
            box(190+v.x.toInt(),538+v.y.toInt(),8,8,Color.WHITE)
        }
        box(164+(pad.x*82).toInt(),512+(pad.y*82).toInt(),60,60,padColor)
        box(870,282,320,62,panel)
        text(when(ground) { 1 -> "ГРУНТ  7 М"; 2 -> "ГРУНТ  14 М"; else -> "ПРЯМОЙ ОГОНЬ" },1030,313,15,mint)
        hit(870,282,320,62) { ground=(ground+1)%3 }
        box(870,350,320,100,ink)
        text("< "+ammoNames[ammo]+" >",1030,400,15,gold)
        hit(870,350,160,100) { ammo = (ammo+7)%8 }
        hit(1030,350,160,100) { ammo = (ammo+1)%8 }
        if (self.missileTime>0) text("ПТУР / ВЕДИ ПРИЦЕЛ",600,108,16,gold)
        box(965,490,196,120,if (self.reload>0) panel else gold)
        fun seconds(t: Float) = String.format(Locale.ROOT,"%.1f",t)
        text(if (self.reload>0) seconds(self.reload) else "ОГОНЬ",1063,550,21,if (self.reload>0) Color.WHITE else ink)
        hit(945,451,255,159) { trigger = .12f }
        if (self.machineGun) text("ПУЛЕМЕТ",1063,470,14,if (self.burst>0) gold else mint)
        if (self.rockets) {
            box(965,624,196,80,if (self.salvo>0) panel else mint)
            text(if (self.salvo>0) "РАКЕТЫ "+seconds(self.salvo) else "РАКЕТЫ",1063,664,17,if (self.salvo>0) gold else ink)
            hit(945,610,255,110) { launcher = .12f }
        }
        box(372,657,456,44,ink)
        box(378,663,444*self.life/self.maxLife,32,if (self.hurt>0) red else green)
        text(self.life.toString()+" / "+self.maxLife,600,679,18)
        text((self.speed*3.6f).toInt().toString()+" КМ/Ч",194,679,16)
        link?.let {
            if (!it.connected) {
                box(270,272,660,115,ink)
                text(it.message,600,329,20,gold)
            }
        }
    }
}
