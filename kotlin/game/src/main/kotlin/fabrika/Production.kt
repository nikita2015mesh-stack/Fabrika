package fabrika

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.math.Vector2
import kotlin.math.*

internal fun Studio.production(dt:Float) {
    val build=screen=="production"
    val p=pick
    val moving=screen=="test"
    if(!solid && build) planView() else {
        if(moving) {
            g.box(22,457,840,60,slate)
            for(i in 0..15) g.box(22+((i*55+time*Balance.speed(doc)*30)%825).toInt(),466,20,7,steel)
        }
        g.tank(doc,30+pan.x.toInt(),110+pan.y.toInt()+if(moving) (sin(time*10)*3).toInt() else 0,
            810,420,yaw,pitch,selected=if(build) selected else 0,zoom=scale,build=build)
    }
    if(!build) {
        g.text((if(moving) "ИСПЫТАНИЯ / " else "ВЫПУЩЕН / ")+doc.name,600,78,19,gold)
        Balance.stats(doc).forEachIndexed { i,s -> g.text(s,1025,135+i*52,min(14,290/max(1,s.length)),mint) }
        g.btn(30,632,370,66,"В ЦЕХ") { screen="garage" }
        g.btn(410,556,370,66,"АРЕНА") { g.arena() }
        g.btn(410,632,370,66,"ИСПЫТАТЬ") { screen="test"; time=0f }
        g.btn(790,632,380,66,"ПОВТОРИТЬ") { screen="production"; nextPart() }
        return
    }
    g.text("${doc.name}   /   ${doc.paid.size} ИЗ ${doc.parts.size}",600,80,18,gold)
    g.btn(875,125,300,65,"ОПЕРАЦИИ") { list("parts") }
    if(p!=null) {
        g.text(p.name,1025,219,14,mint)
        g.text(Balance.cost(p).toString(),1025,260,16,gold)
        when {
            p.id in doc.paid -> g.btn(875,305,300,70,"СНЯТЬ") { draft=doc.copy(); remove=p.id; applyChanges() }
            shop.ready(p) -> {
                g.btn(875,305,300,70,"ВЕРСТАК") { kit=Kit.pieces(p); held=-1; screen="bench" }
                g.text("ДЕТАЛИ ${doc.work[p.id]?:0}/${Kit.pieces(p).size}",1025,390,13,mint)
            }
            else -> g.text("СНАЧАЛА #"+p.dependencies().firstOrNull { it !in doc.paid },1025,335,15,Color.SALMON)
        }
        g.btn(875,495,300,60,"ДОСТУПНАЯ") { nextPart() }
    }
    if(doc.parts.any { it.id !in doc.paid }) {
        val cost=shop.remaining()
        g.btn(875,410,300,65,"АВТОСБОРКА") { screen="quote" }
        g.text("$cost",1025,483,12,gold)
    }
    g.text(note,600,595,14,Color.SALMON)
    g.btn(20,553,245,65,if(solid) "ЧЕРТЕЖ 2D" else "В 3D") { solid=!solid }
    g.btn(20,640,270,66,"ЧЕРТЕЖ") { screen="design" }
    g.btn(295,640,270,66,"ПРОВЕРКА") { list("issues") }
    g.btn(570,640,220,66,"ЦЕНТР") { center() }
    g.btn(795,640,380,66,"ВЫПУСТИТЬ") {
        if(shop.release(world)) { g.save(); hall.start(this) }
        else if(Balance.check(doc).any { it.critical }) list("issues")
        else note="СБОРКА НЕ ЗАВЕРШЕНА"
    }
}

private val Studio.done get()=doc.work[selected]?:0
private fun Studio.tray(slot:Int)=done+(slot+2*done+selected)%min(3,kit.size-done)
private fun Piece.socket()=Vector2(40f+x*15,133f+y*15)
internal fun Studio.benchDown(p:Vector2) {
    if(done>=kit.size) return
    fun place(v:Vector2) {
        if(held !in kit.indices || done>=kit.size) return
        val target=kit[done]
        if(kit[held].art!=target.art || kit[held].name!=target.name) {
            note="ВЫБЕРИ ДРУГУЮ ДЕТАЛЬ"; held=-1
        } else if(v.dst(target.socket())>48) note="СОВМЕСТИ ЦЕНТР С КРЕСТОМ"
        else { doc.work[selected]=done+1; held=-1; note=""; g.save() }
    }
    if(p.x in 800f..1175f && p.y in 142f..561f) {
        val slot=(p.y.toInt()-142)/140
        if(slot>=kit.size-done) return
        held=tray(slot)
        note=""
        finish={ if(it.x<790) place(it) }
    } else if(p.x<790) place(p)
}

private fun Studio.piece(item:Piece,v:Vector2,s:Int,ghost:Boolean=false) {
    val dark=Color.valueOf("0C1721")
    val rust=Color.valueOf("D97539")
    fun rect(x:Int,y:Int,w:Int,h:Int,c:Color) {
        g.box(v.x.toInt()+x*s,v.y.toInt()+y*s,w*s,h*s,if(ghost) c.cpy().lerp(gold,.6f) else c)
    }
    fun plate(w:Int,h:Int,c:Color=steel) {
        rect(-w,-h,2*w,2*h,dark)
        rect(1-w,1-h,2*w-2,2*h-2,c)
        rect(1-w,1-h,2*w-2,1,mint)
    }
    fun disc(r:Int,c:Color) {
        for(y in -r..r) {
            val x=sqrt((r*r-y*y).toDouble()).toInt()
            rect(-x,y,2*x+1,1,c)
        }
    }
    when(item.art) {
        "wheel","rim","gear","roller" -> { disc(6,dark); disc(5,steel); disc(4,if(item.art=="rim") dark else mint); disc(2,rust) }
        "hub" -> { disc(3,dark); disc(2,rust); disc(1,gold) }
        "pin" -> { disc(1,gold); rect(0,0,1,1,dark) }
        "rail" -> plate(18,2)
        "shaft" -> plate(19,2,rust)
        "wall" -> plate(3,8)
        "panel" -> plate(15,8,Color.OLIVE)
        "block" -> {
            plate(18,10)
            val n=if(pick?.k==Kind.Мотор) pick!!.cylinders else 4
            repeat(n) { rect(-4*(n-1)+8*it-3,-8,6,15,dark) }
        }
        "rod" -> plate(2,6)
        "piston" -> plate(3,3)
        "spring" -> for(y in -5..5 step 2) rect(-3,y,6,1,rust)
        "joint" -> plate(2,3)
        "link" -> plate(3,2)
        "crew" -> { rect(-2,-2,4,5,rust); rect(-2,-5,4,3,gold); rect(-2,-6,4,2,steel) }
        else -> plate(5,3)
    }
}

internal fun Studio.bench() {
    val p=pick ?: return
    val n=done
    g.text("${p.name} / $n ИЗ ${kit.size}",395,85,18,gold)
    g.text("ДЕТАЛИ",985,85,18)
    g.box(20,126,750,450,slate)
    for(x in 40..765 step 15) for(y in 133..575 step 15) g.box(x,y,2,2,steel)
    for(i in 0 until n) piece(kit[i],kit[i].socket(),15)
    if(n<kit.size) {
        val t=kit[n].socket()
        piece(kit[n],t,15,true)
        g.box(t.x.toInt()-20,t.y.toInt()-2,40,4,Color.WHITE)
        g.box(t.x.toInt()-2,t.y.toInt()-20,4,40,Color.WHITE)
        repeat(min(3,kit.size-n)) {
            val k=tray(it)
            val y=142+140*it
            g.box(800,y,375,132,if(k==held) mint else steel)
            g.box(804,y+4,367,124,slate)
            piece(kit[k],Vector2(986f,y+49f),4)
            g.text(kit[k].name,986,y+108,14,if(k==held) mint else Color.WHITE)
        }
        g.text("НА МЕСТО С КРЕСТОМ / "+kit[n].name,395,605,14,mint)
        if(held>=0) g.fingers.values.firstOrNull()?.let { piece(kit[held],it,8) }
    } else {
        g.text("УЗЕЛ ГОТОВ",986,225,19,mint)
        g.text(Balance.cost(p).toString(),986,275,17,gold)
        g.btn(800,330,375,85,"ЗАКРЕПИТЬ") {
            if(shop.fasten(world,p)) { screen="production"; nextPart(); g.save() } else note="МАЛО РЕСУРСОВ"
        }
    }
    g.text(note,980,605,12,Color.SALMON)
    val lore=if(n<kit.size) kit[if(held<0) n else held].description else PartLore.describe(p)
    g.text(lore.uppercase().replace('Ё','Е'),600,636,min(13,1140/max(1,lore.length)))
    g.btn(20,656,375,59,"< К МАШИНЕ") { screen="production" }
    if(n>0) g.btn(400,656,390,59,"СНЯТЬ ПОСЛЕДНЮЮ") { doc.work[selected]=n-1; held=-1; note=""; g.save() }
    g.btn(795,656,380,59,"В МИР") { screen="frontier" }
}
