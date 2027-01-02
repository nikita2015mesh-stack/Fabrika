package fabrika

import com.badlogic.gdx.graphics.*
import com.badlogic.gdx.graphics.glutils.PixmapTextureData
import com.badlogic.gdx.math.Vector2
import kotlin.math.*
import kotlin.random.Random

internal class FrontierScreen(val sim:Frontier) {
    private val ink=Color.valueOf("09161f")
    private val panel=Color.valueOf("142a35")
    private val steel=Color.valueOf("577385")
    private val fog=Color.valueOf("06132988")
    private val mint=Color.valueOf("69f5cb")
    private val gold=Color.valueOf("ffbf48")
    private val pale=Color.valueOf("c2d7dd")
    private val minerals=listOf("","ЖЕЛЕЗО","МЕДЬ","УГОЛЬ")
    private val colors=listOf(ink,Color.valueOf("bedafa"),Color.valueOf("ff8751"),Color.valueOf("425064"))
    private val pixels=Pixmap(256,64,Pixmap.Format.RGBA8888)
    private val atlas:Texture
    init {
        val rng=Random(178)
        for(t in 0..3) for(v in 0..15) {
            val x=v*16
            val y=t*16
            fun rect(a:Int,b:Int,w:Int,h:Int,c:Int) {
                pixels.setColor((c shl 8) or 255)
                pixels.fillRectangle(x+a,y+b,w,h)
            }
            val base=when(t) { 1->0x245564; 2->0x666860; else->0x657747 }
            rect(0,0,16,16,base)
            repeat(44) {
                rect(rng.nextInt(13),rng.nextInt(16),rng.nextInt(1,5),1,
                    base+rng.nextInt(-11,12)*0x010101)
            }
            when(t) {
                1 -> repeat(3) { rect(rng.nextInt(11),rng.nextInt(16),4,1,0x498190) }
                2 -> repeat(6) {
                    val a=rng.nextInt(10); val b=rng.nextInt(10)
                    rect(a,b+1,7,5,0x363f40); rect(a,b,6,4,0x89887a); rect(a+1,b,4,1,0xb7b09d)
                }
                else -> repeat(if(t==3) 5 else if(v==0) 1 else 0) {
                    val a=rng.nextInt(9); val b=rng.nextInt(8)
                    rect(a+1,b+3,7,6,0x394b31); rect(a,b+2,7,5,0x1d4834)
                    rect(a+1,b,5,6,0x306139); rect(a+1,b+1,4,2,0x55823e)
                }
            }
        }
        atlas=Texture(PixmapTextureData(pixels,pixels.format,false,false,true))
    }
    fun dispose() { atlas.dispose(); pixels.dispose() }
    private var cx=128f
    private var cy=128f
    private var size=35f
    private var start:Vector2?=null
    private var moved=false
    private var note="КАСАНИЕ - МАРШРУТ    /    ТЯНИ КАРТУ    /    ДВА ПАЛЬЦА - МАСШТАБ"
    private fun sx(x:Float)=((x-cx)*size+600).roundToInt()
    private fun sy(y:Float)=((y-cy)*size+355).roundToInt()
    private fun focus(x:Float,y:Float) {
        cx=x.coerceIn(600/size-.5f,255.5f-600/size)
        cy=y.coerceIn(298/size-.5f,255.5f-298/size)
    }
    fun zoom(f:Float) {
        size=(size*f).coerceIn(15f,64f)
        focus(cx,cy)
    }
    fun cancel() { start=null }
    fun down(p:Vector2) {
        if(p.y !in 57f..648f) return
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
    fun up(p:Vector2) {
        val origin=start ?: return
        cancel()
        if(moved || origin.dst(p)>=8) return
        val x=(cx+(p.x-600)/size).roundToInt()
        val y=(cy+(p.y-355)/size).roundToInt()
        if(x !in 0..255 || y !in 0..255) return
        val i=y*256+x
        note=if(sim.scoutTo(i)) "РАЗВЕДЧИК  >  $x / $y" else "НЕТ ПРОХОДА / ВЫБЕРИ ДРУГУЮ ТОЧКУ"
    }
    private fun FactoryGame.block(x:Int,y:Int,w:Int,h:Int,c:Color)=box(x-w/2,y-h/2,w,h,c)
    private fun FactoryGame.base() {
        val x=sx(128f); val y=sy(128f); val r=size.toInt()
        block(x,y,3*r,3*r,ink)
        block(x,y,3*r-4,3*r-4,steel)
        for(d in listOf(-1,1)) {
            block(x+d*r,y,r-4,3*r-8,panel)
            for(j in -2..2) block(x+d*r,y+j*r/2,r-9,r/3,steel)
            block(x+d*r,y-r,5,5,mint)
        }
        block(x,y,r+6,3*r-8,ink)
        block(x,y-r/3,r,2*r,gold)
        block(x,y-r/3,r-6,r,ink)
        block(x,y-r/3,5,r-8,mint)
        block(x,y-r/3,r-8,5,mint)
        for(j in 0..2) block(x,y+r-j*r/5,r-4,2,pale)
        text("БАЗА",x,y-r*3/2-12,11)
    }
    private fun FactoryGame.vehicle(unit:Frontier.Rover,c:Color,selected:Boolean) {
        val x=sx(unit.x); val y=sy(unit.y)
        val r=max(9,(size*.42f).toInt())
        val angle=when(unit.next-unit.cell) { 1->-90f; -1->90f; 256->180f; else->0f }
        fun part(w:Float,h:Float,color:Color)=shard(x.toFloat(),y.toFloat(),w*r,h*r,angle,color)
        if(selected) {
            block(x,y+r+5,r*2,2,c)
            block(x,y-r-5,r*2,2,c)
        }
        part(1.7f,1.9f,ink); part(1.1f,2.1f,c); part(.8f,1.3f,panel); part(.4f,.55f,Color.WHITE)
        if(unit.moving) block(x+(unit.next%256-unit.cell%256)*r,y+(unit.next/256-unit.cell/256)*r,5,5,gold)
    }
    fun draw(g:FactoryGame)=with(g) {
        box(0,0,1200,720,ink)
        for(y in max(0,(cy-355/size).toInt())..min(255,(cy+365/size).toInt()+1))
            for(x in max(0,(cx-600/size).toInt())..min(255,(cx+600/size).toInt()+1)) {
                val i=y*256+x
                val px=sx(x.toFloat()); val py=sy(y.toFloat())
                if(!sim.seen[i]) {
                    block(px,py,2,2,panel)
                    continue
                }
                val left=sx(x-.5f); val top=sy(y-.5f)
                val w=sx(x+.5f)-left; val h=sy(y+.5f)-top
                batch.color=Color.WHITE
                batch.draw(atlas,left.toFloat(),720f-top-h,w.toFloat(),h.toFloat(),
                    ((i*3571 xor (y*113)) and 15)*16,sim.terrain[i]*16,16,16,false,false)
                val m=sim.ore[i]
                if(m>0) {
                    for(j in -1..1) {
                        val a=px+j*w/3; val b=py+abs(j)*h/5
                        block(a,b,w/2+2,h/2+2,ink)
                        block(a,b,w/2-2,h/2-2,colors[m])
                        block(a,b-h/7,w/4,2,pale)
                    }
                }
                if(!sim.visible(i)) box(left,top,w,h,fog)
            }
        for(y in max(0,(cy-355/size).toInt())..min(255,(cy+365/size).toInt()+1))
            for(x in max(0,(cx-600/size).toInt())..min(255,(cx+600/size).toInt()+1)) {
                val i=y*256+x
                if(sim.seen[i] && sim.ore[i]>0 && size>=26) {
                    val px=sx(x.toFloat()); val py=sy(y.toFloat())-size.toInt()/2-9
                    block(px,py,72,18,ink)
                    text(minerals[sim.ore[i]],px,py,10)
                }
            }
        base()
        val scout=sim.scout
        for(j in scout.index until scout.route.size) {
            val i=scout.route[j]
            if(sim.seen[i] || j==scout.route.lastIndex)
                block(sx((i%256).toFloat()),sy((i/256).toFloat()),if(j==scout.route.lastIndex) 12 else 5,5,mint)
        }
        vehicle(scout,mint,true)
        box(0,0,1200,56,panel)
        text("СЕКТОР  01",110,28,16,gold)
        text("X ${cx.toInt()}   Y ${cy.toInt()}",350,28,14)
        text("РАЗВЕДАНО  ${sim.discovered} / 65536",700,28,13,mint)
        btn(914,4,135,51,"-") { zoom(.8f) }
        btn(1052,4,140,51,"+") { zoom(1.25f) }
        block(600,623,1000,34,ink)
        text(note,600,623,min(13,980/note.length),pale)
        box(0,648,1200,72,ink)
        btn(10,654,220,64,"БАЗА") { focus(128f,128f) }
        btn(235,654,240,64,"РАЗВЕДЧИК") { focus(scout.x,scout.y) }
        btn(960,654,235,64,"ФАБРИКА >") { screen="factory" }
    }
}
