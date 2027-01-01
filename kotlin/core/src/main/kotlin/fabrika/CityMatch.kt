package fabrika

import kotlin.math.*

const val CITY_PI = 3.1415927f
data class CityPoint(val x: Float, val y: Float) {
    operator fun plus(other: CityPoint) = CityPoint(x + other.x, y + other.y)
    operator fun minus(other: CityPoint) = CityPoint(x - other.x, y - other.y)
    operator fun times(t: Float) = CityPoint(x * t, y * t)
    fun dot(other: CityPoint) = x * other.x + y * other.y
    fun length() = sqrt(dot(this))
    fun bearing() = atan2(y, x)
}

fun heading(a: Float) = CityPoint(cos(a), sin(a))
fun wrapAngle(angle: Float): Float {
    val a = angle % (CITY_PI * 2)
    return when {
        a > CITY_PI -> a - 2 * CITY_PI
        a <= -CITY_PI -> a + 2 * CITY_PI
        else -> a
    }
}

object Streets {
    fun wall(x: Float, y: Float) = x < 1 || y < 1 || x >= 51 || y >= 51 || (x % 12 >= 5 && y % 12 >= 5)
    fun wall(p: CityPoint) = wall(p.x, p.y)
    fun free(p: CityPoint): Boolean =
        !wall(p.x-.69f,p.y-.69f) && !wall(p.x-.69f,p.y+.69f) &&
        !wall(p.x+.69f,p.y-.69f) && !wall(p.x+.69f,p.y+.69f)

    fun clear(a: CityPoint, b: CityPoint): Boolean {
        val delta = b-a
        val steps = (delta.length()*12).toInt()+1
        for (i in 1 until steps) {
            val t = i.toFloat()/steps
            if (wall(a.x+delta.x*t,a.y+delta.y*t)) return false
        }
        return true
    }

    // Coordinates are at street cell centres. Propagate the first step, not the whole route.
    fun waypoint(start: CityPoint, goal: CityPoint): CityPoint {
        val origin = start.y.toInt()*52 + start.x.toInt()
        fun point(i: Int) = CityPoint(i%52+.5f,i/52+.5f)
        val first = IntArray(52*52) { -1 }
        val queue = IntArray(first.size)
        val offsets = intArrayOf(1,-1,52,-52)
        var head = 0
        var tail = 0
        queue[tail++] = origin
        first[origin] = origin
        while (head < tail) {
            val cell = queue[head++]
            if ((point(cell)-goal).length() < 1.6f) return point(first[cell])
            for (off in offsets) {
                val next = cell+off
                if (first[next] == -1 && free(point(next))) {
                    first[next] = if (cell == origin) next else first[cell]
                    queue[tail++] = next
                }
            }
        }
        return goal
    }
}

data class CityCommand(val gas: Float = 0f, val steer: Float = 0f, val aim: Float = 0f,
                       val ammo: Int = 0, val fire: Boolean = false)

class CityDriver(val plan: Plan, side: Int) {
    val wreck = CombatDamage(plan)
    var p = CityPoint(if (side == 0) 14f else 38f, 26.5f)
    val x get() = p.x
    val y get() = p.y
    var hull = side*CITY_PI
    var aim = hull
    var aux = hull
    var speed = 0f
    var reload = side*.8f
    var small = 1f
    var flash = 0f
    var hurt = 0f
    var burst = 0f
    var salvo = 0f
    var missileTime = 0f
    var course = 0f
    var notice = 0f
    var missile = CityPoint(0f,0f)
    val missileX get() = missile.x
    val missileY get() = missile.y
    var lastDamage = 0
    var trackHits = 0
    val maxLife = 90 + min(60, plan.parts.filter {
        it.k == Kind.Днище || it.k == Kind.Борт || it.k == Kind.Лоб
    }.sumOf { it.armor }*6)
    var life = maxLife
    private val guns = plan.parts.filter { it.gun }
    val damage = (17 + (guns.maxByOrNull { it.x }?.bore ?: 0)/8).coerceIn(20,42)
    private val primary = guns.maxByOrNull { it.x }
    val canFire get() = primary?.let { wreck.usable(it) } == true
    fun canFire(ammo:Int) = when {
        ammo==6 && plan.parts.any { it.k==Kind.Пулемет } -> machineGun
        ammo in 4..5 && plan.parts.any { it.k==Kind.Ракетница } -> rockets
        else -> canFire
    }
    val extra get() = guns.filter { it!==primary && wreck.usable(it) }
        .mapNotNull { wreck.pivot(it) }.distinct().count { it!==wreck.main && !wreck.jammed(it) }.coerceAtMost(3)
    val limit = (Balance.speed(plan)*.55f).coerceIn(2.4f,5.6f)
    val machineGun get() = plan.parts.any { it.k == Kind.Пулемет && wreck.usable(it) }
    val rockets get() = plan.parts.any { it.k == Kind.Ракетница && wreck.usable(it) }

    fun hit(amount: Int) {
        if (life <= 0) return
        val actual = min(life,amount)
        lastDamage = (if (notice > .85f) lastDamage else 0) + actual
        notice = 1.15f
        life -= actual
        if (actual > 0) hurt = .18f
    }

    fun impact(type: Int, power: Int, distance: Float, angle: Float, offset: Float) {
        val relative = wrapAngle(angle-hull)
        if (type == 6) {
            trackHits++
            if (trackHits >= 6) {
                trackHits = 0
                wreck.tracks = wreck.tracks or (if (offset < 0) 1 else 2)
            }
            hit(1)
            return
        }
        val amount = resolveDamage(plan,type,power,distance,relative)
        val high = type==3 || type==7
        val height = if(high) primary?.let { it.z+it.h*.5f } ?: 13f else 13f
        if (amount > 0 && !wreck.strike(relative,offset,height,aim-hull,aux-hull) &&
            (height==13f || !wreck.strike(relative,offset,13f,aim-hull,aux-hull))) return
        hit(amount)
    }
}

fun resolveDamage(plan: Plan, type: Int, power: Int, distance: Float, angle: Float): Int {
    val plate = if (cos(angle) < -.65f) Kind.Лоб else Kind.Борт
    val armor = 4 + (plan.parts.filter { it.k == plate }.maxOfOrNull { it.armor } ?: 1) +
        if (plate == Kind.Лоб) 2 else 0
    val penetration = when (type) {
        1 -> 17f
        2 -> 5f
        3 -> 22f
        4 -> 4f + distance*.38f
        5 -> 10f
        6 -> return 1
        7 -> 19f
        else -> 9f
    }
    if (penetration < armor) return if (type == 2) power/2 else 0
    val factor = when (type) {
        1 -> .8f
        2 -> 1.5f
        3 -> 2.2f
        4 -> 1.3f
        5 -> 1.4f
        7 -> .75f
        else -> 1f
    }
    return (power*factor).toInt()
}

class CityMatch(a: Plan, b: Plan, val bot: Boolean = true, val local: Int = 0) {
    // Both sets of controls must reach the same physics step before resolving fire.
    var movement: ((Array<CityDriver>,FloatArray,FloatArray,Float)->Unit)? = null
    private val thrust=FloatArray(2)
    private val yaw=FloatArray(2)
    private val inputs=Array(2) { CityCommand() }
    val drivers = arrayOf(CityDriver(a,0),CityDriver(b,1))
    val commands = Array(2) { CityCommand() }
    var elapsed = 0f
    private var routeTime = 0f
    private var waypoint = CityPoint(0f,0f)
    val over get() = drivers[0].life <= 0 || drivers[1].life <= 0
    val self get() = drivers[local]
    val other get() = drivers[1-local]

    fun effects(dt: Float) {
        for (d in drivers) {
            d.notice = max(0f,d.notice-dt)
            d.wreck.effect = max(0f,d.wreck.effect-dt)
        }
    }

    private fun autopilot(d: CityDriver, enemy: CityDriver, visible: Boolean, delta: CityPoint): CityCommand {
        if (!visible && elapsed >= routeTime) {
            waypoint = Streets.waypoint(d.p,enemy.p)
            routeTime = elapsed+.22f
        }
        val error = wrapAngle((if (visible) delta else waypoint-d.p).bearing()-d.hull)
        val gas = when {
            visible && delta.length() < 8 -> -.45f
            abs(error) < .7f -> .65f
            else -> 0f
        }
        return CityCommand(gas,(error*2).coerceIn(-1f,1f),
            delta.bearing()+.055f*sin(elapsed*2),fire = visible && elapsed > 2)
    }

    private fun turn(current: Float, target: Float, limit: Float) =
        wrapAngle(current + wrapAngle(target-current).coerceIn(-limit,limit))

    fun simulate(deltaTime: Float) {
        if (over) return
        val dt = deltaTime.coerceIn(0f,.06f)
        elapsed += dt
        for (i in 0..1) {
            val d = drivers[i]
            val target = drivers[1-i]
            val delta = target.p - d.p
            val visible = Streets.clear(d.p,target.p)
            val ai = bot && i == 1
            val input = if (ai) autopilot(d,target,visible,delta) else commands[i]
            inputs[i]=input
            val drift = when (d.wreck.tracks) { 1 -> -.85f; 2 -> .85f; else -> 0f }
            yaw[i]=if(d.wreck.tracks==3) 0f else input.steer*1.72f+drift*input.gas
            thrust[i]=input.gas*d.wreck.mobility*d.limit*(if (input.gas < 0) .65f else 1f)
        }
        val physics=movement
        if(physics!=null) physics(drivers,thrust,yaw,dt)
        else moveHeadless(dt)
        for(i in 0..1) {
            val d=drivers[i]
            val target=drivers[1-i]
            val delta=target.p-d.p
            val distance=delta.length()
            val bearing=delta.bearing()
            val visible=Streets.clear(d.p,target.p)
            val ai=bot && i==1
            val input=inputs[i]
            d.aim = if(d.wreck.jammed(d.wreck.main)) wrapAngle(d.hull+d.wreck.rotation(d.wreck.main,0f,0f))
                else turn(d.aim,input.aim,dt*2.7f)
            d.aux = turn(d.aux,bearing,dt*1.45f)
            d.reload -= dt
            d.small -= dt
            d.flash -= dt
            d.hurt -= dt

            if (d.missileTime > 0) {
                d.missileTime -= dt
                d.course = turn(d.course,input.aim,2*dt)
                val next = d.missile+heading(d.course)*(dt*13)
                if (Streets.wall(next) || !Streets.clear(d.missile,next)) d.missileTime = 0f
                else if ((next-target.p).length() < 1) {
                    target.impact(3,d.damage,distance,d.course,0f)
                    d.missileTime = 0f
                }
                d.missile = next
            }

            val ammo = input.ammo
            val aimed = visible && abs(wrapAngle(bearing-d.aim)) < atan2(.94f,distance)
            if (input.fire && d.canFire(ammo) && d.reload <= 0 && d.missileTime <= 0) {
                d.reload = if (ai) 3.4f else when (ammo) {
                    3 -> 5f
                    4 -> 2.8f
                    5 -> 3f
                    6 -> .15f
                    else -> 2.1f
                }
                d.flash = if (ammo == 6) .05f else .15f
                if (ammo == 3) {
                    d.missile = d.p
                    d.course = d.aim
                    d.missileTime = 5f
                } else if (aimed) {
                    target.impact(ammo,d.damage,distance,d.aim,sin(wrapAngle(d.aim-bearing))*distance*44)
                }
            }
            d.burst -= dt
            d.salvo -= dt
            if (input.fire && aimed) {
                if (ammo != 6 && d.machineGun && d.burst <= 0) {
                    target.impact(6,d.damage,distance,d.aim,wrapAngle(d.aim-bearing))
                    d.burst = .25f
                }
                if (d.rockets && d.salvo <= 0) { target.hit(12); d.salvo = 6f }
            }
            if (d.extra > 0 && visible && d.small <= 0 && abs(wrapAngle(bearing-d.aux)) < .035f) {
                d.small = 2.6f
                target.hit(2*d.extra)
            }
            if (target.life <= 0) break
        }
    }

    // JVM-only simulation used by core tests without native libraries.
    private fun moveHeadless(dt:Float) {
        for(i in drivers.indices) {
            val d=drivers[i]
            d.hull=wrapAngle(d.hull+yaw[i]*dt)
            d.speed=if(d.wreck.tracks==3) 0f else d.speed+(thrust[i]-d.speed)*min(1f,dt*4)
            val step=heading(d.hull)*(d.speed*dt)
            fun move(p:CityPoint) {
                if(Streets.free(p) && (p-drivers[1-i].p).length()>2.1f) d.p=p
            }
            move(CityPoint(d.x+step.x,d.y))
            move(CityPoint(d.x,d.y+step.y))
        }
    }
}
