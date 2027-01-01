package fabrika

import com.badlogic.gdx.math.Vector2
import kotlin.math.*

internal class TurretEditor(private val original: Part? = null) {
    private enum class Tool { MOVE, BEVEL, SMOOTH, CUT }
    private var tool = Tool.MOVE
    private var start: Vec? = null
    private var error = ""
    private val undo = mutableListOf<TurretSketch>()
    private var sketch = original?.let { TurretSketch(Shape.local(it),true,it.h,it.angle) }
        ?.takeIf { it.problem().isEmpty() } ?: TurretSketch()
    private var dragging: TurretSketch? = null
    private val origin = Vec(340,330)
    private val units = max(2,ceil((sketch.path.maxOfOrNull { max(abs(it.x)/15,abs(it.y)/10) } ?: 0f)).toInt())
    private val gridScale = 20f/units
    private var cached: TurretSketch? = null
    private var preview = Plan()

    private fun change(next: TurretSketch) {
        error = next.problem()
        if (error.isNotEmpty() || next == sketch) return
        if (undo.size == 100) undo.removeAt(0)
        undo.add(sketch)
        sketch = next
        choose(Tool.MOVE)
    }

    private fun choose(next: Tool) {
        start = null
        tool = next
        error = if (!sketch.closed && next != Tool.MOVE) "СНАЧАЛА ЗАМКНИ КОНТУР" else ""
    }

    fun down(studio: Studio, p: Vector2) {
        if (p.x > 670) return studio.orbit(p)
        if (p.x !in 20f..660f || p.y !in 110f..550f) return
        fun snap(v: Vector2) = Vec(
            ((v.x-origin.x)/20).roundToInt().coerceIn(-15,15)*units,
            ((v.y-origin.y)/20).roundToInt().coerceIn(-10,10)*units
        )
        val path = sketch.path
        val point = snap(p)
        val cursor = Vec(p.x,p.y)
        fun distance(i: Int) = (origin+path[i]*gridScale-cursor).length()
        val i = path.indices.minByOrNull(::distance)?.takeIf { distance(it) < 14 }
        error = ""
        if (!sketch.closed) {
            if (i == 0 && path.size >= 3) change(sketch.copy(closed=true))
            else change(sketch.copy(path=path+point))
            return
        }
        if (tool == Tool.CUT) {
            val a = start
            if (a == null) start = point else {
                start = null
                val result = sketch.cut(a,point)
                if (result == null) error = "ЛИНИЯ ДОЛЖНА ПЕРЕСЕЧЬ КОНТУР ДВАЖДЫ"
                else change(result)
            }
            return
        }
        if (i == null) {
            error = "ВЫБЕРИ ВЕРШИНУ"
            return
        }
        if (tool != Tool.MOVE) {
            change(sketch.corner(i,tool == Tool.SMOOTH))
            return
        }
        val before = sketch
        fun moved(v: Vector2) = before.copy(path=path.toMutableList().also { it[i]=snap(v) })
        studio.motion = { v ->
            val next = moved(v)
            error = next.problem()
            dragging = next.takeIf { error.isEmpty() }
        }
        studio.finish = { v ->
            dragging = null
            if (v.dst(p) > 4) change(moved(v))
        }
    }

    fun draw(studio: Studio) = with(studio) {
        if (motion == null) dragging = null
        val s = dragging ?: sketch
        g.btn(20,49,248,53,"УЗЛЫ БАШНИ") { category=3; list("add") }
        g.text("БАШНЯ / ВИД СВЕРХУ",487,75,16,gold)
        g.btn(700,49,233,53,"ПРЯМОУГОЛЬНИК") {
            change(s.copy(path=listOf(Vec(-18,-16),Vec(18,-16),Vec(18,16),Vec(-18,16)),closed=true))
        }
        g.btn(940,49,240,53,"НОВЫЙ КОНТУР") { change(s.copy(path=emptyList(),closed=false)) }
        g.box(20,110,640,440,slate)
        g.box(40,330,601,1,steel)
        g.box(340,130,1,401,steel)
        for (x in 40..640 step 20) for (y in 130..530 step 20) g.box(x-1,y-1,3,3,steel)
        val points = s.path.map { origin+it*gridScale }
        for (i in 1 until points.size) line(points[i-1],points[i],mint,4)
        if (s.closed) line(points.last(),points.first(),mint,4)
        points.forEachIndexed { i,v ->
            val first = i==0 && !s.closed
            val r = if (first) 10 else 6
            g.box(v.x.toInt()-r,v.y.toInt()-r,2*r,2*r,if(first) mint else gold)
        }
        start?.let {
            val v = origin+it*gridScale
            g.box(v.x.toInt()-9,v.y.toInt()-9,18,18,gold)
        }
        if (s.closed) {
            if (cached != s) {
                preview = Plan()
                val part = original?.copy() ?: Part(Kind.Башня,id=1)
                s.applyTo(part)
                part.x=0; part.y=0; part.z=22-part.h/2
                part.paint.color=3
                preview.parts.add(part)
                cached=s
            }
            val part = preview.parts.single()
            g.tank(preview,675,110,500,280,yaw,pitch,zoom=85f/sqrt((part.l*part.l+part.w*part.w+part.h*part.h).toFloat()))
            g.text("${part.l} X ${part.w} X ${part.h}   /   ВЕДИ ДЛЯ ПОВОРОТА",925,405,12,mint)
        } else {
            g.text("ШАГ СЕТКИ  $units",925,205,16,gold)
            g.text("ТОЧЕК  ${points.size}",925,252,16,mint)
            g.btn(735,300,380,62,"ЗАМКНУТЬ КОНТУР") { change(s.copy(closed=true)) }
        }
        g.btn(680,434,85,54,"-") { change(s.copy(height=max(2,s.height-1))) }
        g.text("ВЫТЯНУТЬ  ${s.height}",925,460,15,gold)
        g.btn(1095,434,85,54,"+") { change(s.copy(height=min(60,s.height+1))) }
        g.btn(680,495,85,54,"-") { change(s.copy(angle=(s.angle+345)%360)) }
        g.text("УГОЛ  ${s.angle} ГРАД",925,521,15,gold)
        g.btn(1095,495,85,54,"+") { change(s.copy(angle=(s.angle+15)%360)) }
        val hint = when {
            !s.closed -> "СТАВЬ ТОЧКИ НА СЕТКЕ / НАЖМИ НА ПЕРВУЮ ДЛЯ ЗАМЫКАНИЯ"
            tool==Tool.CUT -> if(start==null) "РАЗРЕЗ / УКАЖИ ДВЕ ТОЧКИ ПРЯМОЙ" else "УКАЖИ ВТОРУЮ ТОЧКУ / ОСТАНЕТСЯ БОЛЬШАЯ ЧАСТЬ"
            tool==Tool.BEVEL -> "ФАСКА РЕБРА / НАЖМИ НА УГОЛ"
            tool==Tool.SMOOTH -> "СГЛАЖИВАНИЕ / НАЖМИ НА УГОЛ"
            else -> "ТЯНИ ВЕРШИНЫ ИЛИ ВЫБЕРИ ОПЕРАЦИЮ"
        }
        g.text(error.ifEmpty { hint },600,572,13,if(error.isEmpty()) mint else gold)
        fun operation(i: Int, label: String, action: Tool) {
            g.btn(20+i*232,596,232,54,if(tool==action && s.closed) "[$label]" else label) { choose(action) }
        }
        operation(0,"ВЕРШИНЫ",Tool.MOVE)
        operation(1,"ФАСКА",Tool.BEVEL)
        operation(2,"СГЛАЖИВАНИЕ",Tool.SMOOTH)
        operation(3,"РАЗРЕЗ",Tool.CUT)
        g.btn(948,596,232,54,"ЗЕРКАЛО") { change(s.copy(path=s.path.map { Vec(it.x,-it.y) })) }
        g.btn(20,655,350,58,"НАЗАД") { screen="design" }
        g.btn(375,655,370,58,"ШАГ НАЗАД") {
            if (start==null && undo.isNotEmpty()) sketch=undo.removeAt(undo.lastIndex)
            choose(Tool.MOVE)
        }
        g.btn(750,655,430,58,if(original==null) "СОЗДАТЬ БАШНЮ" else "ГОТОВО") {
            if (!s.closed) error="СНАЧАЛА ЗАМКНИ КОНТУР"
            else {
                if (original==null) addPart(Kind.Башня,s::applyTo)
                else edit { _,part -> s.applyTo(requireNotNull(part)) }
                screen="design"; solid=true; mode=0; center()
            }
        }
    }
}
