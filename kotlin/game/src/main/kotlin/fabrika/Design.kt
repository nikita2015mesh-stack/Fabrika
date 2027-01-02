package fabrika

import com.badlogic.gdx.Input
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.math.Vector2
import kotlin.math.*

internal fun Studio.line(a:Vec,b:Vec,c:Color,width:Int=3) = g.segment(a,b,c,width)
private fun Studio.grid(n:Float) = if(snap) (n/2).roundToInt()*2 else n.roundToInt()
private fun Studio.origin(side:Boolean)=Vec(440+pan.x,(if(side) 505 else 235)+pan.y)
private fun Studio.projection(p:Part,side:Boolean)=if(side) Shape.side(p) else Shape.top(p)
private fun Studio.visible()=doc.parts.filter { p ->
    (screen!="production" || p.id in doc.paid || p.id==selected) && when(mode) {
        1 -> p.inside || p.k==Kind.Днище || p.id==selected
        2 -> p.id==selected || p.parent==selected || pick?.parent==p.id
        else -> true
    }
}.sortedBy { it.layer }

internal fun Studio.planView() {
    g.box(22,112,840,416,slate)
    for (side in listOf(false,true)) {
        val o=origin(side)
        for(p in visible()) {
            val path=projection(p,side).map { o+it*(scale*2.7f) }
            val color=when(p.id) { selected -> gold; in doc.paid -> mint; else -> steel }
            for(i in path.indices) line(path[i],path[(i+1)%path.size],color,if(p.id==selected) 4 else 2)
        }
    }
    g.text("СВЕРХУ",90,135,12,mint)
    g.text("СБОКУ",90,358,12,mint)
}

internal fun Studio.orbit(p:Vector2) {
    val a=yaw
    val b=pitch
    motion={ yaw=a+(it.x-p.x)*.012f; pitch=(b+(it.y-p.y)*.009f).coerceIn(-1.5f,1.5f) }
}

private fun Studio.axes(p:Part):List<Vec> {
    fun project(x:Float,y:Float,z:Float)=Vec((x*cos(yaw)-y*sin(yaw))*810/256,
        ((x*sin(yaw)+y*cos(yaw))*sin(pitch)-z*cos(pitch))*420/144)
    val o=Vec(435+pan.x,320+pan.y)+project(p.x.toFloat(),p.y.toFloat(),p.z+p.h/2f-22)*scale*1.42f
    return listOf(o)+listOf(project(1f,0f,0f),project(0f,1f,0f),project(0f,0f,1f)).map { o+it*(88f/max(.001f,it.length())) }
}

private fun Studio.handles(p:Part) {
    val pts=axes(p)
    val o=pts[0]
    if(transform==1) {
        fun ring(i:Int)=o+Vec(cos(i*.098175f),sin(i*.098175f))*85
        for(i in 0..63) line(ring(i),ring(i+1),gold)
    } else for(i in 1..3) {
        val color=listOf(Color.SALMON,mint,Color.SKY)[i-1]
        line(o,pts[i],color,4)
        g.box(pts[i].x.toInt()-9,pts[i].y.toInt()-9,18,18,color)
    }
    listOf("ОСИ","УГОЛ","РАЗМЕР").forEachIndexed { i,s ->
        g.btn(24,136+69*i,112,63,if(i==transform) "[$s]" else s) { transform=i }
    }
}

private fun Studio.handleDown(p:Part,start:Vec):Boolean {
    val pts=axes(p)
    val o=pts.first()
    val axis=(1..3).minBy { (pts[it]-start).length() }
    val delta=pts[axis]-o
    val name=when(transform) {
        0 -> listOf("X","Y","ВЫСОТА ОСИ")[axis-1]
        1 -> "УГОЛ"
        else -> listOf("ДЛИНА","ШИРИНА","ВЫСОТА")[axis-1]
    }
    val f=fields(p).first { it.label==name }
    if(transform==1) {
        if(abs((start-o).length()-85)>22) return false
        motion={ v ->
            val angle=atan2(v.y-o.y,v.x-o.x)-atan2(start.y-o.y,start.x-o.x)
            setField(f,(f.value+(angle*57.29578f).roundToInt()+900)%360-180)
        }
    } else {
        if((pts[axis]-start).length()>28) return false
        motion={ v -> setField(f,f.value+grid(((v.x-start.x)*delta.x+(v.y-start.y)*delta.y)/(88*scale*4))) }
    }
    return true
}

internal fun Studio.down(p:Vector2,button:Int) {
    when(screen) {
        "garage","assembly" -> return hall.down(this,p)
        "hull" -> return hullDown(p)
        "turret" -> return turret.down(this,p)
        "sketch" -> return sketchDown(p)
        "bench" -> return benchDown(p)
        "production","design","release","test" -> Unit
        else -> return
    }
    if(button==Input.Buttons.RIGHT) {
        val base=pan.cpy()
        motion={ pan.set(base).add(it).sub(p) }
        return
    }
    val start=Vec(p.x,p.y)
    if(screen=="design" && panel && pick!=null && p.x>=875 && p.y in 330f..380f) {
        val f=fields(pick!!)[property]
        motion={ setField(f,f.lo+((f.hi-f.lo)*(it.x-880)/290).roundToInt()) }
        drag(p)
        return
    }
    if(solid || screen=="release" || screen=="test") {
        if(screen=="design" && pick!=null && handleDown(pick!!,start)) return
        orbit(p)
        finish={ if(it.dst(p)<8 && screen in listOf("design","production")) {
            val id=tankHit(p.x.toInt(),p.y.toInt())
            if (id>0) select(id)
        } }
    } else {
        val side=p.y>345
        val point=(start-origin(side))/(scale*2.7f)
        val part=visible().lastOrNull { Shape.contains(projection(it,side),point) } ?: return
        select(part.id)
        if(screen=="design") motion={ v ->
            val dx=grid((v.x-p.x)/(scale*2.7f))
            val dy=grid((v.y-p.y)/(scale*2.7f))
            val targetZ=max(0,part.z-dy)
            edit { d,q ->
                if(q!=null) {
                    val mx=part.x+dx-q.x
                    val my=if(side) 0 else part.y+dy-q.y
                    val mz=if(side) targetZ-q.z else 0
                    d.parts.filter { it===q || group && q.group!=0 && it.group==q.group }.forEach {
                        it.x+=mx; it.y+=my; it.z+=mz
                    }
                }
            }
        }
    }
}

internal fun Studio.design() {
    val p=pick
    if(solid) {
        g.tank(doc,30+pan.x.toInt(),110+pan.y.toInt(),810,420,yaw,pitch,selected=selected,zoom=scale,mode=mode)
        if(p!=null) handles(p)
    } else planView()
    g.btn(20,46,260,58,doc.name) { ask("ИМЯ",doc.name) { s -> edit { d,_ -> d.name=s.uppercase().take(16) } } }
    g.btn(280,46,190,58,listOf("СНАРУЖИ","РАЗРЕЗ","УЗЕЛ","РАЗНЕСТИ")[mode]) { mode=(mode+1)%4 }
    val issues=Balance.check(doc)
    val problem=issues.firstOrNull { it.id==selected } ?: issues.firstOrNull()
    g.btn(470,46,400,58,note.ifEmpty { problem?.text ?: "ПРОВЕРКА OK" }) { list("issues") }
    g.btn(875,46,300,58,if(panel) "СКРЫТЬ СВОЙСТВА" else "СВОЙСТВА") { panel=!panel }
    if(panel && p!=null) properties(p)
    fun tool(i:Int,s:String,active:Boolean=false,action:()->Unit) {
        g.btn(20+i*145,540,145,54,s,action)
        if(active) g.box(22+i*145,588,138,3,gold)
    }
    tool(0,"ЕЩЕ ${tools+1}/3") { tools=(tools+1)%3 }
    when(tools) {
        0 -> {
            tool(1,"УЗЛЫ") { list("parts") }
            tool(2,if(solid) "ЧЕРТЕЖ" else "В 3D") { solid=!solid }
            tool(3,"СИММЕТРИЯ",symmetry) { symmetry=!symmetry }
            tool(4,"ГРУППА",group) { group=!group }
            if(p!=null) {
                if(p.k==Kind.Днище || p.k==Kind.Башня || p.k==Kind.Рубка) tool(5,"КОНТУР") { beginSketch(p.k,true) }
                else for(i in 5..6) tool(i,if(i==5) "КОПИЯ" else "ЗЕРКАЛО") { edit { d,q -> select(d.duplicate(q!!,i==6).id) } }
                tool(7,"УДАЛИТЬ") { delete() }
            }
        }
        1 -> if(p!=null) {
            tool(1,"КОНТУР") { beginSketch(p.k,true) }
            if(p.k!=Kind.Лента) tool(2,"ВЕРШИНЫ") {
                edit { _,q -> q!!.points=Shape.local(p).toMutableList() }
                panel=true
                property=fields(pick!!).size-2
            }
            tool(3,"ТОЧКА $vertex") { vertex=(vertex+1)%Shape.local(p).size }
            tool(4,"РЕБРО",edge) { edge=!edge }
            tool(5,"ВДОЛЬ") { repeatEdge(p) }
            tool(6,"СХЕМА +") { shop.scheme=p.paint.copy(); g.save(); note="СХЕМА СОХРАНЕНА" }
            tool(7,"ОКРАСИТЬ") { edit { _,q -> q!!.paint=shop.scheme.copy() } }
        }
        2 -> {
            tool(1,"ЦЕНТР") { center() }
            tool(2,"ОТМЕНА") { undo(-1) }
            tool(3,"ПОВТОР") { undo(1) }
            if(draft==null) tool(4,"ДУБЛЬ") { shop.add(doc.copy().apply { name=name.take(13)+" II" }); open(shop.index) }
            tool(5,"СМЕТА") { screen="estimate" }
            tool(6,"СЕТКА",snap) { snap=!snap }
        }
    }
    families.forEachIndexed { i,s -> g.btn(20+i*193,598,193,54,s) {
        category=i
        if (i==3) beginSketch(Kind.Башня) else list("add")
    } }
    if(draft==null) {
        g.btn(20,656,270,58,"< ЦЕХ") { screen="garage" }
        g.btn(290,656,345,58,"СМЕТА "+Balance.total(doc.parts)) { screen="estimate" }
        g.btn(635,656,250,58,"ПРОВЕРИТЬ") { list("issues") }
        g.btn(885,656,293,58,"СБОРКА") { solid=true; mode=0; screen="production"; nextPart() }
    } else {
        g.btn(20,656,345,58,"СБРОСИТЬ") { cancel() }
        g.btn(370,656,455,58,"СМЕТА "+Balance.total(doc.parts)) { screen="estimate" }
        g.btn(830,656,348,58,"ПРИМЕНИТЬ") { applyChanges() }
    }
}
