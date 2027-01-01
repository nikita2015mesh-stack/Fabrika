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
    val cells = plan.parts.associate { it.id to bakeVoxels(it,true) }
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
        engine -> "МОТОР ПОВРЕЖДЕН"
        wheels > 0 -> "КАТОК ПОВРЕЖДЕН"
        count > 0 -> "ПРОБОИНА"
        else -> "БЕЗ ПОВРЕЖДЕНИЙ"
    }

    fun strike(direction: Float, offset: Float) {
        if (count >= impacts.size) return
        val fx = cos(direction)
        val fy = sin(direction)
        var best = Float.MAX_VALUE
        var center: CombatPoint? = null
        for (p in plan.parts) {
            if (p.gun || p.k == Kind.Башня || p.z > 26) continue
            for (cell in cells.getValue(p.id)) {
                val v = cell.p
                val across = v.y*fx-v.x*fy-offset
                val high = v.z-13
                val score = v.x*fx+v.y*fy+.6f*across*across+.24f*high*high
                if (score < best) {
                    center = v
                    best = score
                }
            }
        }
        center?.let { carve(it) }
    }

    fun carve(center: CombatPoint) {
        if (count >= impacts.size) return
        impacts[count++] = center
        effect = .65f
        for (p in plan.parts) {
            if (p.k == Kind.Башня || p.gun) continue
            val list = cells.getValue(p.id)
            val before = list.size
            var write = 0
            for (i in 0 until before) {
                val cell = list[i]
                val v = cell.p
                val dx = v.x-center.x
                val dy = v.y-center.y
                val dz = v.z-center.z
                val d = dx*dx+dy*dy+dz*dz
                val rough = (abs(v.x*13+v.y*7+v.z*5).toInt()%5)*13
                if (d < 212+rough) continue
                if (d < 495+rough) cell.hidden = false
                if (d < 360+rough) {
                    cell.burnt = true
                    cell.color = if (d < 283+rough) {
                        if (rough < 25) 0x101317 else 0x2e2724
                    } else if (rough > 38) 0xa97340 else 0x484941
                }
                list[write++] = cell
            }
            if (write == before) continue
            list.subList(write,before).clear()
            if (p.k == Kind.Лента && before-write >= max(3,before/14)) tracks = tracks or (if (p.y < 0) 1 else 2)
            if (p.wheel && write < before*.6f) { list.clear(); wheels++ }
            if (p.k == Kind.Мотор && write < before*.85f) engine = true
        }
    }

    fun write(buf: ByteBuffer) {
        buf.putFloat(count.toFloat())
        for (v in impacts) buf.putFloat(v.x).putFloat(v.y).putFloat(v.z)
    }

    fun read(buf: ByteBuffer) {
        val total = buf.float.toInt().coerceIn(0,impacts.size)
        for (i in impacts.indices) {
            val center = CombatPoint(buf.float,buf.float,buf.float)
            if (i >= count && i < total) carve(center)
        }
    }
}
