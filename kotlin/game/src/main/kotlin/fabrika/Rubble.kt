package fabrika

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.Texture
import kotlin.math.*
import kotlin.random.Random

internal class Rubble {
    private val random=Random(73)
    private val stone=listOf("925941","c4875f","714537","bf9a76","60483b","dbb28a").map { Color.valueOf(it) }
    private val shadow=Color.valueOf("38251f")
    private class Piece(var x:Float,var y:Float,var z:Float,var vx:Float,var vy:Float,var vz:Float,
                        var age:Float,val size:Float,val spin:Float,val color:Color)
    private val pieces=ArrayDeque<Piece>()
    private class Burst(val origin:CityPoint,val base:Float,var age:Float=0f)
    private val bursts=ArrayDeque<Burst>()
    private val blast=Blast()
    private var plume:Texture?=null
    private val spark=Color.valueOf("ffde83")
    private val ember=Color.valueOf("ff751c")
    private fun cloud():Texture {
        val pix=Pixmap(48,48,Pixmap.Format.RGBA8888)
        pix.setBlending(Pixmap.Blending.None)
        for(y in 0..47) for(x in 0..47) {
            val u=(x-23.5f)/24
            val v=(y-23.5f)/24
            val noise=sin(9*u+sin(11*v))*cos(8*v+cos(6*u))+.42f*sin(21*u+15*v)
            val a=((1-u*u-v*v)*1.25f+noise*.24f-.22f).coerceIn(0f,1f)
            pix.drawPixel(x,y,0xffffff00.toInt() or (a*a*255).toInt())
        }
        return Texture(pix).also { pix.dispose() }
    }
    fun dispose() { plume?.dispose(); plume=null }
    fun clear() { pieces.clear(); bursts.clear() }
    fun emit(chips:MutableList<Masonry.Chip>,origin:CityPoint) {
        if(bursts.size>=8) bursts.removeFirst()
        bursts.add(Burst(origin,if(chips.isEmpty()) .12f else 1.25f))
        for(c in chips) repeat(4) { i ->
            val speed=if(i==0) 1.5f else 3.6f
            val delay=if(i==0 && c.z>1.3f) random.nextFloat()*.32f else random.nextFloat()*.055f
            fun spread()=speed*(random.nextFloat()-.5f)
            if(pieces.size>=480) pieces.removeFirst()
            pieces.add(Piece(c.x,c.y,c.z,c.nx*speed+spread(),c.ny*speed+spread(),
                .7f+spread(),-delay,if(i==0) .13f+random.nextFloat()*.1f else .025f+random.nextFloat()*.055f,
                spread()*510,stone.random(random)))
        }
        chips.clear()
    }
    fun step(dt:Float) {
        for(b in bursts) b.age+=dt
        while(bursts.isNotEmpty() && bursts.first().age>=3.6f) bursts.removeFirst()
        for(p in pieces) {
            p.age+=dt
            if(p.age<0 || p.vz==0f && p.z==0f) continue
            val t=min(dt,p.age)
            p.x+=p.vx*t
            p.y+=p.vy*t
            p.z+=p.vz*t-4.905f*t*t
            p.vz-=9.81f*t
            if(p.z<=0) {
                p.z=0f
                p.vz=if(p.vz < -1f) -p.vz*.28f else 0f
                p.vx*=.42f
                p.vy*=.42f
            }
        }
        while(pieces.isNotEmpty() && pieces.first().age>14f) pieces.removeFirst()
    }
    fun draw(g:FactoryGame,eye:CityPoint,f:CityPoint,right:CityPoint,height:Float,map:Streets) {
        for(b in bursts) {
            val delta=b.origin-eye
            val d=delta.dot(f)
            if(d<1f || abs(delta.dot(right))>d || !map.clear(eye,b.origin-f*.12f)) continue
            val scale=720f/d
            val x=600+780*delta.dot(right)/d
            val y=257+scale*(height-b.base)
            val t=b.age
            val tex=plume ?: cloud().also { plume=it }
            fun puff(dx:Float,rise:Float,size:Float,angle:Float) {
                val w=size*scale
                g.batch.draw(tex,x+dx*scale-w/2,720-y+rise*scale-w/2,w/2,w/2,w,w,1f,1f,angle,0,0,48,48,false,false)
            }
            if(t<1.25f) {
                blast.project(t,b.base,d,delta.dot(right),f,right)
                for(p in blast.puffs) {
                    if(p.depth<1f) continue
                    if(p.dust) {
                        g.batch.setColor(.7f,.55f,.42f,.5f*(1-t/1.25f))
                    } else {
                        val heat=1-t/(.38f+.045f*(p.index%5))
                        if(heat<=0) continue
                        g.batch.setColor(.52f+.48f*heat,.12f+.69f*heat*heat,.045f+.27f*heat*heat,heat)
                    }
                    val w=p.size*720/p.depth
                    val h=if(p.dust) w*.55f else w
                    val px=600+780*p.side/p.depth
                    val py=720-257-720*(height-p.z)/p.depth
                    g.batch.draw(tex,px-w/2,py-h/2,w/2,h/2,w,h,1f,1f,
                        if(p.dust) 0f else p.index*73f+t*65,0,0,48,48,false,false)
                }
            }
            for(i in 10..25) {
                val a=t-i*.025f
                if(a<0) break
                val life=a/2.9f
                if(life>=1) continue
                val spread=1-exp(-a*4)
                val dx=sin(i*4.8f)*spread*.62f+a*.28f
                val rise=a*(.78f+i%5*.18f)
                val c=.19f+.32f*life+i%4*.045f
                g.batch.setColor(c,c*.95f,c*.91f,.6f*(1-life)*(1-life))
                puff(dx,rise,.48f+spread*.63f+life*1.35f,i*73f+a*(if(i%2==0) 37 else -31))
            }
            if(t<.36f) {
                val fade=1-t/.36f
                g.batch.setColor(1f,.35f,.04f,fade)
                puff(0f,.12f,2.4f,30f+t*80)
                g.batch.setColor(1f,.9f,.53f,fade)
                puff(0f,.1f,1.35f*fade,0f)
                for(i in 0..27) {
                    val v=(t+.015f)*(2+i%7)
                    val dx=cos(i*7f)*v
                    val dz=sin(i*7f)*v+2*t-5*t*t
                    if(dz < -b.base) continue
                    g.shard(x+dx*scale,y-dz*scale,scale*.32f*fade,2f,i*7f*57.296f,if(i%2==0) spark else ember)
                }
            }
            g.batch.color=Color.WHITE
        }
        for(p in pieces) {
            val delta=CityPoint(p.x,p.y)-eye
            val d=delta.dot(f)
            if(d<1 || abs(delta.dot(right))>d*.8f) continue
            if(!map.clear(eye,CityPoint(p.x,p.y))) continue
            val w=p.size*780/d
            val x=600+780*delta.dot(right)/d
            val y=257+708*(height-p.z)/d-w*.3f
            val angle=if(p.z==0f) p.spin%18 else p.spin*max(0f,p.age)
            g.shard(x,y+w*.16f,w,w*.69f,angle,shadow)
            g.shard(x,y,w,w*.58f,angle,p.color)
        }
    }
}
