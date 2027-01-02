package fabrika

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.math.Vector2
import kotlin.math.*

/** The same overhead line runs as a preview and as a one-shot release sequence. */
internal class TankHall {
    private var scale=1f
    private val offset=Vector2()
    private var elapsed=4.5f
    private var follow=true
    private var paused=false
    private var source:Plan?=null
    private var revision=0
    private val chassis=Plan()
    private val turret=Plan()
    private val tracks=listOf(Plan(),Plan())
    private val ink=Color.valueOf("0C1925")
    private val floor=Color.valueOf("344B58")
    private val edge=Color.valueOf("476473")
    private val shadow=Color.valueOf("07131E88")
    private val metal=Color.valueOf("688C99")
    private val silver=Color.valueOf("B2D0CF")
    private val amber=Color.valueOf("FFBD46")
    private val orange=Color.valueOf("D96A2F")
    private val rust=Color.valueOf("873D2A")
    private val mint=Color.valueOf("5DF6CD")
    private val blue=Color.valueOf("74E9FF")
    private val flash=Color.valueOf("82EFFF55")
    private val stops=listOf("ШТАМПОВКА","ПОДАЧА КОРПУСА","СВАРКА","ПОДЪЕМ","МОНТАЖ","КОНТРОЛЬ","ВЫЕЗД")
    private val times=floatArrayOf(1.7f,3.8f,6.6f,8.6f,10f,11.8f,15f)

    private fun separate(plan:Plan) {
        val hash=plan.parts.hashCode()
        if(source===plan && revision==hash) return
        source=plan
        revision=hash
        chassis.parts.clear()
        turret.parts.clear()
        tracks.forEach { it.parts.clear() }
        val upper=plan.parts.filter { it.k in Kind.Башня..Kind.Маска || it.gun || it.k==Kind.Ракетница }
            .mapTo(mutableSetOf()) { it.id }
        do {
            val n=upper.size
            for(p in plan.parts) if(p.parent in upper) upper.add(p.id)
        } while(upper.size!=n)
        for(p in plan.parts) {
            val layer=when {
                p.id in upper -> turret
                p.k<=Kind.Лента -> tracks[if(p.y<0) 0 else 1]
                else -> chassis
            }
            layer.parts.add(p)
        }
    }

    private fun reset() { follow=true; scale=1f; offset.setZero() }
    fun start(s:Studio) {
        elapsed=0f
        paused=false
        reset()
        s.center()
        s.screen="assembly"
    }
    private fun limit() {
        offset.x=offset.x.coerceIn(-760*scale,760*scale)
        offset.y=offset.y.coerceIn(-380*scale,380*scale)
    }
    fun zoom(f:Float,delta:Vector2) {
        val old=scale
        scale=(scale*f).coerceIn(.68f,2.4f)
        offset.scl(scale/old).add(delta)
        limit()
    }
    fun down(s:Studio,p:Vector2) {
        val start=offset.cpy()
        s.motion={ v ->
            follow=false
            offset.set(start).add(v).sub(p)
            limit()
        }
    }

    private fun x(a:Int)=((a-600)*scale+600+offset.x).roundToInt()
    private fun y(b:Int)=((b-320)*scale+320+offset.y).roundToInt()
    private fun FactoryGame.rect(a:Int,b:Int,w:Int,h:Int,c:Color) {
        val left=x(a)
        val top=y(b)
        if(left>1200 || top>576 || x(a+w)<0 || y(b+h)<64) return
        box(left,top,max(1,x(a+w)-left),max(1,y(b+h)-top),c)
    }
    private fun FactoryGame.block(a:Int,b:Int,w:Int,h:Int,c:Color) {
        rect(a+6,b+10,w,h,shadow)
        rect(a,b,w,h,ink)
        rect(a+3,b+3,w-6,h-7,c)
        rect(a+4,b+3,w-8,3,silver)
        rect(a+4,b+h-9,w-8,5,shadow)
        if(w>=40 && h>=22) for(i in listOf(7,w-11)) rect(a+i,b+8,4,4,ink)
    }
    private fun FactoryGame.stripe(a:Int,b:Int,w:Int) {
        rect(a,b,w,12,amber)
        for(i in 0 until w-12 step 20) for(j in 0..3) rect(a+i+j*2,b+9-j*3,9,3,ink)
    }
    private fun FactoryGame.joint(a:Int,b:Int,r:Int) {
        rect(a-r,b-r+5,2*r,2*r-10,ink)
        rect(a-r+5,b-r,2*r-10,2*r,ink)
        rect(a-r+4,b-r+6,2*r-8,2*r-12,orange)
        rect(a-r+7,b-r+3,2*r-14,4,amber)
        rect(a-7,b-7,14,14,ink)
        rect(a-4,b-4,8,8,silver)
    }
    private fun FactoryGame.arm(a:Int,b:Int,c:Int,d:Int,w:Int) {
        val from=Vec(x(a),y(b))
        val to=Vec(x(c),y(d))
        segment(from,to,ink,(w*scale).toInt())
        segment(from,to,orange,((w-7)*scale).toInt())
        segment(from,to,amber,3)
    }
    private fun FactoryGame.spark(a:Int,b:Int,t:Float) {
        val r=12+(6*sin(t*58)).toInt()
        rect(a-r,b-r,2*r,2*r,flash)
        rect(a-4,b-4,8,8,Color.WHITE)
        rect(a-14,b-1,28,2,blue)
        for(i in 0..19) {
            val u=(t*2.7f+i*.173f)%1
            val angle=i*2.4f
            val px=a+(cos(angle)*u*85).toInt()
            val py=b+(sin(angle)*u*77+u*u*27).toInt()
            rect(px,py,if(u<.5f) 6 else 3,3,if(i%3==0) Color.WHITE else amber)
        }
    }

    private fun FactoryGame.floor(t:Float) {
        for(i in -9..21) for(j in -6..12) {
            val a=i*100
            val b=j*100
            rect(a,b,99,99,floor)
            rect(a,b,99,2,edge)
            rect(a+6,b+6,4,4,ink)
            rect(a+90,b+89,4,4,edge)
            if((i*3+j)%5==0) rect(a+36,b+67,21,3,edge)
        }
        for(b in listOf(14,558)) {
            rect(-1000,b,3200,66,ink)
            for(j in 0..2) {
                rect(-1000,b+4+18*j,3200,14,edge)
                rect(-1000,b+6+18*j,3200,3,metal)
            }
            for(a in -800..2000 step 160) block(a,b,20,60,metal)
        }
        for(a in -700..2000 step 200) {
            for(b in listOf(-112,662)) {
                block(a,b,158,105,edge)
                for(i in 0..5) rect(a+18,b+19+i*12,74,6,ink)
                rect(a+111,b+19,22,55,orange)
                rect(a+114,b+80,16,6,mint)
            }
        }
        for(a in -800..1800 step 240) {
            for(b in listOf(-268,808)) {
                for(i in 0..2) {
                    block(a+i*66,b,62,102,rust)
                    stripe(a+i*66+5,b+12,50)
                    for(j in 0..4) rect(a+i*66+12,b+35+j*10,38,5,ink)
                }
            }
        }
        rect(-940,196,3100,265,shadow)
        rect(-940,202,3100,238,ink)
        for(i in -35..76) {
            val a=i*28
            rect(a,213,24,216,edge)
            rect(a+3,214,5,214,metal)
            rect(a+18,214,6,214,floor)
            for(b in listOf(224,402)) rect(a+6,b,12,14,ink)
        }
        for(b in listOf(201,429)) {
            rect(-940,b,3100,9,silver)
            for(i in -34..70) rect(i*42+(t*83%42).toInt(),b,19,9,amber)
        }
        for(a in -800..1950 step 400) {
            stripe(a,183,120)
            stripe(a,445,120)
        }
    }

    private fun FactoryGame.welder(sign:Int,t:Float,reach:Float) {
        val a=600+sign*140
        val b=320+sign*164
        block(a-58,b-39,116,78,metal)
        val tx=600+(sign*(138-86*reach)+sin(t*3)*38*reach).roundToInt()
        val ty=320+sign*(126-61*reach).roundToInt()
        // Two equal links fold outwards as the torch traces the seam.
        val dx=tx-a
        val dy=ty-b
        val len=hypot(dx.toFloat(),dy.toFloat())
        val k=sqrt(max(0f,94*94-len*len/4))/max(1f,len)
        val ex=((a+tx)/2-dy*k).roundToInt()
        val ey=((b+ty)/2+dx*k).roundToInt()
        arm(a,b,ex,ey,38)
        arm(ex,ey,tx,ty,24)
        joint(a,b,29)
        joint(ex,ey,20)
        block(tx-10,ty-10,20,20,metal)
        if(reach>.96f) spark(tx,ty,t)
    }

    private fun FactoryGame.line(t:Float) {
        fun ease(start:Float,end:Float):Float {
            val v=((t-start)/(end-start)).coerceIn(0f,1f)
            return v*v*(3-2*v)
        }
        val travel=ease(1.7f,3.8f)
        val out=ease(11.8f,15f)
        val body=180+(420*travel+870*out).roundToInt()
        val slide=ease(6.7f,8.7f)
        val lift=ease(5.8f,6.7f)-ease(8.7f,9.9f)
        val crane=1020-(420*slide).roundToInt()
        val hook=crane+(8*sin(t*5)*lift).roundToInt()
        val height=(lift*90).roundToInt()
        val press=((ease(.1f,.85f)-ease(1.1f,1.7f))*137).toInt()
        if(follow) offset.x=((600-body)*scale*.61f).coerceIn(-690f,690f)
        floor(t)
        for(i in 0..2) {
            val a=180+i*420
            block(a-144,474,288,65,edge)
            stripe(a-136,481,54)
            rect(a+112,487,15,28,if(i==0 && t<1.7 || i==1 && t in 3.8f..6.6f || i==2 && t in 6f..10f) mint else amber)
            text(listOf("01 / ПРЕСС","02 / СВАРКА","03 / КРАН")[i],x(a),y(508),(13*scale).roundToInt())
        }
        for(a in listOf(26,299,872,1131)) {
            block(a,104,35,354,metal)
            rect(a+10,117,14,326,ink)
            repeat(17) { rect(a+11,124+it*18,12,6,edge) }
        }
        block(884,222,266,196,floor)
        for(i in 0..8) rect(905+i*26,235,8,166,metal)
        rect(body-111,264,224,145,shadow)
        if(t>.85f) tank(chassis,x(body-192),y(212),x(384)-x(0),y(216)-y(0),0f,1.27f)
        else block(body-100,253,200,136,metal)
        block(16,87,328,94,rust)
        block(138,100,84,66,edge)
        for(i in 0..5) rect(147,114+i*7,48,4,ink)
        rect(204,114,8,35,if(press>100) amber else mint)
        for(a in listOf(68,242)) {
            rect(a,166,46,54+press,ink)
            rect(a+5,166,36,54+press,metal)
            rect(a+11,166,8,54+press,silver)
            block(a-12,105,70,83,orange)
        }
        block(39,180+press,282,79,orange)
        for(i in 0..9) {
            rect(57+i*25,195+press,12,30,rust)
            rect(58+i*25,196+press,4,28,amber)
        }
        stripe(46,235+press,268)
        // The two track carriages converge on the hull before welding.
        val gap=((1-ease(2.35f,3.98f))*161).toInt()
        for(i in 0..1) {
            val sign=i*2-1
            val rail=if(t<3.8f) 600 else body
            if(tracks[i].parts.isNotEmpty()) {
                if(gap>0) {
                    block(rail-125,301+sign*(68+gap),250,46,edge)
                    for(j in 0..8) rect(rail-111+j*26,308+sign*(68+gap),8,29,metal)
                }
                tank(tracks[i],x(rail-192),y(212+sign*gap),x(384)-x(0),y(216)-y(0),0f,1.27f,hallLayer=i+2)
            }
        }
        if(t in .8f..1.12f) for(a in listOf(69,291)) spark(a,369,t)
        if(t in 3.8f..6.6f) {
            for(sign in listOf(-1,1)) for(i in 0..7) {
                val a=504+i*27
                rect(a,320+sign*66,14,4,if(i*0.25f+4<t) amber else ink)
            }
        }
        val reach=ease(3.75f,4.35f)-ease(6f,6.65f)
        welder(-1,t,reach)
        welder(1,t,reach)
        val mounted=t>=9.9f
        val upperX=if(mounted) body else hook
        if(turret.parts.isNotEmpty()) {
            if(!mounted) rect(hook-51,282,110,85,shadow)
            tank(turret,x(upperX-192),y(212-height),x(384)-x(0),y(216)-y(0),0f,1.27f,hallLayer=1)
        }
        // Overhead trolley, cable drums and a retracting magnetic lifting yoke.
        block(375,81,816,45,metal)
        rect(387,95,790,15,ink)
        for(i in 0..37) rect(395+i*20,99,10,6,edge)
        val retract=ease(9.9f,10.95f)
        val trolley=crane+(420*ease(11f,14f)).toInt()
        val grab=hook+trolley-crane
        val bottom=276-height-(128*retract).toInt()
        for(sign in listOf(-1,1)) {
            val a=trolley+sign*51
            val b=grab+sign*51
            segment(Vec(x(a),y(117)),Vec(x(b),y(bottom)),ink,(7*scale).toInt())
            segment(Vec(x(a),y(117)),Vec(x(b),y(bottom)),silver,(3*scale).toInt())
            block(b-8,bottom,17,50,orange)
        }
        block(grab-68,bottom-10,136,24,amber)
        stripe(grab-60,bottom-5,120)
        block(trolley-91,74,182,71,orange)
        for(i in -1..1) joint(trolley+i*57,109,22)
        if(t in 10f..11.8f) {
            val a=464+(272*ease(10f,11.8f)).toInt()
            rect(a-18,210,35,220,flash)
            rect(a,210,3,220,mint)
        }
        if(out>0) for(i in 0..9) {
            val u=(t*1.6f+i*.17f)%1
            val r=(6+u*20).toInt()
            rect(body-114-(140*u).toInt(),293+i%2*52-r,2*r,2*r,shadow)
        }
    }

    fun draw(s:Studio,dt:Float)=with(s.g) {
        val live=screen=="assembly"
        if(!live || !paused) elapsed+=dt
        if(elapsed>=15f) {
            elapsed=0f
            if(live) { s.screen="release"; s.production(0f); return@with }
        }
        separate(shop.current)
        line(elapsed)
        box(0,0,1200,64,ink)
        btn(8,5,132,56,"< МИР") { screen="frontier"; paused=false }
        text("ТАНКОВЫЙ ЦЕХ",278,23,17,amber)
        text("ВЫПУЩЕНО "+shop.tanks,278,46,11,silver)
        fun stock(a:Int,label:String,value:Int) {
            text(label,a,19,11,silver)
            text(value.toString(),a,44,16)
        }
        stock(476,"СЛИТКИ",world.plates)
        stock(647,"ШЕСТЕРНИ",world.gears)
        stock(818,"МОТОРЫ",world.engines)
        btn(916,5,130,56,"ЦЕНТР") { reset() }
        btn(1050,5,70,56,"-") { zoom(.82f,Vector2()) }
        btn(1124,5,70,56,"+") { zoom(1.22f,Vector2()) }
        box(0,576,1200,144,ink)
        box(0,576,(1200*elapsed/15).toInt(),4,mint)
        val step=times.indexOfFirst { elapsed<it }
        text((if(live) "ВЫПУСК" else "ПОКАЗ")+" / "+shop.current.name.take(20),222,604,13,amber)
        text("0"+(step+1)+" / "+stops[step],605,604,15,mint)
        text("ТЯНИ КАРТУ / МАСШТАБ ДВУМЯ ПАЛЬЦАМИ",978,604,11,silver)
        if(live) {
            btn(10,631,385,78,if(paused) "ПРОДОЛЖИТЬ" else "ПАУЗА") { paused=!paused }
            btn(406,631,385,78,"СНАЧАЛА") { this@TankHall.start(s) }
            btn(802,631,385,78,"К ГОТОВОМУ ТАНКУ") { paused=false; s.screen="release" }
        } else {
            btn(10,631,176,78,"С НУЛЯ") { s.hull=Hull(); s.step=0; s.lesson=-1f; s.screen="hull" }
            btn(190,631,192,78,"ПО ОБРАЗЦУ") { s.screen="samples" }
            btn(386,631,184,78,"ЧЕРТЕЖИ") { s.screen="plans" }
            btn(574,631,224,78,"КОНСТРУКТОР") { s.open(shop.index) }
            btn(802,631,193,78,"СБОРКА") { s.open(shop.index); s.screen="production"; s.nextPart() }
            btn(999,631,192,78,"АРЕНА") { arena() }
            btn(12,82,150,56,"ВОКСЕЛИ") { screen="voxels" }
        }
    }
}
