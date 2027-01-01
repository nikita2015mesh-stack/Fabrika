package fabrika

import kotlin.math.*

object Templates {
    private val tau = (2 * PI).toFloat()
    private fun radial(n: Int, radius: (Int) -> Float = { 1f }) = List(n) { i ->
        val a = tau * i / n - tau / 4
        Vec(cos(a),sin(a)) * radius(i)
    }

    private fun rounded(r: Float, tail: Boolean): List<Vec> = buildList {
        for (i in 0..3) {
            val center = Vec(if (i < 2) 1-r else r, if (i == 1 || i == 2) 1-r else r)
            for (j in 0..5) {
                val a = (i-1+j/5f) * tau / 4
                add(center + Vec(cos(a),sin(a)) * r)
            }
            if (tail && i == 1) addAll(listOf(Vec(.52f,1),Vec(.22f,1.35f),Vec(.31f,1)))
        }
    }

    private fun low(path: List<Vec>) = Vec(path.minOf { it.x }, path.minOf { it.y })
    private fun high(path: List<Vec>) = Vec(path.maxOf { it.x }, path.maxOf { it.y })

    val all: List<Pair<String, List<Vec>>> = buildList {
        fun shape(name: String, path: List<Vec>) {
            val lo = low(path)
            val span = high(path)-lo
            add(name to path.map { Vec((it.x-lo.x)/span.x,(it.y-lo.y)/span.y) })
        }
        shape("ПРЯМОУГОЛЬНИК",listOf(Vec(0,0),Vec(1,0),Vec(1,1),Vec(0,1)))
        shape("СКРУГЛЕНИЕ",rounded(.2f,false))
        shape("ОВАЛ",radial(40))
        shape("ТРЕУГОЛЬНИК",radial(3))
        shape("ПРЯМОЙ УГОЛ",listOf(Vec(0,0),Vec(1,1),Vec(0,1)))
        shape("РОМБ",radial(4))
        shape("ПЯТИУГОЛЬНИК",radial(5))
        shape("ШЕСТИУГОЛЬНИК",radial(6))
        shape("ТРАПЕЦИЯ",listOf(Vec(2,0),Vec(8,0),Vec(10,6),Vec(0,6)))
        shape("МОЛНИЯ",listOf(Vec(4,0),Vec(1,0),Vec(0,6),Vec(2,6),Vec(1,10),Vec(6,4),Vec(3,4)))
        var arrow = listOf(Vec(0,3),Vec(5,3),Vec(5,0),Vec(10,5),Vec(5,10),Vec(5,7),Vec(0,7))
        for (name in listOf("ВПРАВО","ВНИЗ","ВЛЕВО","ВВЕРХ")) {
            shape(name,arrow)
            arrow = arrow.map { Vec(-it.y,it.x) }
        }
        for (n in 4..6) shape("ЗВЕЗДА $n",radial(n*2) {
            if (it % 2 == 0) 1f else if (n == 4) .32f else .48f
        })
        shape("ВЫНОСКА",rounded(.08f,true))
        shape("ДИАЛОГ",rounded(.29f,true))
        shape("РЕЧЬ",radial(32).toMutableList().apply { add(19, Vec(-.85f,1.55f)) })
        shape("СЕРДЦЕ",List(40) { i ->
            val a = i*tau/40
            val s = sin(a)
            Vec(16*s*s*s,-13*cos(a)+5*cos(2*a)+2*cos(3*a)+cos(4*a))
        })
        shape("ОБЛАКО",radial(48) { 1+.09f*cos(it*tau/6) })
        shape("ЛИНИЯ",listOf(Vec(0,1),Vec(.45f,0),Vec(1,.75f)))
        val wave = List(21) { Vec(it,sin(it*tau/20)) }
        shape("ВОЛНА",wave + wave.asReversed().map { it + Vec(0,.32f) })
    }

    fun stamp(index: Int, anchor: Vec, end: Vec): List<Vec> {
        var lo = Vec(min(anchor.x,end.x),min(anchor.y,end.y))
        var size = Vec(abs(anchor.x-end.x),abs(anchor.y-end.y))
        if (size.length() < 22) {
            size = Vec(280,280)
            lo = Vec((anchor.x-140).coerceIn(44f,796f),(anchor.y-140).coerceIn(150f,294f))
        }
        val points = all[index].second.map { lo + it*size }
        return points + points.first()
    }

    fun placeVertex(path: MutableList<Vec>, point: Vec): Pair<Boolean,String> {
        if (path.isNotEmpty() && (path.first()-point).length() <= 32)
            return if (path.size >= 3) true to "" else false to "НУЖНО МИНИМУМ ТРИ ТОЧКИ"
        if (path.isEmpty() || (path.last()-point).length() > 12) path.add(point)
        return false to ""
    }

    private fun dot(a: Vec, b: Vec) = a.x*b.x+a.y*b.y

    fun simplifyLoop(path: List<Vec>): List<Vec> {
        val v = path.toMutableList()
        while (v.size > 3) {
            var best = Float.MAX_VALUE
            var removeAt = 0
            for (i in v.indices) {
                val a = v[(i+v.size-1)%v.size]
                val b = v[(i+1)%v.size]-a
                val t = (dot(v[i]-a,b)/max(1f,dot(b,b))).coerceIn(0f,1f)
                val diff = v[i]-(a+b*t)
                val dist = dot(diff,diff)
                if (dist < best) {
                    best = dist
                    removeAt = i
                }
            }
            if (best > 25 && v.size <= 48) break
            v.removeAt(removeAt)
        }
        return v
    }

    fun handDrawn(k: Kind) = when (k) {
        Kind.Днище, Kind.Башня, Kind.Рубка, Kind.Лента, Kind.Модуль, Kind.Пулемет, Kind.Ракетница -> true
        else -> false
    }

    fun fit(p: Part, path: List<Vec>, redraw: Boolean = false): String {
        if (path.size < 3) return "НУЖНО МИНИМУМ ТРИ ТОЧКИ"
        val lo = low(path)
        val hi = high(path)
        val span = hi-lo
        var area = 0f
        for (i in path.indices) area += Shape.cross(path[i], path[(i+1)%path.size])
        if (span.x < 65 || span.y < 36 || abs(area) < 2500) return "НАРИСУЙ ФИГУРУ КРУПНЕЕ"
        if (Shape.bad(path).first >= 0) return "ЛИНИЯ ПЕРЕСЕКАЕТ СЕБЯ"
        val belt = p.k == Kind.Лента
        if (!belt && (!redraw || handDrawn(p.k))) {
            val bounds = when (p.k) {
                Kind.Днище -> Vec(104,54)
                Kind.Башня, Kind.Рубка -> Vec(36,32)
                else -> Vec(24,14)
            }
            val scale = min(bounds.x/span.x, bounds.y/span.y)
            p.l = max(2,round(span.x*scale).toInt())
            p.w = max(2,round(span.y*scale).toInt())
        }
        val scale = Vec(p.l/span.x,(if (belt) p.h.toFloat() else p.width)/span.y)
        val center = (lo+hi)*.5f
        val shape = path.mapTo(mutableListOf()) { (it-center)*scale }
        if (belt) p.profile = shape else p.points = shape
        return ""
    }
}
