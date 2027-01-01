package fabrika

import java.nio.ByteBuffer
import kotlin.math.*

data class CombatPoint(val x: Float, val y: Float, val z: Float)
class CombatVoxel(val p: CombatPoint, val step: Float, var color: Int, var hidden: Boolean, var burnt: Boolean = false)

// RGB888 throughout the simulation. The renderer adds the alpha channel.
private val paints = intArrayOf(0x719148,0xbb975e,0x566b7a,0xe0a73d,0xa24431,0x2d635e,0xcfdbce,0x363a44)

fun mixVoxel(a: Int, b: Int, t: Float): Int {
    fun channel(shift: Int): Int {
        val x = (a shr shift) and 255
        return (x + (((b shr shift) and 255) - x) * t).toInt() shl shift
    }
    return channel(16) or channel(8) or channel(0)
}

fun bakeVoxels(p: Part, battle: Boolean, enemy: Boolean = false, highlight: Int = 0): MutableList<CombatVoxel> {
    val result = ArrayList<CombatVoxel>()
    val shape = Shape.local(p)
    val l = shape.minOf { it.x }
    val b = shape.maxOf { it.x }
    val w = shape.minOf { it.y }
    val e = shape.maxOf { it.y }
    val step = max(if (battle) 3f else 2f, max(b-l,e-w)/72f)
    val ink = 0x0f171f
    var paint = if (enemy && p.paint.color == 0) 0xc44d34 else paints[p.paint.color]
    if (p.k == Kind.Фара) paint = 0xffffe0
    if (p.id == highlight) paint = mixVoxel(paint,0xffb637,.78f)
    val angle = p.angle * (PI.toFloat()/180f)
    val ca = cos(angle)
    val sa = sin(angle)
    val hollow = p.points.isEmpty() && p.slope == 0 && p.angle == 0 &&
        (p.k == Kind.Днище || p.k == Kind.Борт || p.k == Kind.Крыша)
    var x = l + min(step,b-l)/2
    while (x < b) {
        var y = w + min(step,e-w)/2
        while (y < e) {
            if (Shape.contains(shape,Vec(x,y))) {
                var height = min(step,p.h.toFloat())/2
                while (height < p.h) {
                    val z = height
                    height += step
                    val top = height >= p.h
                    if (!battle && !top && z >= step && p.points.isEmpty() &&
                        (p.k == Kind.Днище || p.k == Kind.Башня || p.k == Kind.Борт || p.k == Kind.Крыша) &&
                        x > l+step+3 && x < b-step-3 && y > w+step+3 && y < e-step-3) continue
                    var dx = x
                    var dy = y
                    var color = paint
                    val h = .5f*p.h
                    val t = z/p.h
                    if (p.k == Kind.Лента || p.wheel) {
                        val ax = if (p.wheel) x else max(0f,abs(x)-p.l*.5f+h)
                        if (p.profile.size >= 3) {
                            if (!Shape.contains(p.profile,Vec(x,h-z))) continue
                        } else if (ax*ax+(z-h)*(z-h) > h*h) continue
                        val spoke = if (p.wheel) x else (x-l)%14-7
                        val radius = spoke*spoke+(z-h)*(z-h)
                        color = when {
                            radius < 6 -> 0xb0c4de
                            radius < 25 -> paint
                            radius < 36 -> ink
                            ((x-l)/step).toInt()%2 == 0 -> 0x2f3b44
                            else -> 0x4b5a62
                        }
                    } else {
                        if (p.k == Kind.Борт || p.k == Kind.Лоб || p.k == Kind.Корма) {
                            if (p.profile.size >= 3 && !Shape.contains(p.profile,Vec(x,h-z))) continue
                            if (p.k == Kind.Борт) {
                                val left = if (p.profile.size == 4) l+(p.profile[0].x-l)*t else l
                                val right = if (p.profile.size == 4) b+(p.profile[1].x-b)*t else b
                                val inset = p.rearInset+(p.frontInset-p.rearInset)*(x-left)/max(1f,right-left)
                                dy -= p.y.sign*inset*t
                            } else {
                                dx += (p.rearInset-p.frontInset)*t
                                dy *= 1-2*p.topInset*t/p.width
                            }
                        }
                        dx *= 1-2*p.slope*.01f*t
                        if (p.k == Kind.Башня && p.points.isEmpty()) {
                            dx *= 1-.14f*t
                            dy *= 1-.18f*t
                        }
                        if (p.gun && (x > b-5 || x < l+10)) color = mixVoxel(color,ink,.42f)
                        if (p.k == Kind.Эмблема) color = 0xfffff0
                        if (p.paint.pattern > 0 && sin(x/p.paint.scale)+cos(y/p.paint.scale+z*.2f) > .45f)
                            color = mixVoxel(color,ink,.35f)
                    }
                    color = when {
                        !top -> mixVoxel(color,ink,.24f+.18f*(1-t))
                        x < l+step || y < w+step -> mixVoxel(color,0xfffff0,.24f)
                        else -> color
                    }
                    val point = CombatPoint(p.x+dx*ca-dy*sa,p.y+dx*sa+dy*ca,p.z+z)
                    val hidden = battle && hollow && z > step && p.h-z > step &&
                        abs(dx) < p.l/2f-step-3 && abs(dy) < p.width/2-step-3
                    result.add(CombatVoxel(point,step,color,hidden))
                }
            }
            y += step
        }
        x += step
    }
    return result
}

class CombatDamage(private val plan: Plan) {
    val hull = VoxelHull(plan)
    private val targets = plan.parts.zip(hull.modules)
    val main = plan.parts.filter { it.k==Kind.Башня }.maxByOrNull { it.x }
    private val pivots = plan.parts.associateWith { part ->
        var root=part
        for(i in plan.parts.indices) {
            if(root.k==Kind.Башня) break
            root=plan.find(root.parent) ?: break
        }
        root.takeIf { it.k==Kind.Башня }
    }
    fun pivot(p:Part) = pivots[p]
    private val rear = plan.parts.filter { it.gun && it.angle==180 }.map { it.parent }
    private val initial = hull.modules.associate { it.part to it.count }
    private val broken = mutableSetOf<Int>()
    private val locked = mutableMapOf<Int,Float>()
    private val rotations = FloatArray(16)
    fun usable(p:Part):Boolean {
        var root=p
        for(i in plan.parts.indices) {
            if(root.id in broken) return false
            root=plan.find(root.parent) ?: break
        }
        return true
    }
    fun jammed(p:Part?) = p?.id in locked
    fun rotation(p:Part?,aim:Float,aux:Float):Float {
        if(p==null) return 0f
        return locked[p.id] ?: if(p===main) aim else aux-(if(p.id in rear) CITY_PI else 0f)
    }
    private fun local(point:CombatPoint,p:Part?,angle:Float):CombatPoint {
        if(p==null || angle==0f) return point
        val x=point.x-p.x
        val y=point.y-p.y
        return CombatPoint(p.x+x*cos(angle)+y*sin(angle),p.y+y*cos(angle)-x*sin(angle),point.z)
    }
    val impacts = Array(8) { CombatPoint(0f,0f,0f) }
    var count = 0
        private set
    var tracks = 0
    var wheels = 0
        private set
    var engine = false
        private set
    var effect = 0f
    val mobility: Float get() = (when (tracks) { 3 -> 0f; 0 -> 1f; else -> .36f }) *
        (if (engine) .48f else 1f) * max(.45f,1f-wheels*.15f)
    val status: String get() = when {
        tracks == 3 -> "ХОД ПОТЕРЯН"
        tracks == 1 -> "ЛЕВАЯ ГУСЕНИЦА"
        tracks == 2 -> "ПРАВАЯ ГУСЕНИЦА"
        broken.isNotEmpty() -> "ОРУДИЕ ВЫВЕДЕНО ИЗ СТРОЯ"
        locked.isNotEmpty() -> "БАШНЯ ЗАКЛИНЕНА"
        engine -> "МОТОР ПОВРЕЖДЕН"
        wheels > 0 -> "КАТОК ПОВРЕЖДЕН"
        count > 0 -> "ПРОБОИНА"
        else -> "БЕЗ ПОВРЕЖДЕНИЙ"
    }

    fun strike(direction: Float, offset: Float, z:Float=13f, aim:Float=0f, aux:Float=0f):Boolean {
        val fx=cos(direction)
        val fy=sin(direction)
        val unit=CELL_METRES/3
        val origin=CombatPoint(-25/unit*fx-offset*fy,-25/unit*fy+offset*fx,z)
        var hit:CombatPoint?=null
        var distance=50f
        for((part,grid) in targets) {
            val pivot=pivot(part)
            val angle=rotation(pivot,aim,aux)
            val o=local(origin,pivot,angle)
            val dir=floatArrayOf(cos(direction-angle),sin(direction-angle),0f)
            val next=grid.cast(floatArrayOf(o.x*unit,o.y*unit,z*unit),dir,distance) ?: continue
            distance=next.distance
            val base=grid.start
            hit=local(CombatPoint((base[0]+next.x)*3+1.5f,(base[1]+next.y)*3+1.5f,
                (base[2]+next.z)*3+1.5f),pivot,-angle)
        }
        carve(hit ?: return false,aim,aux)
        return true
    }

    fun carve(center: CombatPoint,aim:Float=0f,aux:Float=0f) {
        if (count >= impacts.size) return
        rotations[count*2]=aim
        rotations[count*2+1]=aux
        impacts[count++] = center
        effect = .65f
        for ((p,grid) in targets) {
            val before=grid.count
            val pivot=pivot(p)
            val angle=rotation(pivot,aim,aux)
            grid.damage(local(center,pivot,angle),hull.sampler(grid,pivot,angle))
            if(before==grid.count) continue
            hull.separate(grid,pivot,angle)
            val left=grid.count.toFloat()/initial.getValue(p.id)
            if(p.k==Kind.Башня && left<.75f) {
                locked[p.id]=angle
                if(left<.25f) broken.add(p.id)
            }
            if((p.gun || p.k==Kind.Пулемет || p.k==Kind.Ракетница || p.k==Kind.Маска) && left<.75f)
                broken.add(p.id)
            if(p.k==Kind.Лента && before-grid.count>=max(3,before/14))
                tracks=tracks or if(p.y<0) 1 else 2
            if(p.wheel && grid.count<before*.6f) { hull.separate(grid,pivot,angle,true); wheels++ }
            if(p.k==Kind.Мотор && grid.count<before*.85f) engine=true
        }
        for((p,grid) in targets) {
            val pivot=pivot(p) ?: continue
            if(pivot.id in broken && grid.count>0)
                hull.separate(grid,pivot,rotation(pivot,aim,aux),true)
        }
    }

    fun writeAngles(buf:ByteBuffer) { for(a in rotations) buf.putFloat(a) }
    fun readAngles(buf:ByteBuffer) { for(i in rotations.indices) rotations[i]=buf.float }

    fun write(buf: ByteBuffer) {
        buf.putFloat(count.toFloat())
        for (v in impacts) buf.putFloat(v.x).putFloat(v.y).putFloat(v.z)
    }

    fun read(buf: ByteBuffer) {
        val total = buf.float.toInt().coerceIn(0,impacts.size)
        for (i in impacts.indices) {
            val center = CombatPoint(buf.float,buf.float,buf.float)
            if (i >= count && i < total) carve(center,rotations[i*2],rotations[i*2+1])
        }
    }
}
