package fabrika

import com.badlogic.gdx.graphics.*
import com.badlogic.gdx.math.Vector2
import kotlin.math.*

internal class FrontierScreen(val sim:Frontier) {
    private val ink=Color.valueOf("09161f")
    private val panel=Color.valueOf("142a35")
    private val steel=Color.valueOf("577385")
    private val fog=Color.valueOf("06132988")
    private val mint=Color.valueOf("69f5cb")
    private val gold=Color.valueOf("ffbf48")
    private val pale=Color.valueOf("c2d7dd")
    private val minerals=listOf("","ЖЕЛЕЗО","МЕДЬ","УГОЛЬ")
    private val sprites=Texture(com.badlogic.gdx.Gdx.files.internal("frontier.png"),true).apply {
        setFilter(Texture.TextureFilter.MipMapLinearLinear,Texture.TextureFilter.Linear)
    }
    private val grass=Texture("meadow.png")
    private val shade=Color.valueOf("06131866")
    private val meadow=Color.valueOf("c3d6c6")
    private val landscape=Landscape()
    private val wave=Color.valueOf("80dfe6")
    private val blade=Color.valueOf("99bb41")
    private val sun=Color.valueOf("d4df68")
    private val ember=Color.valueOf("ff8434")
    private val smoke=Color.valueOf("c8c0aa")
    private val pulse=Color(mint)
    private val selected=Color.valueOf("214953")
    private val border=Color.valueOf("365263")
    private val glow=Color.valueOf("ffec94")
    private var clock=0f
    fun dispose() { sprites.dispose(); grass.dispose(); landscape.dispose() }

    private fun FactoryGame.sprite(id:Int,x:Int,y:Int,s:Int,angle:Float=0f,shadow:Boolean=false) {
        val r=s*.5f
        val u=id%4*313+3
        val v=id/4*313+2
        fun drawAt(dy:Int,c:Color) {
            batch.color=c
            batch.draw(sprites,x-r,720-y-r-dy,r,r,s.toFloat(),s.toFloat(),1f,1f,angle,
                u,v,307,309,false,false)
        }
        if(shadow) drawAt(s/12,shade)
        drawAt(0,Color.WHITE)
    }
    private var cx=128f
    private var cy=128f
    private var size=40f
    private var start:Vector2?=null
    private var moved=false
    private enum class Order { SCOUT, MINE, BUILD }
    private var order=Order.SCOUT
    private var note="КАСАНИЕ - РАЗВЕДКА    /    РУДА - ДОБЫЧА    /    ТЯНИ КАРТУ"
    private fun sx(x:Float)=((x-cx)*size+600).roundToInt()
    private fun sy(y:Float)=((y-cy)*size+340).roundToInt()
    private fun focus(x:Float,y:Float) {
        cx=x.coerceIn(600/size-.5f,255.5f-600/size)
        cy=y.coerceIn(270/size-.5f,255.5f-232/size)
    }
    fun zoom(f:Float) {
        size=(size*f).coerceIn(15f,64f)
        focus(cx,cy)
    }
    fun cancel() { start=null }
    fun down(p:Vector2) {
        if(p.y !in 69f..573f) return
        if(p.x in 1054f..1192f && p.y in 74f..205f) { focus((p.x-1059)*2,(p.y-72)*2); return }
        start=p.cpy()
        moved=false
    }
    fun drag(old:Vector2,p:Vector2,other:Vector2?) {
        if(other!=null) {
            cancel()
            zoom(p.dst(other)/old.dst(other).coerceAtLeast(1f))
            return
        }
        val origin=start ?: return
        if(!moved && origin.dst(p)<8) return
        val prev=if(moved) old else origin
        moved=true
        focus(cx+(prev.x-p.x)/size,cy+(prev.y-p.y)/size)
    }
    fun up(p:Vector2,g:FactoryGame) {
        val origin=start ?: return
        cancel()
        if(moved || origin.dst(p)>=8) return
        val x=(cx+(p.x-600)/size).roundToInt()
        val y=(cy+(p.y-340)/size).roundToInt()
        if(x !in 0..255 || y !in 0..255) return
        var i=y*256+x
        if(order!=Order.BUILD && sim.ore[i]==0) {
            for(b in max(0,y-1)..min(255,y+2)) for(a in max(0,x-1)..min(255,x+1)) {
                val j=b*256+a
                if(!sim.seen[j] || sim.ore[j]==0) continue
                val dx=abs(sx(a.toFloat())-p.x)
                val dy=sy(b.toFloat())-p.y
                if(dx<size*.78f && abs(dy)<size*.78f ||
                    size>=26 && dx<46 && abs(dy-size*.83f-10)<12) i=j
            }
        }
        if(order==Order.BUILD) {
            note=g.quarry.build(i,g.world)
            if(g.quarry.furnace>=0) order=Order.SCOUT
            return
        }
        if(order==Order.MINE || (sim.seen[i] && sim.ore[i]!=0)) {
            note=when {
                !sim.seen[i] || sim.ore[i]==0 -> "КОСНИСЬ ОТКРЫТОГО МЕСТОРОЖДЕНИЯ"
                g.quarry.assign(i) -> "ДОБЫЧА / ${minerals[sim.ore[i]]} / САМОСВАЛЫ ВЫЕХАЛИ"
                else -> "СНАЧАЛА РАЗВЕДАЙ ПУТЬ ДО МЕСТОРОЖДЕНИЯ"
            }
            order=Order.SCOUT
            return
        }
        note=if(sim.scoutTo(i)) "РАЗВЕДЧИК  >  $x / $y" else "НЕТ ПРОХОДА / ВЫБЕРИ ДРУГУЮ ТОЧКУ"
    }
    private fun FactoryGame.block(x:Int,y:Int,w:Int,h:Int,c:Color)=box(x-w/2,y-h/2,w,h,c)
    // Each gust travels across world coordinates, independent of the camera.
    private fun wind(x:Int,y:Int):Float {
        val t=clock*2.1f-x*.48f-y*.21f
        return (.6f+.4f*sin(t*.43f))*(sin(t)+.33f*sin(2.4f*t+y))
    }

    private fun FactoryGame.foliage(id:Int,x:Int,y:Int,s:Int,gust:Float) {
        val r=s*.5f
        val u=id%4*313+3
        val v=id/4*313+2
        batch.color=shade
        batch.draw(sprites,x-r+2,720-y-r-s*.09f,s.toFloat(),s.toFloat(),u,v,307,309,false,false)
        batch.color=Color.WHITE
        batch.draw(sprites,x-r,720-y-r,r,s*.12f,s.toFloat(),s.toFloat(),1f,1f,
            -gust*if(id==11) 10f else 4f,u,v,307,309,false,false)
    }

    private fun FactoryGame.grassTuft(px:Int,py:Int,gust:Float) {
        for(j in -1..1) {
            val h=size*(.18f-.04f*abs(j))
            val tilt=gust*.45f+j*.52f
            shard(px+j*size*.05f+sin(tilt)*h*.5f,py-cos(tilt)*h*.5f,
                max(1f,size*.044f),h,-tilt*57.296f,if(j==0) sun else blade)
        }
    }

    private fun FactoryGame.ripples(px:Int,py:Int,v:Int) {
        val p=(clock*.58f+v*.317f)%1f
        val x=px+size*(p-.5f)*.57f
        val y=py+size*.22f*sin(v*1.7f+clock*.95f)
        val width=size*.36f*sin(PI.toFloat()*p)
        wave.a=.8f*sin(PI.toFloat()*p)
        shard(x,y,width,2f,0f,wave)
        shard(x+width*.52f,y+4,width*.5f,1.5f,0f,wave)
        if(v%4==0) {
            val t=(clock*.42f+v*.21f)%1f
            wave.a=(1-t)*.65f
            for(i in 0..15) {
                val a=i*PI.toFloat()/8
                shard(px+size*.44f*t*cos(a),py+size*.24f*t*sin(a),2f,2f,0f,wave)
            }
        }
    }

    private fun FactoryGame.smelting(x:Int,y:Int) {
        for(i in 0..11) {
            val t=(clock*.54f+i*.083333f)%1f
            val dx=size*((i%3-1)*.52f+.48f*t+sin(clock*2+i)*.12f*t)
            val h=size*(.15f+.46f*t)
            smoke.a=.42f*(1-t)
            shard(x+dx,y-size*(.74f+t*1.25f),h,h*.79f,15f*t,smoke)
        }
        for(i in 0..8) {
            val t=(clock*1.4f+i*.236f)%1f
            shard(x+sin(i*17f)*size*.6f*t,y+size*(.15f-t*.94f),3f*(1-t),4f*(1-t),
                i*34f,if(i%2==0) glow else ember)
        }
        ember.a=.5f+.35f*sin(clock*13f)
        block(x,y+(size*.74f).toInt(),size.toInt()/4,5,ember)
        ember.a=1f
    }

    private fun FactoryGame.vehicle(unit:Frontier.Rover,id:Int,offset:Int=0,cargo:Int=0) {
        val x=sx(unit.x)+offset
        val y=sy(unit.y)+abs(offset)
        val r=(size*if(id==2) 1.94f else 1.58f).toInt()
        val angle=when(unit.next-unit.cell) { 1->-90f; -1->90f; 256->180f; else->0f }
        if(id==1 && order==Order.SCOUT || id==2 && order==Order.MINE) {
            for(a in listOf(-1,1)) for(b in listOf(-1,1)) {
                block(x+a*(r/2-5),y+b*r/2,12,3,mint)
                block(x+a*r/2,y+b*(r/2-5),3,12,mint)
            }
        }
        sprite(id,x,y,r,angle,true)
        if(cargo>0) sprite(4+cargo,x,y,r/2)
    }

    private fun FactoryGame.industry() {
        val q=quarry
        sprite(0,sx(128f),sy(128f),(size*3.5f).toInt(),shadow=true)
        pulse.a=.5f+.5f*sin(clock*3f)
        block(sx(128f),sy(128f)-(size*.51f).toInt(),max(3,(size*.21f).toInt()),4,pulse)
        if(q.furnace>=0) {
            val x=sx((q.furnace%256).toFloat()); val y=sy((q.furnace/256).toFloat())
            sprite(4,x,y,(size*2).toInt(),shadow=true)
            if(q.stock[if(q.copper) 2 else 1]>=2 && q.stock[3]>0) smelting(x,y)
        }
        vehicle(q.shovel,2)
        for((n,t) in q.trucks.withIndex()) {
            val u=t.unit
            val offset=if(u.cell==q.site && !u.moving) (2*n-1)*(size*.78f).toInt() else 0
            vehicle(u,3,offset,t.cargo)
            if(t.loaded>0) block(sx(u.x)+offset,sy(u.y)+abs(offset)+size.toInt(),(size*t.loaded/1.8f).toInt(),4,gold)
        }
    }

    private fun FactoryGame.command(n:Int,id:Int,title:String,sub:String,active:Boolean=false,action:()->Unit) {
        val left=8+n*238
        box(left,613,232,99,if(active) mint else border)
        box(left+2,615,228,95,if(active) selected else panel)
        box(left+6,619,82,87,ink)
        sprite(id,left+47,662,78)
        text(title,left+159,646,min(14,132/title.length),if(active) mint else Color.WHITE)
        text(sub,left+159,679,min(11,132/sub.length),if(active) pale else gold)
        hit(left,613,232,99,action)
    }

    private fun FactoryGame.overview() {
        // Four tiles per sample, same scale for the camera footprint.
        box(1054,71,138,138,panel)
        box(1059,72,128,128,ink)
        for(y in 0..255 step 4) for(x in 0..255 step 4) {
            val i=y*256+x
            if(sim.seen[i]) box(1059+x/2,72+y/2,2,2,if(sim.terrain[i]==1) steel else pale)
        }
        val x=1059+((cx-600/size)/2).toInt()
        val y=72+((cy-270/size)/2).toInt()
        val w=(600/size).roundToInt(); val h=(252/size).roundToInt()
        box(x,y,w,1,mint); box(x,y+h,w,1,mint)
        box(x,y,1,h,mint); box(x+w,y,1,h,mint)
        block(1123,136,4,4,gold)
        block(1059+sim.scout.x.toInt()/2,72+sim.scout.y.toInt()/2,3,3,mint)
    }

    fun draw(g:FactoryGame,dt:Float)=with(g) {
        clock+=dt
        box(0,0,1200,720,ink)
        val rows=max(0,(cy-340/size).toInt()-1)..min(255,(cy+340/size).toInt()+1)
        val cols=max(0,(cx-600/size).toInt()-1)..min(255,(cx+600/size).toInt()+1)
        batch.color=meadow
        for(y in rows) for(x in cols) {
            val i=y*256+x
            if(!sim.seen[i]) continue
            val left=sx(x-.5f); val top=sy(y-.5f)
            val w=sx(x+.5f)-left; val h=sy(y+.5f)-top
            batch.draw(grass,left.toFloat(),720f-top-h,w.toFloat(),h.toFloat(),
                x%16*78,y%16*78,78,78,false,false)
        }
        fun overlay(fog:Boolean) {
            for(y in rows.first-1..rows.last) for(x in cols.first-1..cols.last) {
                val left=sx(x.toFloat()); val top=sy(y.toFloat())
                landscape.draw(batch,sim,x,y,left,top,sx(x+1f)-left,sy(y+1f)-top,fog)
            }
        }
        overlay(false)
        for(y in rows) for(x in cols) {
            val i=y*256+x
            if(!sim.seen[i]) continue
            val px = sx(x.toFloat()); val py=sy(y.toFloat())
            val m=sim.ore[i]
            val v=(i*3571 xor (y*113)) and 31
            when {
                sim.terrain[i]==Frontier.WATER -> ripples(px,py,v)
                m>0 -> sprite(4+m,px,py,(size*1.72f).toInt(),shadow=true)
                sim.terrain[i]==Frontier.ROCK -> sprite(10,px,py,(size*1.45f).toInt(),shadow=true)
                sim.terrain[i]==Frontier.WOOD -> foliage(8+v%2,px,py,(size*(1.4f+v*.017f)).toInt(),wind(x,y))
                sim.terrain[i]==0 && Frontier.distance(i,Frontier.BASE)>10 && v<4 ->
                    foliage(if(v==0) 9 else 11,px,py,if(v==0) size.toInt() else size.toInt()*2/3,wind(x,y))
                v in 4..11 && size>=24 -> grassTuft(px,py,wind(x,y))
            }
        }
        for(y in rows) for(x in cols) {
            val i=y*256+x
            if(!sim.seen[i]) continue
            if(!sim.visible(i)) {
                val left=sx(x-.5f); val top=sy(y-.5f)
                box(left,top,sx(x+.5f)-left,sy(y+.5f)-top,fog)
            }
            if(sim.ore[i]>0 && size>=26) {
                val px=sx(x.toFloat()); val py=sy(y.toFloat())-(size*.83f).toInt()-10
                block(px,py,92,24,ink)
                text(minerals[sim.ore[i]],px,py,12)
            }
        }
        overlay(true)
        val scout=sim.scout
        for(j in scout.index until scout.route.size) {
            val i=scout.route[j]
            if(sim.seen[i] || j==scout.route.lastIndex)
                block(sx((i%256).toFloat()),sy((i/256).toFloat()),if(j==scout.route.lastIndex) 12 else 5,5,mint)
        }
        industry()
        vehicle(scout,1)
        overview()
        box(0,0,1200,68,panel)
        box(0,67,1200,2,border)
        val stock=quarry.stock
        val totals=intArrayOf(stock[1],stock[2],stock[3],world.plates,world.gears)
        val labels=listOf("ЖЕЛЕЗО","МЕДЬ","УГОЛЬ","СЛИТКИ","ШЕСТЕРНИ")
        for(j in totals.indices) {
            val left=8+j*181
            sprite(when(j){3->15;4->14;else->5+j},left+31,33,54)
            text(labels[j],left+114,18,11,pale)
            text(totals[j].toString(),left+114,44,19,if(j>=3) gold else Color.WHITE)
            box(left+177,12,2,43,border)
        }
        val explored=sim.discovered*1000/65536
        text("РАЗВЕДАНО",980,18,11,pale)
        text("${explored/10}.${explored%10}%",980,44,16,mint)
        btn(1050,5,70,58,"-") { zoom(.8f) }
        btn(1124,5,70,58,"+") { zoom(1.25f) }
        box(0,574,1200,146,ink)
        box(0,574,1200,2,border)
        text(note,600,594,min(14,1140/note.length),pale)
        command(0,0,"БАЗА","К ЦЕНТРУ") { focus(128f,128f) }
        command(1,1,"РАЗВЕДЧИК","МАРШРУТ",order==Order.SCOUT) {
            order=Order.SCOUT; focus(scout.x,scout.y); note="ВЫБЕРИ ТОЧКУ ДЛЯ РАЗВЕДКИ"
        }
        command(2,2,"ДОБЫЧА",if(quarry.site<0) "НАЧАТЬ" else minerals[sim.ore[quarry.site]],order==Order.MINE) {
            order=Order.MINE
            note="ВЫБЕРИ ЖЕЛЕЗО, МЕДЬ ИЛИ УГОЛЬ НА КАРТЕ"
        }
        val furnace=quarry.furnace>=0
        command(3,4,"ПЛАВИЛЬНЯ",if(!furnace) "5 СЛИТКОВ" else if(quarry.copper) "ШЕСТЕРНИ" else "СЛИТКИ",order==Order.BUILD) {
            if(furnace) {
                quarry.copper=!quarry.copper
                note=if(quarry.copper) "2 МЕДИ + УГОЛЬ > ШЕСТЕРНЯ" else "2 ЖЕЛЕЗА + УГОЛЬ > 3 СЛИТКА"
            } else {
                order=Order.BUILD
                note="ПОСТАВЬ ПЛАВИЛЬНЮ В 4-9 КЛЕТКАХ ОТ БАЗЫ / 5 СЛИТКОВ"
                focus(128f,128f)
            }
        }
        command(4,12,"ФАБРИКА","В ЦЕХ >") { screen="factory" }
    }
}
