package fabrika

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Input.Keys
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.Texture
import kotlin.math.*

internal class HomeScreen(private val house:Home) {
    private var h=house
    private val residential get()=h.building==Building.HOME
    private var cameraX=0
    private var cameraY=0
    private val floorColor=mapOf(Building.HQ to Color.valueOf("2c505b"),
        Building.WORKS to Color.valueOf("38495b"),Building.FOUNDRY to Color.valueOf("594237"))
    private val art=Texture(Gdx.files.internal("home.png"),true).apply {
        setFilter(Texture.TextureFilter.MipMapLinearLinear,Texture.TextureFilter.Linear)
    }
    private val ink=Color.valueOf("09161f")
    private val panel=Color.valueOf("162e3e")
    private val edge=Color.valueOf("456277")
    private val pale=Color.valueOf("b5d1dc")
    private val mint=Color.valueOf("69f5cb")
    private val gold=Color.valueOf("ffbf48")
    private val wood=Color.valueOf("834927")
    private val shadow=Color.valueOf("040d1980")
    private val names=listOf("","","","","КРОВАТЬ","ВЕРСТАК","СУНДУК","РАСТЕНИЕ","КОМПЬЮТЕР","КРЕСЛО","ШКАФ","ГЕНЕРАТОР","ПОЛ","СТЕНА","РАЗОБРАТЬ")
    private val tools=listOf(12,13,14,4,5,6,7,8,9,10,11)
    private var tool=0
    private var message=""
    private var facing=0
    private var left=false
    private val path=ArrayDeque<Int>()
    private var progress=0f
    private var pending=-1
    private var clock=0f
    private fun x(i:Int)=82+i%Home.W*64-cameraX
    private fun y(i:Int)=130+i/Home.W*64-cameraY

    fun icon(g:FactoryGame,id:Int,cx:Int,cy:Int,size:Int,tint:Color=Color.WHITE,flip:Boolean=false) {
        g.batch.color=tint
        val w=art.width/4
        val r=size*.5f
        g.batch.draw(art,cx-r,720-cy-r,size.toFloat(),size.toFloat(),id%4*w+2,id/4*w+2,w-4,w-4,flip,false)
    }
    fun dispose()=art.dispose()

    fun enter(g:FactoryGame,building:Building=Building.HOME) {
        h=if(building==Building.HOME) house else Home(building)
        g.screen="home"
        tool=0
        message=if(residential) "КОСНИСЬ ПОЛА ДЛЯ ХОДЬБЫ ИЛИ ВЫБЕРИ ПРЕДМЕТ СПРАВА"
            else "ИДИ КАСАНИЕМ ИЛИ WASD / СПРАВА ВЫБЕРИ СТАНЦИЮ ДЛЯ ПЕРЕХОДА"
        stop()
        g.save()
    }
    private fun stop() {
        path.clear()
        progress=0f
        pending=-1
    }
    private fun exit(g:FactoryGame) {
        stop()
        g.screen="frontier"
        g.save()
    }
    private fun interact(g:FactoryGame,i:Int) {
        val q=g.quarry
        if(h.building==Building.WORKS && h.tiles[i]==8) {
            if(i%Home.W==15 && i/Home.W==3) g.garage() else g.screen="factory"
            g.save()
            return
        }
        message=when(h.tiles[i]) {
            11 -> if(h.building==Building.FOUNDRY) {
                q.copper=!q.copper
                g.save()
                if(q.copper) "ПЕЧЬ / 2 МЕДИ + УГОЛЬ > ШЕСТЕРНЯ" else "ПЕЧЬ / 2 ЖЕЛЕЗА + УГОЛЬ > 3 СЛИТКА"
            } else "ГЕНЕРАТОР"
            5 -> if(g.world.plates<2) "ДЛЯ ШЕСТЕРНИ НУЖНО 2 СЛИТКА" else {
                g.world.plates-=2
                g.world.gears++
                g.save()
                "СОБРАНА ШЕСТЕРНЯ / -2 СЛИТКА"
            }
            6 -> "НА БАЗЕ / ЖЕЛЕЗО ${q.stock[1]}   МЕДЬ ${q.stock[2]}   УГОЛЬ ${q.stock[3]}"
            8 -> "РАЗВЕДАНО ${g.frontier.discovered} КЛЕТОК / РАЗВЕДЧИК ${g.frontier.scout.cell%256}, ${g.frontier.scout.cell/256}"
            else -> names[h.tiles[i]]+" / ПЕРЕСТАВИТЬ МОЖНО ЧЕРЕЗ РАЗБОРКУ"
        }
    }

    private fun tap(g:FactoryGame,i:Int) {
        stop()
        if(tool!=0) {
            val result=h.edit(i,tool)
            message=result.ifEmpty {
                g.save()
                if(tool==Home.REMOVE) "ПРЕДМЕТ ИЛИ ПОЛ СНЯТ" else names[tool]+" / ГОТОВО"
            }
            return
        }
        if(i==Home.ENTRY+Home.W) {
            path.addAll(checkNotNull(h.route(Home.ENTRY)))
            pending=i
        } else if(h.tiles[i]==Home.FLOOR) {
            path.addAll(checkNotNull(h.route(i)))
        } else if(h.tiles[i] in 4..11) {
            val route=h.approach(i)
            if(route!=null) { path.addAll(route); pending=i; message="ИДУ / "+(h.stations[i] ?: names[h.tiles[i]]) }
        }
    }

    private fun walk(g:FactoryGame,dt:Float) {
        if(tool!=0) return
        if(path.isEmpty() && pending>=0) {
            val target=pending
            pending=-1
            if(target==Home.ENTRY+Home.W) { exit(g); return }
            interact(g,target)
        }
        if(path.isEmpty()) {
            val step=when {
                Gdx.input.isKeyPressed(Keys.W) || Gdx.input.isKeyPressed(Keys.UP) -> -Home.W
                Gdx.input.isKeyPressed(Keys.S) || Gdx.input.isKeyPressed(Keys.DOWN) -> Home.W
                Gdx.input.isKeyPressed(Keys.A) || Gdx.input.isKeyPressed(Keys.LEFT) -> -1
                Gdx.input.isKeyPressed(Keys.D) || Gdx.input.isKeyPressed(Keys.RIGHT) -> 1
                else -> return
            }
            val i=h.player+step
            if(i==Home.ENTRY+Home.W && h.player==Home.ENTRY) { exit(g); return }
            if(i !in h.tiles.indices || h.tiles[i]!=Home.FLOOR || !h.adjacent(h.player,i)) return
            path.add(i)
        }
        progress+=dt*5
        val delta=path.first()-h.player
        left=delta==-1
        facing=when(delta) { -Home.W -> 1; Home.W -> 0; else -> 2 }
        if(progress>=1f) {
            h.move(path.removeFirst())
            progress=if(path.isEmpty()) 0f else progress-1
        }
    }

    fun draw(g:FactoryGame,dt:Float)=with(g) {
        clock+=dt
        walk(g,dt)
        val a=h.player
        val b=path.firstOrNull() ?: a
        cameraX=((a%Home.W+(b%Home.W-a%Home.W)*progress-6)*64).roundToInt().coerceIn(0,(Home.W-13)*64)
        cameraY=((a/Home.W+(b/Home.W-a/Home.W)*progress-3)*64).roundToInt().coerceIn(0,(Home.H-8)*64)
        box(0,0,1200,720,ink)
        for(i in h.tiles.indices) {
            val px=x(i); val py=y(i)
            if(px !in 10..935 || py !in 35..665) continue
            val item=h.tiles[i]
            if(item==0) {
                if(i==Home.ENTRY+Home.W) icon(g,15,px,py,63)
                else if(tool==Home.FLOOR && h.tiles.indices.any { h.tiles[it]==Home.FLOOR && h.adjacent(i,it) }) {
                    box(px-29,py-29,58,58,panel)
                    text("+",px,py,18,mint)
                } else box(px-2,py-2,4,4,panel)
            } else {
                if(residential) {
                    box(px-32,py-32,64,64,wood)
                    icon(g,12,px,py,78)
                } else {
                    box(px-32,py-32,64,64,panel)
                    box(px-31,py-31,62,62,floorColor.getValue(h.building))
                    box(px-28,py-28,3,3,edge)
                    box(px+25,py+25,3,3,edge)
                    if(i%Home.W==15 || i/Home.W==10) box(px-31,py+23,62,3,gold)
                }
            }
            if(item!=0 || residential || i==Home.ENTRY+Home.W)
                hit(px-32,py-32,64,64) { tap(g,i) }
        }
        for(i in h.tiles.indices) {
            val item=h.tiles[i]
            if(item==0) continue
            val px=x(i); val py=y(i)
            if(px !in 10..935 || py !in 35..665) continue
            fun empty(j:Int)=j !in h.tiles.indices || !h.adjacent(i,j) || h.tiles[j]==0
            if(empty(i-Home.W)) {
                box(px-33,py-43,66,16,panel)
                box(px-33,py-43,66,5,edge)
                box(px-17,py-37,34,2,if(i%3==0) mint else edge)
            }
            if(empty(i-1)) box(px-36,py-33,8,68,edge)
            if(empty(i+1)) box(px+28,py-33,8,68,edge)
            if(empty(i+Home.W) && i!=Home.ENTRY) box(px-32,py+27,64,9,edge)
            if(item!=Home.FLOOR) {
                icon(g,item,px+2,py+4,65,shadow)
                icon(g,item,px,py-3,65)
                if(i in h.stations) box(px-23,py+26,46,4,mint)
            }
        }
        for(i in path) box(x(i)-4,y(i)-4,8,8,mint)
        val px=x(a)+((x(b)-x(a))*progress).roundToInt()
        val py=y(a)+((y(b)-y(a))*progress).roundToInt()
        box(px-18,py+18,36,9,shadow)
        val bob=if(a==b) (1.6f*sin(clock*3)).toInt() else (5*sin(progress*PI)).toInt()
        icon(g,facing,px,py-6-bob,69,flip=left)
        box(0,0,1200,76,panel)
        box(900,76,300,644,ink)
        box(0,638,900,82,ink)
        hit(0,0,1200,76) {}
        hit(900,76,300,644) {}
        hit(0,638,900,82) {}
        icon(g,h.building.icon,44,37,62)
        text(h.building.title,175,38,19,gold)
        text("СЛИТКИ ${world.plates}    ШЕСТЕРНИ ${world.gears}",610,38,15,pale)
        btn(936,9,246,61,"НА КАРТУ >") { exit(g) }
        if(!residential) {
            text("ПЛАН ЗДАНИЯ",1050,105,14,gold)
            for(i in h.tiles.indices) {
                val color=when {
                    i==a -> gold
                    i in h.stations -> mint
                    h.tiles[i]==0 -> continue
                    h.tiles[i]==Home.FLOOR -> edge
                    else -> pale
                }
                box(924+i%Home.W*8,130+i/Home.W*8,7,7,color)
            }
            for((n,i) in h.stations.keys.withIndex()) {
                val top=304+n*64
                btn(916,top,270,60,"") { tap(g,i) }
                icon(g,h.tiles[i],946,top+28,49)
                text(h.stations.getValue(i),1076,top+28,13,if(i==pending) mint else Color.WHITE)
            }
            btn(916,565,270,60,"К ВЫХОДУ") { tap(g,Home.ENTRY+Home.W) }
        }
        val options=if(residential) listOf(0)+tools else emptyList()
        for((n,id) in options.withIndex()) {
            val l=918+n%2*135
            val t=90+n/2*91
            box(l,t,128,85,if(id==tool) mint else edge)
            box(l+2,t+2,124,81,panel)
            icon(g,id,l+64,t+32,56)
            text(if(id==0) "ХОДИТЬ" else names[id],l+64,t+70,11,if(id==tool) mint else Color.WHITE)
            hit(l,t,128,85) {
                stop()
                tool=id
                message=when(id) {
                    0 -> "КОСНИСЬ ПОЛА ИЛИ ПОДОЙДИ К ВЕРСТАКУ ДЛЯ СБОРКИ ШЕСТЕРНИ"
                    12 -> "НАЖИМАЙ НА ПЛЮСЫ, ЧТОБЫ РАСШИРИТЬ КОМНАТУ"
                    14 -> "НАЖМИ НА ПРЕДМЕТ ИЛИ ПУСТОЙ ПОЛ ДЛЯ РАЗБОРКИ"
                    else -> names[id]+" / ВЫБЕРИ МЕСТО НА ПОЛУ"
                }
            }
        }
        box(20,644,1160,58,panel)
        text(message,600,673,min(15,1120/max(1,message.length)),pale)
        if(screen!="home") clearButtons()
    }
}
