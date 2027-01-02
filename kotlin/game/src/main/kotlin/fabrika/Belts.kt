package fabrika

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.*
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.PixmapTextureData
import kotlin.math.*

internal class Belts {
    // Keep procedural pixels for context restoration on Android.
    private val source=Pixmap(Gdx.files.internal("atlas.png"))
    private val images=mutableListOf<Pixmap>()
    private fun texture(p:Pixmap):Texture {
        images+=p
        return Texture(PixmapTextureData(p,p.format,false,false,true))
    }
    private fun build(curve:Boolean):Texture {
        val out=Pixmap(305,305,Pixmap.Format.RGBA8888)
        out.setBlending(Pixmap.Blending.None)
        for(y in 0..304) for(x in 0..304) {
            val u=304.5f-x
            val v=304.5f-y
            val r=if(curve) hypot(u,v) else v
            val row=(313.5f-r).roundToInt()
            val col=if(curve) (atan2(v,u)*610/PI).toInt() else x
            if(row in 60..263) out.drawPixel(x,y,source.getPixel(317+col,4+row))
        }
        return texture(out)
    }
    private val straight=build(false)
    private val bend=build(true)
    private val rock:Texture
    private val tint=listOf("FFFFFF","FFFFFF","6CFF9E","D594FF","FFD700","00FFFF","C0C0C0","ADD8E6","FF7F50","F0E68C","4682B4","D2B48C","DDA0DD","FA8072","AFEEEE","90EE90","FFD700","00FA9A","F0E68C","B0C4DE","FFA07A","40E0D0",
        "ff915a","73758d","9affff","ff6350","99c5fa","ad9bc3","d4e682","ff9ccc","ffcb32",
        "fa7241","877272","66f9fa","d7e6ff","728ada","ba93dc","d5eb53","ff76b5","ffe27a",
        "ffb981","9c897d","85ecff","b8d5ff","7494e3","ac91cb","c6f497","fa83d9","ffda57",
        "ffaa65","85fff1","b1bdff","baff84").map(Color::valueOf)
    fun color(m:Int)=tint[m]
    init {
        source.dispose()
        val pixels=Pixmap(14,11,Pixmap.Format.RGBA8888)
        val colors=listOf("00000000","090C1E","262D4B","475379","7A8CB7","B7CAF0","F2F8FF").map { Color.rgba8888(Color.valueOf(it)) }
        listOf(".....111111...","...116666541..","..16555554431.",".165555444331.",".1555444433321",
            "15444444333321","14433334333221","13333323432221",".123322232221.","..1222222211..","...1111111...."
        ).forEachIndexed { y,row -> row.forEachIndexed { x,c -> pixels.drawPixel(x,y,colors[c.digitToIntOrNull()?:0]) } }
        rock=texture(pixels)
    }
    fun draw(batch:SpriteBatch,x:Int,y:Int,d:Int,curve:Int,size:Int=96) {
        batch.color=Color.WHITE
        val r=size*.5f
        batch.draw(if(curve==0) straight else bend,x-r,720-y-r,r,r,size.toFloat(),size.toFloat(),1f,1f,-90f*d,
            0,0,305,305,false,curve<0)
    }
    fun loads(batch:SpriteBatch,f:Factory,land:Int,scroll:Int,phase:Float) {
        for(i in land*50 until land*50+50) {
            if(f.cargo[i]==0 || !Factory.rotary(f.kind[i])) continue
            load(batch,f,i,68+i%10*96+land*FactoryMap.WIDTH-scroll,592-i%50/10*96,96,phase)
        }
    }
    fun load(batch:SpriteBatch,f:Factory,i:Int,cx:Int,cy:Int,size:Int,phase:Float) {
        val t=if(f.waiting[i]) 1f else phase
        val curve=f.curve(i)
        val a=t*PI.toFloat()/2
        val dx=if(curve==0) 96*t-48 else 48*(1-cos(a))
        val dy=curve*48*(1-sin(a))
        val p=Shape.rotate(Vec(dx,dy),90*f.dir[i])
        val s=size/96f
        val x=cx+p.x*s
        val y=cy-p.y*s
        batch.color=tint[f.material[i]]
        batch.draw(rock,x-4*s,y,16*s,13*s)
        batch.draw(rock,x-14*s,y-7*s,20*s,16*s)
        batch.draw(rock,x,y-10*s,12*s,10*s)
        if(f.cargo[i]>1) batch.draw(rock,x-12*s,y-13*s,11*s,8*s)
    }
    fun dispose() {
        straight.dispose(); bend.dispose(); rock.dispose()
        images.forEach { it.dispose() }
    }
}
