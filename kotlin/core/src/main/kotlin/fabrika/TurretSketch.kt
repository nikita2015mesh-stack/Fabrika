package fabrika

import kotlin.math.*

/** Local plan view, in the same units as Part.points. */
data class TurretSketch(
    val path: List<Vec> = emptyList(),
    val closed: Boolean = false,
    val height: Int = 14,
    val angle: Int = 0
) {
    fun problem(): String {
        if (path.size > 128) return "МАКСИМУМ 128 ТОЧЕК"
        if (path.distinct().size != path.size) return "ТОЧКИ СОВПАЛИ"
        if (!closed) return ""
        if (path.size < 3) return "НУЖНО ТРИ ТОЧКИ"
        if (Shape.bad(path).first >= 0) return "КОНТУР ПЕРЕСЕКАЕТ СЕБЯ"
        for (i in path.indices) {
            val a = path[(i+path.lastIndex)%path.size] - path[i]
            val b = path[(i+1)%path.size] - path[i]
            if (abs(Shape.cross(a,b)) < .0001f && a.x*b.x+a.y*b.y > 0) return "РЕБРА НАЛОЖИЛИСЬ"
        }
        if (abs(doubleArea(path)) < 8f) return "УВЕЛИЧЬ КОНТУР"
        return ""
    }

    private fun doubleArea(v: List<Vec>) = v.indices.fold(0f) { sum,i ->
        sum + Shape.cross(v[i], v[(i+1)%v.size])
    }

    fun corner(i: Int, smooth: Boolean): TurretSketch {
        val p = path[i]
        fun inset(q: Vec): Vec {
            val d = q-p
            return p+d*min(.4f, 4f/d.length())
        }
        val a = inset(path[(i+path.lastIndex)%path.size])
        val b = inset(path[(i+1)%path.size])
        val replacement = if (!smooth) listOf(a,b) else List(7) {
            val t = it/6f
            a*((1-t)*(1-t)) + p*(2*t*(1-t)) + b*(t*t)
        }
        return copy(path = path.take(i) + replacement + path.drop(i+1))
    }

    // A single turret cannot represent disconnected islands. Accept one through cut.
    fun cut(a: Vec, b: Vec): TurretSketch? {
        val sides = path.map { Shape.cross(b-a,it-a) }
        val signs = sides.filter { abs(it) > .0001f }
        if (signs.isEmpty() || signs.indices.count { signs[it]*signs[(it+1)%signs.size] < 0 } != 2) return null
        val left = mutableListOf<Vec>()
        val right = mutableListOf<Vec>()
        for (i in path.indices) {
            val j = (i+1)%path.size
            val s = sides[i]
            val t = sides[j]
            if (s >= -.0001f) left.add(path[i])
            if (s <= .0001f) right.add(path[i])
            if (abs(s) > .0001f && abs(t) > .0001f && s*t < 0) {
                val hit = path[i]+(path[j]-path[i])*(s/(s-t))
                left.add(hit)
                right.add(hit)
            }
        }
        return copy(path = if (abs(doubleArea(left)) >= abs(doubleArea(right))) left else right)
    }

    fun applyTo(part: Part) {
        require(closed && problem().isEmpty())
        val lo = Vec(path.minOf { it.x },path.minOf { it.y })
        val hi = Vec(path.maxOf { it.x },path.maxOf { it.y })
        part.l = (hi.x-lo.x).roundToInt().coerceAtLeast(2)
        part.w = (hi.y-lo.y).roundToInt().coerceAtLeast(2)
        part.h = height
        part.angle = angle
        part.points = path.mapTo(mutableListOf()) { it-(lo+hi)/2 }
    }
}
