package fabrika

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Input
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.math.Vector2
import kotlin.math.*

internal class Studio(val g: FactoryGame) {
    val shop get() = g.shop
    val world get() = g.world
    var screen: String
        get() = g.screen
        set(value) { g.screen = value; page = 0; note = ""; cancelDrag() }
    val hall = TankHall()
    var page = 0
    var back = "design"
    var note = ""
    var selected = 0
    var draft: Plan? = null
    val doc get() = draft ?: shop.current
    val pick get() = doc.find(selected)
    var history = 0
    var remove = 0
    var mode = 0
    var solid = true
    var yaw = .72f
    var pitch = .4f
    var scale = 1f
    val pan = Vector2()
    var time = 0f
    var panel = true
    var symmetry = false
    var group = false
    var snap = true
    var edge = false
    var vertex = 0
    var spacing = 10
    var count = 7
    var property = 0
    var tools = 0
    var category = 0
    val families = listOf("ХОДОВАЯ","КОРПУС","ВНУТРИ","БАШНЯ","ОРУДИЕ","ДЕКОР")
    val special = setOf(Kind.Днище,Kind.Башня,Kind.Рубка,Kind.Модуль,Kind.Пулемет,Kind.Ракетница,Kind.Лента)
    val mint = Color.valueOf("81E7C3")
    val gold = Color.valueOf("FFCC63")
    val slate = Color.valueOf("172B39")
    val steel = Color.valueOf("658CA0")
    var held = -1
    var kit = emptyList<Piece>()
    var hull = Hull()
    var turret = TurretEditor()
    var step = 0
    var lesson = -1f
    var previewSource:Pair<Hull,Int>?=null
    var previewPlan=Plan()
    var stencil = -1
    var kind = Kind.Днище
    var redraw = false
    var side = 0
    var stroke = mutableListOf<Vec>()
    var transform = 0
    var motion: ((Vector2)->Unit)? = null
    var finish: ((Vector2)->Unit)? = null
    fun cancelDrag() { motion = null; finish = null }
    fun drag(p:Vector2) { motion?.invoke(p) }
    fun up(p:Vector2) { finish?.invoke(p); cancelDrag() }
    fun zoom(f:Float,delta:Vector2) {
        if (screen=="garage" || screen=="assembly") hall.zoom(f,delta)
        else if (screen in listOf("design","production","test","release")) {
            scale = (scale*f).coerceIn(.32f,5f)
            pan.add(delta)
        }
    }
    fun center() { scale = 1f; pan.setZero() }
    fun select(id:Int) { selected = id; property = 0; vertex = 0; note = "" }
    fun open(index:Int) {
        shop.open(index)
        draft = null
        select(doc.parts.firstOrNull()?.id ?: 0)
        this@Studio.screen = "design"
        solid = true
        center()
        tools = 0
        mode = 0
        g.save()
    }
    fun edit(block:(Plan,Part?)->Unit) {
        val d = doc.copy()
        block(d,d.find(selected))
        draft = d
        note = ""
    }
    fun cancel() {
        draft = null
        history = 0
        remove = 0
        if (pick == null) select(doc.parts.firstOrNull()?.id ?: 0)
    }
    fun applyChanges(confirmed:Boolean=false) {
        val d = draft ?: return
        if (!confirmed && shop.removeSet(d,remove).isNotEmpty()) {
            back = screen
            this@Studio.screen = "confirm"
            return
        }
        if (confirmed) this@Studio.screen = back
        if (shop.commit(world,d,confirmed,history,remove)) { cancel(); g.save() }
        else note = "ИСПРАВЬ КОНТУР"
    }
    fun undo(dir:Int) {
        if (draft != null) { cancel(); return }
        draft = shop.history(dir) ?: return
        history = dir
        applyChanges()
    }
    fun delete() {
        edit { d,p ->
            if (p != null) {
                d.parts.remove(p)
                d.parts.forEach { it.mounts.remove(p.id) }
                select(d.parts.firstOrNull()?.id ?: 0)
            }
        }
    }
    fun key(code:Int):Boolean {
        if (screen != "design") return false
        if (code == Input.Keys.DEL || code == Input.Keys.FORWARD_DEL) delete()
        if (Gdx.input.isKeyPressed(Input.Keys.CONTROL_LEFT) || Gdx.input.isKeyPressed(Input.Keys.CONTROL_RIGHT)) {
            if (code == Input.Keys.Z) undo(-1)
            if (code == Input.Keys.Y) undo(1)
        }
        return true
    }
    fun ask(title:String,value:String,accept:(String)->Unit) {
        Gdx.input.getTextInput(object:Input.TextInputListener {
            override fun input(text:String) {
                if (text.isNotBlank()) Gdx.app.postRunnable { accept(text.trim()) }
            }
            override fun canceled() {}
        },title,value,"")
    }
    fun nextPart() {
        val ready = doc.parts.filter { shop.ready(it) }
        select((ready.firstOrNull { (doc.work[it.id] ?: 0)>0 } ?: ready.firstOrNull() ?: doc.parts.lastOrNull())?.id ?: 0)
    }
    fun list(name:String) { back = screen; this@Studio.screen = name }
    fun draw(dt:Float) = with(g) {
        time += dt
        text("СЛИТКИ ${world.plates}       ШЕСТЕРНИ ${world.gears}       МОТОРЫ ${world.engines}",600,22,14,gold)
        when (screen) {
            "garage","assembly" -> hall.draw(this@Studio,dt)
            "samples","plans" -> {
                val sample = screen == "samples"
                val plans = if (sample) samples else shop.plans
                text(if (sample) "ВЫБЕРИ ОБРАЗЕЦ" else "МОИ ЧЕРТЕЖИ",600,80,19,mint)
                if (plans.isEmpty()) text("ПОКА НЕТ ЧЕРТЕЖЕЙ",600,370)
                plans.drop(page*6).take(6).forEachIndexed { j,d ->
                    val x = 30+j%3*380
                    val y = 123+j/3*245
                    btn(x,y,375,236,"") {
                        if (sample) { shop.add(d.copy()); open(shop.index) } else open(page*6+j)
                    }
                    text(d.name,x+187,y+24,15,gold)
                    tank(d,x+15,y+43,345,145,.65f,.4f)
                    text("${d.paid.size}/${d.parts.size}  "+Balance.total(d.parts),x+187,y+210,13)
                }
                pages(plans.size,6) { garage() }
            }
            "design" -> design()
            "production","release","test" -> production(dt)
            "quote" -> {
                val price=shop.remaining()
                val enough=world.plates>=price.p && world.gears>=price.g && world.engines>=price.e
                text("АВТОСБОРКА / "+doc.name.take(28),600,93,19,mint)
                tank(doc,260,120,680,320,.65f,.4f)
                text("ОСТАЛОСЬ УЗЛОВ "+(doc.parts.size-doc.paid.size),600,465,16)
                text("СЛИТКИ ${price.p}    ШЕСТЕРНИ ${price.g}    МОТОРЫ ${price.e}",600,512,17,gold)
                text(if(enough) note else "НЕ ХВАТАЕТ РЕСУРСОВ / ПОПОЛНИ ЗАПАСЫ В МИРЕ",600,565,14,Color.SALMON)
                btn(22,615,366,75,"НАЗАД") { this@Studio.screen="production" }
                btn(414,615,366,75,"В МИР") { this@Studio.screen="frontier" }
                if(enough) btn(806,615,366,75,"ЗАПУСТИТЬ ЛИНИЮ") {
                    if(shop.assemble(world)) { save(); hall.start(this@Studio) }
                    else if(Balance.check(doc).any { it.critical }) list("issues")
                    else note="ПРОВЕРЬ КРЕПЛЕНИЯ"
                }
            }
            "bench" -> bench()
            "hull" -> hullScreen(dt)
            "turret" -> turret.draw(this@Studio)
            "sketch" -> sketch()
            "templates" -> templates()
            "estimate" -> {
                text("ДО                      ПОСЛЕ",600,80,19,gold)
                val before = Balance.stats(shop.current)
                Balance.stats(doc).forEachIndexed { i,s ->
                    text(before[i],300,140+i*58,14)
                    text(s,900,140+i*58,14,if (before[i]==s) Color.WHITE else mint)
                }
                btn(400,645,400,60,"НАЗАД") { this@Studio.screen = "design" }
            }
            else -> listing()
        }
    }

    fun pages(n:Int,size:Int=12,exit:()->Unit) = with(g) {
        btn(24,648,328,62,"НАЗАД",exit)
        if (page>0) btn(372,648,160,62,"<") { page-- }
        text((page+1).toString(),600,678)
        if ((page+1)*size<n) btn(670,648,160,62,">") { page++ }
    }
    fun listing() = with(g) {
        val items = mutableListOf<Pair<String,()->Unit>>()
        fun item(s:String,action:()->Unit) { items += s to action }
        when (screen) {
            "parts" -> {
                text("ОПОРА > УЗЕЛ",600,85,18,mint)
                for (p in doc.parts) item("${p.parent} > ${p.id} ${p.name} "+when {
                    p.id in doc.paid -> "OK"
                    shop.ready(p) -> "+"
                    else -> ""
                }) { select(p.id); this@Studio.screen = back }
            }
            "issues" -> {
                text("ПРОВЕРКА ЧЕРТЕЖА",600,85,18,mint)
                for (i in Balance.check(doc)) item((if (i.critical) "! " else "? ")+i.id+" "+i.text) {
                    select(i.id); this@Studio.screen = "design"; mode = 0
                }
            }
            "confirm" -> {
                text("СНЯТЬ И ВЕРНУТЬ РЕСУРСЫ?",600,80,18,gold)
                val ids = shop.removeSet(doc,remove)
                for (id in ids) item("$id "+shop.current.find(id)?.name) {}
                btn(844,648,330,62,"СНЯТЬ ${ids.size}") { applyChanges(true) }
            }
            "fields" -> {
                text("СВОЙСТВА / "+pick?.name,600,85,18,mint)
                pick?.let { fields(it).forEachIndexed { i,f ->
                    item(f.label+"   "+f.value) { property = i; this@Studio.screen = "design" }
                } }
            }
            "add" -> {
                families.forEachIndexed { i,s -> btn(16+i*195,65,194,61,s) { category = i; page = 0 } }
                if (category==0) {
                    for (sign in listOf(-1,1)) item((if (sign<0) "ЛЕВЫЙ" else "ПРАВЫЙ")+" РЯД / $count") { beginSketch(Kind.Лента,false,sign) }
                    item("КОЛЕС В РЯДУ $count") { ask("КОЛЕС",count.toString()) { count = it.toIntOrNull()?.coerceIn(2,8) ?: count } }
                }
                for (k in Kind.entries) {
                    val family = when {
                        k==Kind.Пулемет || k==Kind.Ракетница -> 4
                        k<Kind.Днище -> 0
                        k<Kind.Мотор -> 1
                        k<Kind.Погон -> 2
                        k<Kind.Ствол -> 3
                        k<Kind.Фара -> 4
                        else -> 5
                    }
                    if (category==family) item(k.name.uppercase()) { if (k in special) beginSketch(k) else addPart(k) }
                }
            }
        }
        if (items.isEmpty()) text("СПИСОК ПУСТ",600,360)
        items.drop(page*12).take(12).forEachIndexed { j,(s,a) -> btn(22+j%2*580,151+j/2*80,577,75,s,a) }
        pages(items.size) {
            if (screen=="confirm") cancel()
            this@Studio.screen = back
        }
    }
}
