package fabrika

import kotlin.math.*

internal class Field(val label:String,val value:Int,val lo:Int,val hi:Int,val set:(Part,Int)->Unit)

internal fun Studio.fields(p:Part) = buildList {
    fun field(label:String,value:Int,lo:Int,hi:Int,set:(Part,Int)->Unit) {
        add(Field(label,value,lo,hi,set))
    }
    if (p.k==Kind.Мотор) field("ЦИЛИНДРЫ",p.cylinders,2,4) { q,v -> q.cylinders=v }
    if (p.gun) field("КАЛИБР ММ",p.bore,20,200) { q,v -> q.bore=v }
    field("X",p.x,-300,300) { q,v -> q.x=v }
    field("Y",p.y,-300,300) { q,v -> q.y=v }
    field("ВЫСОТА ОСИ",p.z,0,180) { q,v -> q.z=v }
    field("ДЛИНА",p.l,1,240) { q,v ->
        q.profile.replaceAll { Vec(it.x*v/q.l,it.y) }
        q.points.replaceAll { Vec(it.x*v/q.l,it.y) }
        q.l=v
        if (q.wheel) q.h=v
    }
    field("ШИРИНА",p.w,1,150) { q,v ->
        q.points.replaceAll { Vec(it.x,it.y*v/q.w) }
        q.w=v
    }
    field("ВЫСОТА",p.h,1,100) { q,v ->
        q.profile.replaceAll { Vec(it.x,it.y*v/q.h) }
        q.h=v
    }
    field("УГОЛ",p.angle,-180,180) { q,v -> q.angle=v }
    field("СКОС",p.slope,0,45) { q,v -> q.slope=v }
    field("БРОНЯ",p.armor,1,12) { q,v -> q.armor=v }
    field("МАТЕРИАЛ",p.material,0,2) { q,v -> q.material=v }
    field("СЛОЙ",p.layer,0,100) { q,v -> q.layer=v }
    field("ОПОРА",p.parent,0,doc.next-1) { q,v -> q.parent=v }
    field("ГРУППА",p.group,0,999) { q,v -> q.group=v }
    if (p.k==Kind.Башня) field("СЕКТОР",p.sector,0,360) { q,v -> q.sector=v }
    field("ПРОФИЛЬ",p.style,0,4) { q,v -> q.style=v }
    field("ЦВЕТ",p.paint.color,0,7) { q,v -> q.paint.color=v }
    field("КАМУФЛЯЖ",p.paint.pattern,0,3) { q,v -> q.paint.pattern=v }
    field("МАСШТАБ",p.paint.scale,2,30) { q,v -> q.paint.scale=v }
    field("ПОВОРОТ УЗОРА",p.paint.angle,0,180) { q,v -> q.paint.angle=v }
    field("ИЗНОС",p.paint.wear,0,10) { q,v -> q.paint.wear=v }
    field("НОМЕР",p.number,0,999) { q,v -> q.number=v }
    field("ШАГ РЯДА",spacing,1,80) { _,v -> spacing=v }
    field("РЕБРО / ТОЧКА",vertex,0,max(0,Shape.local(doc.find(p.parent)?:p).size-1)) { _,v -> vertex=v }
    if (p.points.size>=3) {
        val i=vertex%p.points.size
        for (x in listOf(true,false)) field(if(x) "ТОЧКА X" else "ТОЧКА Y",
            (if(x) p.points[i].x else p.points[i].y).toInt(),-150,150) { q,v ->
            val t=q.points[i]
            val delta=if(x) Vec(v-t.x,0) else Vec(0,v-t.y)
            q.points[i]=t+delta
            if (edge) q.points[(i+1)%q.points.size]+=delta
            if (symmetry) q.points.replaceAll { if (it==Vec(t.x,-t.y)) it+Vec(delta.x,-delta.y) else it }
        }
    }
}

internal fun Studio.setField(f:Field,n:Int) {
    val v=n.coerceIn(f.lo,f.hi)
    edit { d,p ->
        if (p==null) return@edit
        val old=p.copy()
        f.set(p,v)
        if (group && p.group!=0) for (other in d.parts) if (other!==p && other.group==p.group) {
            if (f.label in listOf("ЦВЕТ","ДЛИНА","ШИРИНА","ВЫСОТА")) f.set(other,v)
            other.x+=p.x-old.x
            other.y+=p.y-old.y
            other.z+=p.z-old.z
        }
    }
}

internal fun Studio.properties(p:Part) {
    val fs=fields(p)
    property=property.coerceIn(fs.indices)
    val f=fs[property]
    g.btn(877,115,300,58,p.name+" #"+p.id) { list("parts") }
    g.btn(877,177,64,58,"<") { property=(property+fs.size-1)%fs.size }
    g.btn(941,177,172,58,f.label) { list("fields") }
    g.btn(1113,177,64,58,">") { property=(property+1)%fs.size }
    g.btn(877,239,74,58,"-") { setField(f,f.value-1) }
    g.btn(951,239,152,58,f.value.toString()) { ask(f.label,f.value.toString()) { it.toIntOrNull()?.let { n -> setField(f,n) } } }
    g.btn(1103,239,74,58,"+") { setField(f,f.value+1) }
    g.text("${f.lo} ... ${f.hi}",1027,319,13,mint)
    g.box(880,349,290,15,steel)
    g.box(880,349,(290*(f.value-f.lo)/max(1,f.hi-f.lo)).coerceIn(0,290),15,gold)
    g.text("${p.l} X ${p.width} X ${p.h}",1027,393)
    g.text("МАССА "+(Balance.mass(p)*10).roundToInt()/10f,1027,426,14,mint)
    g.text(Balance.cost(p).toString(),1027,457,14,gold)
    g.btn(877,476,300,54,"СРАВНИТЬ") { screen="estimate" }
}

internal fun Studio.addPart(k:Kind,fit:((Part)->Unit)?=null) {
    edit { d,base ->
        var b=base ?: d.parts.firstOrNull { it.k==Kind.Днище }
        val gun=k==Kind.Ствол || k==Kind.Спарка
        val inside=k in Kind.Мотор..Kind.Прибор
        if (inside && b?.k==Kind.Крыша) {
            val wall=d.find(b.parent)
            if (wall?.k==Kind.Борт && wall.profile.size==4) b=d.find(wall.parent)
        }
        if (k==Kind.Днище || k==Kind.Подвеска) b=null
        val x=(b?.x?:0)+if(gun) (b?.l?:0)/2+12 else 0
        val y=b?.y?:0
        var z=b?.z?:0
        if (b!=null && (!inside || b.k==Kind.Днище && d.parts.any { it.parent==b.id && it.k==Kind.Борт && it.profile.size==4 }))
            z+=if(gun) b.h/2 else b.h
        val p=d.add(k,x,y,z,if(gun) 44 else 12,if(gun) 2 else 10,6,b?.id?:0,(b?.layer?:-1)+1)
        when {
            k==Kind.Днище -> { p.l=104; p.w=54; p.h=18; p.z=6 }
            k==Kind.Башня || k==Kind.Рубка -> { p.l=36; p.w=32; p.h=14 }
            k==Kind.Лента -> {
                p.mounts.addAll(d.parts.filter { it.wheel && it.parent==p.parent }.map { it.id })
                p.l=(b?.l?:96)+6; p.w=14; p.h=14; p.z=0; p.layer=2
            }
            p.wheel -> {
                p.h=p.l; p.w=8; p.z=0
                d.parts.filter { it.k==Kind.Лента && it.parent==p.parent }.forEach { it.mounts.add(p.id) }
            }
            k in special -> { p.l=24; p.w=14; p.h=8 }
        }
        fit?.invoke(p)
        if (symmetry && y!=0 && k !in listOf(Kind.Днище,Kind.Башня,Kind.Рубка)) d.duplicate(p,true)
        select(p.id)
    }
    screen="design"
    panel=false
}

internal fun Studio.repeatEdge(p:Part) {
    val b=doc.find(p.parent) ?: run { note="ВЫБЕРИ ОПОРУ"; return }
    val path=Shape.top(b)
    val a=path[vertex%path.size]
    val delta=path[(vertex+1)%path.size]-a
    edit { d,q ->
        if(q!=null) for(j in 0..63) {
            if(j*spacing>=delta.length()) break
            val copy=if(j==0) q else d.duplicate(q,false)
            val pos=a+delta*(j*spacing/delta.length())
            copy.x=pos.x.toInt(); copy.y=pos.y.toInt(); copy.group=q.id
            copy.angle=Math.toDegrees(atan2(delta.y,delta.x).toDouble()).toInt()
        }
    }
}
