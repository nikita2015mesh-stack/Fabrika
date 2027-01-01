package fabrika

import com.badlogic.gdx.math.Vector2
import kotlin.math.*

private val titles=listOf("ДНИЩЕ / СНИЗУ","БОРТА / СЛЕВА","ЛОБ / СПЕРЕДИ","КОРМА / СЗАДИ","КРЫША / СВЕРХУ")
private val center=Vec(340,348)
private val Studio.ratio get()=if(step in 2..3) 9 else 5
internal fun Studio.hullDown(p:Vector2) {
    if(p.x>670) return orbit(p)
    if(lesson>=0) return
    val path=hull.outline(step)
    val corner=path.indices.firstOrNull {
        (step !in 1..3 || it<2) && (center+path[it]*ratio-Vec(p.x,p.y)).length()<36
    } ?: return
    motion={ v -> hull=hull.moveCorner(step,corner,path[corner]+Vec(v.x-p.x,v.y-p.y)/ratio) }
}

internal fun Studio.hullScreen(dt:Float) {
    val demo=lesson>=0
    if(demo) lesson+=dt
    val shown=if(demo) hull.moveCorner(step,1,hull.outline(step)[1]+Vec(-10,-5)*sin(lesson*2)) else hull
    fun complete(d:Plan) {
        d.name="ПРОЕКТ "+(shop.plans.size+1)
        shop.add(d)
        open(shop.index)
        select(d.parts.lastOrNull()?.id?:0)
        panel=false
    }
    fun stage(n:Int) { step=n; yaw=if(n==3) 3.9f else .78f; pitch=.55f }
    if(step==0 && !demo) g.btn(20,54,252,58,"БЕЗ МАСТЕРА") { complete(Plan()) }
    g.text("${step+1}/5  "+titles[step],600,82,18,gold)
    g.btn(935,54,240,58,if(demo) "ЗАКРЫТЬ" else "? ПОМОЩЬ") { lesson=if(demo) -1f else 0f }
    g.box(20,130,640,440,slate)
    val pts=shown.outline(step).map { center+it*ratio }
    pts.forEachIndexed { i,v ->
        line(v,pts[(i+1)%4],mint,5)
        if(step !in 1..3 || i<2) g.box(v.x.toInt()-12,v.y.toInt()-12,24,24,gold)
    }
    g.tank(shown.build(step),675,185,500,304,yaw,pitch)
    g.text("${shown.l*2} X ${shown.w*2} X ${shown.h}",930,525,16,mint)
    g.text(listOf("ПОТЯНИ УГОЛ ДЛЯ НАСТРОЙКИ ДНИЩА","ДВИГАЙ ВЕРХНИЙ УГОЛ БОРТА","СДВИНЬ ВЕРХНИЙ УГОЛ ЛБА К ЦЕНТРУ","ИЗМЕНИ ШИРИНУ КОРМЫ","ПОТЯНИ ЗА КРАЙ ДЛЯ СВЕСА КРЫШИ")[step],600,605,15)
    if(demo) {
        g.btn(20,650,575,60,"ПОВТОРИТЬ") { lesson=0f }
        g.btn(600,650,575,60,"ПОПРОБОВАТЬ") { lesson=-1f }
        return
    }
    g.btn(20,650,275,60,"НАЗАД") { if(step==0) screen="garage" else stage(step-1) }
    g.btn(300,650,275,60,"ВАРИАНТ") { hull=hull.variant(step) }
    g.btn(580,650,275,60,"СБРОС ШАГА") { hull=hull.reset(step) }
    g.btn(860,650,315,60,if(step==4) "ГОТОВО" else "ДАЛЕЕ") { if(step==4) complete(hull.build(4)) else stage(step+1) }
}

internal fun Studio.beginSketch(k:Kind,edit:Boolean=false,row:Int=0) {
    kind=k; redraw=edit; side=row; stencil=-1
    stroke.clear()
    screen="sketch"
}
private val Studio.polyline get()=Templates.all.getOrNull(stencil)?.first=="ЛИНИЯ"
internal fun Studio.sketchDown(p:Vector2) {
    if(p.y !in 130f..590f) return
    fun point(v:Vector2)=Vec(v.x.coerceIn(44f,1150f),v.y.coerceIn(150f,574f))
    val start=point(p)
    if(!polyline) stroke.clear()
    fun trace(v:Vector2) {
        val pt=point(v)
        if(polyline) return
        if(stencil>=0) stroke=Templates.stamp(stencil,start,pt).toMutableList()
        else if(stroke.size<700 && (stroke.isEmpty() || (stroke.last()-pt).length()>6)) stroke.add(pt)
    }
    trace(p)
    motion=::trace
    finish=done@{ v ->
        trace(v)
        val path=if(polyline) {
            if(stroke.isEmpty() && (point(v)-start).length()>32) stroke.add(start)
            val (closed,msg)=Templates.placeVertex(stroke,point(v))
            note=msg
            if(!closed) return@done
            stroke.toList()
        } else {
            if(stroke.size<4 || (stroke.first()-stroke.last()).length()>42) {
                note="ВЕРНИСЬ В ЗЕЛЕНЫЙ КВАДРАТ"
                return@done
            }
            if(stencil<0) Templates.simplifyLoop(stroke.dropLast(1)) else stroke.dropLast(1)
        }
        note=Templates.fit(Part(kind),path)
        if(note.isNotEmpty()) return@done
        when {
            redraw -> edit { _,q -> Templates.fit(q!!,path,true) }
            side!=0 -> edit { d,_ ->
                d.row(side,count)
                Templates.fit(d.parts.last(),path)
                select(d.parts.last().id)
            }
            else -> addPart(kind) { Templates.fit(it,path) }
        }
        screen="design"; solid=true; mode=0; center()
    }
}
internal fun Studio.sketch() {
    g.text(kind.name.uppercase()+(if(kind==Kind.Лента) " / СБОКУ" else " / СВЕРХУ"),600,83,20,gold)
    g.box(25,130,1150,464,slate)
    for(x in 40..1160 step 20) for(y in 140..580 step 20) g.box(x,y,2,2,steel)
    for(i in 1 until stroke.size) line(stroke[i-1],stroke[i],gold,5)
    stroke.firstOrNull()?.let { g.box(it.x.toInt()-11,it.y.toInt()-11,22,22,mint) }
    if(polyline) for(p in stroke) g.box(p.x.toInt()-5,p.y.toInt()-5,10,10,gold)
    g.text(note.ifEmpty { Templates.all.getOrNull(stencil)?.first ?: "ОБВЕДИ ФОРМУ И ВЕРНИСЬ В НАЧАЛО" },600,618,15,mint)
    g.btn(20,650,250,62,"ОТМЕНА") { screen="design" }
    if(polyline) g.btn(275,650,255,62,"ШАГ НАЗАД") { if(stroke.isNotEmpty()) stroke.removeAt(stroke.lastIndex) }
    g.btn(535,650,300,62,"ФИГУРЫ") { list("templates") }
    g.btn(840,650,335,62,"ОЧИСТИТЬ") { stroke.clear(); note="" }
}
