package fabrika

import java.util.Locale
import kotlin.math.*

data class Issue(val id: Int, val text: String, val critical: Boolean = true)

object Balance {
    private val original = Plan.sample(0)
    private val gunSupports = setOf(Kind.Маска, Kind.Башня, Kind.Днище, Kind.Рубка, Kind.Надстройка)

    fun volume(p: Part) = Shape.area(p) * p.h * (1 - p.slope / 100f)
    fun mass(p: Part): Float {
        val density = when (p.material) {
            1 -> .65f
            2 -> 1.35f
            else -> 1f
        }
        return volume(p) * p.armor * density / 1000
    }

    private fun steel(p: Part) = 1 + (mass(p) / 10).toInt() + (if (p.gun) p.bore / 40 else 0)

    fun cost(p: Part): Price {
        if (p.classic < 0) {
            val gear = when (p.k) {
                Kind.Звезда, Kind.Привод, Kind.Трансмиссия -> 1
                else -> 0
            }
            return Price(steel(p), gear, if (p.k == Kind.Мотор) 1 else 0)
        }
        val old = Price.old(p.classic)
        return old.copy(p = old.p + max(0, steel(p) - steel(original.parts[p.classic])))
    }

    fun total(parts: Iterable<Part>) = parts.fold(Price()) { sum, p -> sum + cost(p) }
    fun speed(d: Plan) = 300f * d.parts.filter { it.k == Kind.Мотор }.sumOf { it.cylinders } /
        (20 + d.parts.sumFloat(::mass))

    private inline fun List<Part>.sumFloat(fn: (Part) -> Float) = fold(0f) { a, p -> a + fn(p) }

    private fun compartmentHeight(d: Plan, p: Part): Int {
        if (p.k != Kind.Днище) return p.h
        return d.parts.filter { it.parent == p.id && it.k == Kind.Борт && it.profile.size >= 3 }
            .minOfOrNull { it.z + it.h - p.z } ?: p.h
    }

    private fun supported(p: Part, b: Part?, outlines: Map<Int, List<Vec>>): Boolean {
        if (b == null || p.z > b.z + b.h + 2 || p.z + p.h < b.z - 2) return false
        val top = outlines.getValue(p.id)
        if (p.k == Kind.Крыша && b.k == Kind.Борт && b.profile.size == 4) {
            for (i in 0..1) {
                val x = b.profile[i].x + (if (i == 0) 1 else -1)
                val y = -b.y.sign * (if (i == 0) b.rearInset else b.frontInset)
                if (Shape.contains(top, b.pos + Shape.rotate(Vec(x,y), b.angle))) return true
            }
            return false
        }
        return Shape.overlap(top, outlines.getValue(b.id))
    }

    fun stats(d: Plan): List<String> {
        val ps = d.parts
        val m = ps.sumFloat(::mass)
        val speed = speed(d)
        fun armor(k: Kind) = ps.filter { it.k == k || it.k == Kind.Днище }.sumOf { it.armor * (100 + it.slope) / 10 }
        val guns = ps.filter { it.gun }
        val view = 20 + 10 * ps.count { it.k == Kind.Прибор || it.k == Kind.Башенка }
        val free = ps.filter { it.k == Kind.Днище || it.k == Kind.Башня || it.k == Kind.Рубка }
            .sumFloat { volume(it) * compartmentHeight(d,it) / it.h } -
            ps.filter { it.inside }.sumFloat(::volume) - guns.sumFloat { it.width * it.h * it.bore / 10 }
        return listOf(
            "МАССА %.1f  СКОРОСТЬ %.1f".format(Locale.ROOT, m, speed),
            "МАНЕВР %.1f  ХОД %.0f".format(Locale.ROOT, speed * 100 / (m + 10), speed * (5 + ps.count { it.k == Kind.Бак })),
            "ЛОБ ${armor(Kind.Лоб)} БОРТ ${armor(Kind.Борт)} ТЫЛ ${armor(Kind.Корма)}",
            "ОГОНЬ ${guns.sumOf { it.bore * it.l / 40 }} ТЕМП ${guns.sumOf { 900 / it.bore }}",
            "ОБЗОР $view ЭНЕРГИЯ ${ps.size + guns.sumOf { it.bore / 10 }}",
            "СВОБОДНО %.0f".format(Locale.ROOT, free),
            total(ps).toString()
        )
    }

    fun check(d: Plan): List<Issue> = buildList {
        val ps = d.parts
        val outlines = ps.associate { it.id to Shape.top(it) }
        for (k in listOf(Kind.Днище, Kind.Мотор, Kind.Ствол)) {
            if (ps.none { it.k == k }) add(Issue(0, "НУЖЕН УЗЕЛ " + k.name.uppercase()))
        }
        if (ps.none { it.k == Kind.Лента && it.y < 0 }) add(Issue(0,"НЕТ ЛЕВОЙ ЛЕНТЫ"))
        if (ps.none { it.k == Kind.Лента && it.y > 0 }) add(Issue(0,"НЕТ ПРАВОЙ ЛЕНТЫ"))
        val ready = mutableSetOf<Int>()
        do {
            val added = ps.count { it.dependencies().all(ready::contains) && ready.add(it.id) }
        } while (added > 0)
        for (p in ps) {
            fun issue(s: String, critical: Boolean = true) { add(Issue(p.id,s,critical)) }
            if (p.id !in ready) issue("НЕТ КРЕПЛЕНИЯ ИЛИ ЦИКЛ")
            val b = d.find(p.parent)
            val top = outlines.getValue(p.id)
            if (p.k == Kind.Подвеска && ps.none {
                it.k == Kind.Днище && abs(it.y-p.y) <= it.w/2+p.w/2+3 && abs(it.x-p.x) < (it.l+p.l)/2
            }) issue("ПОДВЕСКА ВНЕ КОРПУСА")
            if (p.wheel && b?.k != Kind.Подвеска) issue("НУЖНА ПОДВЕСКА")
            if (p.k != Kind.Днище && p.k != Kind.Подвеска && !supported(p,b,outlines)) issue("НЕТ ОПОРЫ")
            if (p.gun && b != null) {
                if (b.k !in gunSupports) issue("НЕ ПОДХОДИТ КРЕПЛЕНИЕ")
                if (p.width + 3 > b.width || p.bore / 12 > b.h) issue("РАСШИРЬ ОПОРУ ИЛИ УМЕНЬШИ КАЛИБР")
            }
            if (p.inside && b != null && (p.z+p.h > b.z+compartmentHeight(d,b) ||
                top.any { !Shape.contains(outlines.getValue(b.id),it) })) issue("ВНЕ ОТСЕКА")
            if (p.k == Kind.Лента && p.classic < 0 && p.mounts.count { d.find(it)?.wheel == true } < 2)
                issue("НУЖНЫ ДВА КОЛЕСА")
            for (q in ps) {
                if (q.id < p.id && p.layer == q.layer && q.z < p.z+p.h && p.z < q.z+q.h &&
                    Shape.overlap(top,outlines.getValue(q.id))) issue("ПЕРЕСЕЧЕНИЕ С " + q.id)
            }
            if (p.k == Kind.Люк && ps.any {
                it.z >= p.z+p.h && Shape.contains(outlines.getValue(it.id),p.pos)
            }) issue("ЛЮК ПЕРЕКРЫТ",false)
        }
        if (ps.sumFloat(::mass) > 200) add(Issue(0,"НИЗКАЯ ПОДВИЖНОСТЬ",false))
    }
}
