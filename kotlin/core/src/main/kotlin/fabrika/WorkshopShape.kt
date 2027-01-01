package fabrika

import kotlin.math.*

data class Vec(val x: Float, val y: Float) {
    constructor(x: Int, y: Int) : this(x.toFloat(), y.toFloat())
    constructor(x: Int, y: Float) : this(x.toFloat(), y)
    constructor(x: Float, y: Int) : this(x, y.toFloat())

    operator fun plus(other: Vec) = Vec(x + other.x, y + other.y)
    operator fun minus(other: Vec) = Vec(x - other.x, y - other.y)
    operator fun times(other: Vec) = Vec(x * other.x, y * other.y)
    operator fun times(s: Float) = Vec(x * s, y * s)
    operator fun times(s: Int) = this * s.toFloat()
    operator fun div(s: Float) = Vec(x / s, y / s)
    operator fun div(s: Int) = this / s.toFloat()
    fun length() = hypot(x, y)
}

object Shape {
    fun rotate(v: Vec, angle: Int) = rotate(v, angle.toFloat())
    fun rotate(v: Vec, angle: Float): Vec {
        val a = angle * (PI.toFloat() / 180f)
        val c = cos(a)
        val s = sin(a)
        return Vec(v.x * c - v.y * s, v.x * s + v.y * c)
    }

    private fun circle(x: Float, y: Float) = List(20) {
        val a = it * PI.toFloat() / 10f
        Vec(x * cos(a), y * sin(a))
    }

    fun local(p: Part): List<Vec> {
        if (p.points.size >= 3) return p.points.toList()
        val l = p.l / 2f
        val w = p.width / 2
        val c = min(3f, min(l, w) * .45f)
        if (p.gun) {
            val tip = w * (1 - .15f * p.style)
            return listOf(Vec(-l,-w), Vec(l,-tip), Vec(l,tip), Vec(-l,w))
        }
        if (p.k == Kind.Погон || p.k == Kind.Люк || p.k == Kind.Башенка) return circle(l,w)
        return listOf(Vec(-l+c,-w),Vec(l-c,-w),Vec(l,-w+c),Vec(l,w-c),Vec(l-c,w),Vec(-l+c,w),Vec(-l,w-c),Vec(-l,-w+c))
    }

    fun top(p: Part) = local(p).map { p.pos + rotate(it,p.angle) }

    fun side(p: Part): List<Vec> {
        val z = -p.z.toFloat()
        val h = p.h.toFloat()
        val center = Vec(p.x, z - h / 2)
        if (p.profile.size >= 3) return p.profile.map { it + center }
        if (p.wheel) return circle(p.l / 2f, h / 2).map { it + center }
        val outline = top(p)
        val a = outline.minOf { it.x }
        val b = outline.maxOf { it.x }
        val s = (b-a) * p.slope / 100
        return listOf(Vec(a,z),Vec(a+s,z-h),Vec(b-s,z-h),Vec(b,z))
    }

    fun cross(a: Vec, b: Vec) = a.x * b.y - a.y * b.x

    fun area(p: Part): Float {
        val v = top(p)
        var a = 0f
        for (i in v.indices) a += cross(v[i], v[(i+1) % v.size])
        return abs(a) / 2
    }

    fun contains(v: List<Vec>, p: Vec): Boolean {
        var inside = false
        var j = v.lastIndex
        for (i in v.indices) {
            val a = v[i]
            val b = v[j]
            if ((a.y > p.y) != (b.y > p.y) && p.x < (b.x-a.x)*(p.y-a.y)/(b.y-a.y)+a.x) inside = !inside
            j = i
        }
        return inside
    }

    private fun cut(a: Vec, b: Vec, c: Vec, d: Vec, touch: Boolean): Boolean {
        val x = cross(b-a,c-a) * cross(b-a,d-a)
        val y = cross(d-c,a-c) * cross(d-c,b-c)
        if (!touch) return x < 0 && y < 0
        return x <= 0 && y <= 0 &&
            max(a.x,b.x) >= min(c.x,d.x) && max(c.x,d.x) >= min(a.x,b.x) &&
            max(a.y,b.y) >= min(c.y,d.y) && max(c.y,d.y) >= min(a.y,b.y)
    }

    fun bad(v: List<Vec>): Pair<Int, Int> {
        val n = v.size
        for (i in v.indices) for (j in i+2 until n)
            if ((j+1)%n != i && cut(v[i],v[(i+1)%n],v[j],v[(j+1)%n],true)) return i to j
        return -1 to -1
    }

    fun overlap(a: List<Vec>, b: List<Vec>): Boolean {
        if (a.any { contains(b,it) } || b.any { contains(a,it) }) return true
        for (i in a.indices) for (j in b.indices)
            if (cut(a[i],a[(i+1)%a.size],b[j],b[(j+1)%b.size],false)) return true
        return false
    }

    fun blocked(d: Plan, t: Part, angle: Int): Boolean {
        val v = top(t).map { t.pos + rotate(it-t.pos,angle) }
        return d.parts.any { q ->
            q !== t && q.parent != t.id &&
                (q.k == Kind.Башня || q.k == Kind.Рубка || q.k == Kind.Надстройка) &&
                q.z < t.z + t.h && t.z < q.z + q.h && overlap(v,top(q))
        }
    }
}
