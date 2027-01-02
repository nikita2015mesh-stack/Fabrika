package fabrika

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.glutils.FrameBuffer
import com.badlogic.gdx.utils.ScreenUtils
import com.badlogic.gdx.math.Vector2
import kotlin.math.*

/** The same overhead line runs as a preview and as a one-shot release sequence. */
internal class TankHall {
    private var surface:FrameBuffer?=null
    fun dispose() { surface?.dispose(); surface=null }

    // Both resolutions scale by whole numbers in the logical 1200 x 720 viewport.
    private var resolution=600
    private fun FactoryGame.drawPixels(t:Float) {
        val target=surface ?: FrameBuffer(Pixmap.Format.RGBA8888,resolution,resolution*3/5,false).also { surface=it }
        batch.end()
        target.begin()
        ScreenUtils.clear(ink)
        batch.begin()
        plant(t)
        batch.end()
        target.end()
        restoreViewport()
        batch.begin()
        batch.disableBlending()
        batch.color=Color.WHITE
        val image=target.colorBufferTexture
        if(image.magFilter!=Texture.TextureFilter.Nearest)
            image.setFilter(Texture.TextureFilter.Nearest,Texture.TextureFilter.Nearest)
        batch.draw(image,0f,0f,1200f,720f,0f,0f,1f,1f)
        batch.enableBlending()
        signs(t)
    }

    private var scale=.30f
    private val offset=Vector2()
    private var elapsed=4.5f
    private var follow=false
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

    private data class Room(val a:Int,val b:Int,val title:String,val operation:String,val tint:Color)
    private val rooms=listOf(
        Room(-330,-290,"КОНСТРУКТОРСКОЕ БЮРО","СВЕРКА ЧЕРТЕЖА",blue),
        Room(290,-290,"ЗАГОТОВКИ","ПОДАЧА ЛИСТОВ",amber),
        Room(910,-290,"МЕХАНИЧЕСКИЙ ЦЕХ","ОБРАБОТКА КАТКОВ",orange),
        Room(1530,-290,"ХОДОВАЯ","СБОРКА ТРАКОВ",mint),
        Room(1530,930,"МОТОРНЫЙ ЦЕХ","ПРОВЕРКА МОТОРА",amber),
        Room(910,930,"ЛАБОРАТОРИЯ","ПАЙКА ПРИБОРОВ",blue),
        Room(290,930,"БАШЕННЫЙ ЦЕХ","ПРИМЕРКА УЗЛОВ",orange),
        Room(-330,930,"ТЕХКОНТРОЛЬ","СВЕРКА КОМПЛЕКТА",mint)
    )
    private val coat=Color.valueOf("E1F0EA")
    private val skin=Color.valueOf("E7A271")
    private val cyan=Color.valueOf("21657A")
    private val suit=Color.valueOf("42709A")
    private val circuit=Color.valueOf("22644F")
    private val lamp=Color.valueOf("8FFFE024")
    private val stages=rooms.size*3f
    private val duration=stages+15f
    private val tasks=listOf(
        listOf("РАЗМЕТКА КОНТУРА","ПРОВЕРКА УЗЛОВ","СВЕРКА ЧЕРТЕЖА"),
        listOf("ПОДАЧА ЛИСТА","РЕЗКА","ПЕРЕДАЧА НА ПРЕСС"),
        listOf("ЗАЖИМ ЗАГОТОВКИ","ОБТОЧКА","ПРОВЕРКА КАТКА"),
        listOf("УСТАНОВКА КАТКОВ","СОЕДИНЕНИЕ ТРАКОВ","ПРОКРУТКА ЛЕНТЫ"),
        listOf("ОСМОТР МОТОРА","ПРОБНЫЙ ПУСК","ПРОВЕРКА ОБОРОТОВ"),
        listOf("УСТАНОВКА КОНТАКТОВ","ПАЙКА ПЛАТЫ","ПРОВЕРКА СИГНАЛА"),
        listOf("ПОДАЧА БАШНИ","ЦЕНТРОВКА","ПРОВЕРКА ПОСАДКИ"),
        listOf("ПРИЕМКА УЗЛОВ","СКАНИРОВАНИЕ","ПЕРЕДАЧА В СБОРКУ")
    )
    private var selected=-1
    private val overview get()=scale<.44f

    private fun focus(a:Int,b:Int,zoom:Float) {
        follow=false
        scale=zoom
        offset.set((600-a)*scale,(320-b)*scale)
        limit()
    }

    private fun FactoryGame.disc(a:Int,b:Int,r:Int,c:Color) {
        val n=max(1,r/5)
        for(j in -r until r step n) {
            val w=sqrt(max(0f,(r*r-j*j).toFloat())).roundToInt()
            rect(a-w,b+j,w*2,n,c)
        }
    }

    private fun FactoryGame.rotor(a:Int,b:Int,r:Int,angle:Float) {
        disc(a+4,b+7,r+2,shadow)
        disc(a,b,r,ink)
        disc(a,b,r-4,metal)
        disc(a,b,r-9,floor)
        for(i in 0..7) {
            val u=angle+i*.7854f
            val dx=(cos(u)*(r-8)).toInt()
            val dy=(sin(u)*(r-8)).toInt()
            segment(Vec(x(a),y(b)),Vec(x(a+dx),y(b+dy)),silver,max(1,(scale*r*.14f).toInt()))
        }
        disc(a,b,r/3,ink)
        disc(a,b,r/5,amber)
    }

    // Shoulders and elbows stay attached while the hands work over the bench.
    private fun FactoryGame.worker(a:Int,b:Int,t:Float,lab:Boolean,sign:Int=1) {
        val cloth=if(lab) coat else suit
        val bob=(sin(t*3)*2).roundToInt()
        disc(a+6,b+8,26,shadow)
        for(side in listOf(-1,1)) {
            val hip=a+side*10
            rect(hip-6,b+sign*16-7,13,16,ink)
            val elbow=a+side*29
            val wrist=a+side*12+(sin(t*3+side)*8).roundToInt()
            val wy=b-sign*(44+(cos(t*4+side)*7).toInt())
            val e=Vec(x(elbow),y(b-18*sign))
            for(pass in 0..1) {
                val w=max(1,((16-5*pass)*scale).toInt())
                val c=if(pass==0) ink else cloth
                segment(Vec(x(a+side*13),y(b)),e,c,w)
                segment(e,Vec(x(wrist),y(wy)),c,w)
            }
            rect(wrist-5,wy-5,11,11,skin)
            if(side>0) {
                rect(wrist-2,wy-9*sign-7,5,16,silver)
                rect(wrist-3,wy-5,7,9,orange)
            }
        }
        rect(a-22,b-14,44,32,ink)
        rect(a-19,b-12,38,27,cloth)
        rect(a-15,b+5,30,4,if(lab) silver else metal)
        rect(a+10,b-6,7,10,mint)
        val h=b-9*sign+bob
        disc(a,h,16,ink)
        disc(a,h,13,skin)
        rect(a-13,h-8*sign-3,26,6,ink)
        rect(a-10,h-8*sign-2,8,3,blue)
        rect(a+2,h-8*sign-2,8,3,blue)
        if(lab) {
            disc(a,h+5*sign,12,floor)
            rect(a-9,h+5*sign-3,6,6,metal)
            rect(a-4,h+8*sign-2,10,5,edge)
            rect(a-14,h-3,4,8,silver)
            rect(a+10,h-3,4,8,silver)
        } else {
            disc(a,h+4*sign,13,orange)
            disc(a-2,h+5*sign,10,amber)
            rect(a-15,h-5*sign-2,30,5,orange)
            rect(a-3,h+4*sign-8,5,16,coat)
        }
    }

    private fun FactoryGame.console(a:Int,b:Int,t:Float) {
        block(a,b,100,70,metal)
        rect(a+9,b+9,82,42,ink)
        for(i in 0..17) {
            val v=(sin(i*.7f+t*4)*10).toInt()
            rect(a+14+4*i,b+29+v,4,4,mint)
        }
        for(i in 0..4) rect(a+11+i*15,b+55,9,6,if(i==t.toInt()%5) amber else blue)
    }

    private fun FactoryGame.room(index:Int,t:Float) {
        val room=rooms[index]
        val a=room.a
        val b=room.b
        if(x(a+312)<0 || x(a-312)>1200 || y(b+270)<64 || y(b-270)>576) return
        val accent=room.tint
        block(a-298,b-246,596,492,edge)
        rect(a-282,b-230,564,458,ink)
        for(i in 0..7) for(j in 0..5) {
            val left=a-280+i*70
            val top=b-194+j*70
            rect(left,top,69,69,if(index==0 || index==5) edge else floor)
            rect(left+4,top+4,3,3,metal)
        }
        rect(a-279,b-229,558,5,accent)

        for(side in listOf(-1,1)) {
            val u=a+side*245
            block(u-27,b-160,54,257,metal)
            for(i in 0..5) {
                rect(u-19,b-146+i*39,38,29,ink)
                rect(u-16,b-144+i*39,32,20,if((i+index)%3==0) rust else edge)
                rect(u-12,b-140+i*39,15,4,accent)
            }
            stripe(u-30,b+140,60)
            rect(u-20,b+179,40,9,accent)
            rect(u-32,b+165,64,33,lamp)
        }
        val u=(t%3f)/3f
        val v=sin(t*2.094395f)
        val active=elapsed<stages && (elapsed/3).toInt()==index
        if(active) {
            rect(a-170,b+204,340,6,ink)
            rect(a-170,b+204,(340*(elapsed%3)/3).toInt(),6,mint)
        }
        when(index) {
            0 -> {
                block(a-196,b-104,392,190,metal)
                rect(a-171,b-88,342,153,cyan)
                for(i in 0..20) rect(a-160+16*i,b-84,1,145,edge)
                for(i in 0..8) rect(a-163,b-80+i*16,326,1,edge)
                // Project the actual plan onto the drafting sheet.
                val parts=source!!.parts
                val extent=parts.maxOfOrNull { max(abs(it.x)+it.l/2,2*abs(it.y)+it.w) } ?: 1
                val ratio=min(2f,143f/max(1,extent))
                for(part in parts) {
                    val w=max(2,(part.l*ratio).toInt())
                    val h=max(2,(part.w*ratio).toInt())
                    val left=a+(part.x*ratio).toInt()-w/2
                    val top=b-10+(part.y*ratio).toInt()-h/2
                    rect(left,top,w,2,blue)
                    rect(left,top+h,w,2,blue)
                    rect(left,top,2,h,blue)
                    rect(left+w,top,2,h,blue)
                }
                rect(a-148+(u*296).toInt(),b-85,3,145,coat)
                console(a-191,b-178,t)
                worker(a-67,b+91,t,true)
                worker(a+55,b-112,t+1,true,-1)
            }
            1 -> {
                block(a-183,b-100,366,199,edge)
                for(i in 0..10) rect(a-163+i*30,b-82,14,164,metal)
                for(i in 0..3) block(a-190+i*5,b-75-i*5,145,152,metal)
                block(a-115+(u*155).toInt(),b-70,136,140,silver)
                block(a+27,b-155,58,298,rust)
                val head=b+(v*73).toInt()
                block(a+10,head-25,87,50,orange)
                stripe(a+15,head-20,77)
                spark(a+10,head,t)
                worker(a-122,b+141,t,false)
            }
            2 -> {
                block(a-195,b-113,390,219,edge)
                for(i in 0..2) rect(a-176,b-68+i*64,345,12,silver)
                rotor(a-55,b,86,t*2)
                block(a+99,b-80,80,164,orange)
                val tool=a+18+(u*63).toInt()
                rect(tool,b-11,a+128-tool,22,silver)
                if(u<.27f) spark(tool,b,t)
                console(a-165,b-171,t)
                worker(a+49,b+147,t,false)
            }
            3 -> {
                block(a-205,b-90,410,178,edge)
                for(i in 0..4) rotor(a-146+i*73,b,36,t*1.6f)
                for(sign in listOf(-1,1)) for(i in 0..13) {
                    val left=a-169+i*24+sign*(u*24).toInt()
                    rect(left,b+sign*47-12,22,25,ink)
                    rect(left+2,b+sign*47-10,18,18,metal)
                    rect(left+8,b+sign*47-6,6,11,silver)
                }
                worker(a-92,b+104,t,false)
                worker(a+93,b-105,t+2,false,-1)
                stripe(a-185,b+157,370)
            }
            4 -> {
                block(a-182,b-102,364,214,edge)
                val count=(source!!.parts.firstOrNull { it.k==Kind.Мотор }?.cylinders ?: 4).coerceIn(2,8)
                for(i in 0 until count) {
                    val px=a-126+i*252/count
                    val w=238/count
                    rect(px,b-70,w,143,ink)
                    val py=b+(sin(t*6+i*2)*37).toInt()
                    rect(px+w/2-5,py,10,b+83-py,orange)
                    rect(px+3,py-22,w-6,38,metal)
                    rect(px+3,py-19,w-6,6,silver)
                }
                rect(a-154,b+78,312,10,amber)
                rotor(a+145,b+81,39,t*4)
                worker(a-70,b-129,t,false,-1)
                console(a+83,b-165,t)
            }
            5 -> {
                block(a-193,b-127,386,224,metal)
                for(side in listOf(-1,1)) {
                    val px=a+side*90
                    console(px-51,b-111,t+side)
                    rect(px-72,b-19,144,99,circuit)
                    for(i in 0..7) {
                        rect(px-61+i*16,b-12,3,81,amber)
                        rect(px-66+i*16,b+3+i%3*21,12,10,silver)
                    }
                    rect(px-25,b+5,50,41,ink)
                    rect(px-14,b+15,29,18,edge)
                    val time=t+side
                    worker(px,b+103,time,true)
                    val tip=px+12+(sin(time*3+1)*8).toInt()
                    rect(tip-4,b+42,8,8,if(sin(time*8)>0) blue else amber)
                    for(i in 1..4) {
                        val h=(t*26+i*7)%29
                        rect(tip+(sin(h*.2f)*6).toInt(),b+39-h.toInt(),5,5,flash)
                    }
                }
                block(a-32,b-183,64,61,edge)
                rotor(a,b-154,24,t*3)
            }
            6 -> {
                rotor(a,b,112,t*.48f)
                if(turret.parts.isNotEmpty())
                    tank(turret,x(a-192),y(b-108),x(384)-x(0),y(216)-y(0),0f,1.27f,hallLayer=1)
                for(sign in listOf(-1,1)) {
                    block(a+sign*163-35,b-71,70,142,orange)
                    val tip=a+sign*(69+(v*16).toInt())
                    arm(a+sign*162,b,tip,b+sign*24,23)
                    joint(a+sign*162,b,24)
                    joint(tip,b+sign*24,13)
                }
                worker(a,b+157,t,false)
            }
            7 -> {
                block(a-199,b-101,398,202,edge)
                for(i in -1..1) {
                    val px=a+115*i
                    block(px-51,b-68,102,136,metal)
                    rotor(px,b-6,41,t*.45f)
                    rect(px-31,b+46,62,7,if(i+1<u*3) mint else amber)
                }
                val scan=a-176+(352*u).toInt()
                rect(scan-12,b-92,24,181,flash)
                rect(scan,b-92,3,181,mint)
                console(a-174,b-175,t)
                worker(a+88,b+132,t,true)
            }
        }

    }

    private fun navigate(a:Int,b:Int,preview:Boolean) {
        val room=rooms.indexOfFirst { abs(it.a-a)<300 && abs(it.b-b)<248 }
        if(room>=0) {
            selected=room
            if(preview) elapsed=room*3f
            focus(rooms[room].a,rooms[room].b,1f)
        } else if(b in 60..560) {
            selected=-1
            val bay=((a-180)/420f).roundToInt().coerceIn(0,2)
            if(preview) elapsed=stages+when(bay) { 0 -> 0f; 1 -> 3.8f; else -> 6.5f }
            focus(180+bay*420,320,1f)
        }
    }

    private fun FactoryGame.route(t:Float) {
        // Two crossing service lanes connect the side bays with the main line.
        for(side in listOf(-1,1)) {
            val a=600+side*930
            rect(a-69,-108,138,876,ink)
            for(i in 0..1) {
                val left=a-48+i*89
                rect(left,-108,8,876,metal)
                for(j in 0..31) rect(left-3,-108+j*27,14,6,edge)
            }
            val b=320+(cos(t*.65f)*344*side).roundToInt()
            block(a-58,b-72,116,144,orange)
            stripe(a-54,b-63,108)
            block(a-48,b-43,96,98,edge)
            rotor(a,b,37,0f)
            rect(a-40,b+58,78,6,mint)
        }
    }

    private fun FactoryGame.plant(t:Float) {
        if(follow) {
            val stage=(t/3).toInt()
            if(t<stages+1) {
                val from=rooms[(stage-1).coerceIn(0,rooms.lastIndex)]
                val to=rooms.getOrNull(stage)
                val u=(t%3).coerceAtMost(1f)
                val k=u*u*(3-2*u)
                offset.set((600-from.a-((to?.a ?: 344)-from.a)*k)*scale,
                    (320-from.b-((to?.b ?: 320)-from.b)*k)*scale)
            } else {
                val u=((t-stages-1.7f)/2.1f).coerceIn(0f,1f)
                val v=((t-stages-11.8f)/3.2f).coerceIn(0f,1f)
                offset.set((256*(1-u*u*(3-2*u))-530*v*v*(3-2*v))*scale,0f)
            }
        }
        floor(t)
        val time=if(t<stages) (t+6f)%15f else t-stages
        if(y(630)>60 && y(10)<580) line(time)
        route(t)
        for(i in rooms.indices) room(i,t)
    }

    private fun FactoryGame.signs(t:Float) {
        if(!overview) {
            for((i,r) in rooms.withIndex()) {
                val size=if(scale<.8f) 10 else if(scale<1.5f) 12 else 18
                text("0${i+1} / "+r.title,x(r.a),y(r.b-210),size,r.tint)
                text(r.operation,x(r.a),y(r.b+184),size,silver)
            }
            for(i in 0..2) text(listOf("01 / ПРЕСС","02 / СВАРКА","03 / КРАН")[i],
                x(180+i*420),y(508),if(scale<.86f) 9 else 12)
        } else {
            fun tag(a:Int,b:Int,label:String,c:Color,half:Int=84) {
                val left=x(a)
                val top=y(b)
                box(left-half,top-13,2*half,26,ink)
                box(left-half,top+11,2*half,3,c)
                text(label,left,top,if(label.length>14) 10 else 11,Color.WHITE)
            }
            for((i,r) in rooms.withIndex()) {
                tag(r.a,r.b+173,when(i) { 0 -> "КБ / ЧЕРТЕЖИ"; 2 -> "МЕХАНИЧЕСКИЙ"; else -> r.title },r.tint)
                if(i==(t/3).toInt()) {
                    val left=x(r.a-287)
                    val w=x(r.a+287)-left
                    box(left,y(r.b-238),w,4,mint)
                    box(left,y(r.b-238),4,y(r.b+235)-y(r.b-238),mint)
                    box(left+w-4,y(r.b-238),4,y(r.b+235)-y(r.b-238),mint)
                }
            }
            tag(180,505,"ПРЕСС",amber,54)
            tag(600,505,"СВАРКА",orange,54)
            tag(1020,505,"КРАН",mint,54)
        }
    }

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

    private fun reset() { selected=-1; follow=true; scale=1f; offset.setZero() }
    fun start(s:Studio) {
        elapsed=0f
        paused=false
        reset()
        s.center()
        s.screen="assembly"
    }
    private fun limit() {
        val dx=950*scale
        val dy=680*scale
        offset.x=offset.x.coerceIn(-dx,dx)
        offset.y=offset.y.coerceIn(-dy,dy)
    }
    fun zoom(f:Float,delta:Vector2,anchor:Vector2?=null) {
        val old=scale
        scale=(scale*f).coerceIn(.30f,2.4f)
        if(anchor!=null) {
            follow=false
            val point=anchor.cpy().sub(600f,320f)
            offset.sub(point).scl(scale/old).add(point)
        } else offset.scl(scale/old)
        offset.add(delta)
        limit()
    }
    fun down(s:Studio,p:Vector2) {
        val start=offset.cpy()
        if(p.y !in 64f..576f) return
        var moved=false
        s.finish={ v ->
            if(!moved && v.dst(p)<8) navigate((600+(v.x-600-offset.x)/scale).toInt(),(320+(v.y-320-offset.y)/scale).toInt(),s.screen=="garage")
        }
        s.motion=drag@{ v ->
            if(!moved && v.dst(p)<8) return@drag
            moved=true
            selected=-1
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
        for(i in -24..35) for(j in -14..19) {
            val a=i*100
            val b=j*100
            if(x(a+100)<0 || x(a)>1200 || y(b+100)<64 || y(b)>576) continue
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
            for(i in -22..50) rect(i*42+(t*83%42).toInt(),b,19,9,amber)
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
        for(i in 0..2) {
            val a=180+i*420
            block(a-144,474,288,65,edge)
            stripe(a-136,481,54)
            rect(a+112,487,15,28,if(i==0 && t<1.7 || i==1 && t in 3.8f..6.6f || i==2 && t in 6f..10f) mint else amber)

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
            val px=body-114-(140*u).toInt()
            val py=293+i%2*52+(sin(u*6+i)*9).toInt()
            disc(px,py,r,shadow)
            disc(px-r/2,py-r/2,r/2,shadow)
            rect(px-r/2,py-r/2,r,4,edge)
        }
    }

    fun draw(s:Studio,dt:Float)=with(s.g) {
        val live=screen=="assembly"
        if(!live || !paused) elapsed+=dt
        if(elapsed>=duration) {
            elapsed=0f
            if(live) { s.screen="release"; s.production(0f); return@with }
        }
        if(surface==null) resolution=if(displayPrefs.getBoolean("fullHall",false)) 1200 else 600
        separate(shop.current)
        drawPixels(elapsed)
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
        box(0,576,(1200*elapsed/duration).toInt(),4,mint)
        val step=times.indexOfFirst { elapsed-stages<it }
        text((if(live) "ВЫПУСК" else "ПОКАЗ")+" / "+shop.current.name.take(20),222,604,13,amber)
        val stage=(elapsed/3).toInt()
        val viewed=if(selected>=0) selected else stage
        val operation=tasks.getOrNull(viewed)?.get(elapsed.toInt()%3) ?: stops[step]
        text(operation,600,604,14,mint)
        text(if(overview) "КОСНИСЬ ЦЕХА ДЛЯ ПЕРЕХОДА" else "ТЯНИ КАРТУ / МАСШТАБ ДВУМЯ ПАЛЬЦАМИ",978,604,11,silver)
        btn(1032,141,155,56,"${resolution}X${resolution*3/5}") {
            displayPrefs.putBoolean("fullHall",resolution==600).flush()
            this@TankHall.dispose()
        }
        btn(1032,80,155,56,if(overview) "К СБОРКЕ" else "ПЛАН") {
            if(overview) reset() else { selected=-1; focus(600,320,.30f) }
        }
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
