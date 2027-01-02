package fabrika

import com.badlogic.gdx.graphics.*
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.PixmapTextureData
import kotlin.math.*

/** Interpolate the four neighbouring tile centres, keeping the simulation grid intact. */
internal class Landscape {
    private val pixels=Pixmap(16*32,64,Pixmap.Format.RGBA8888)
    private val texture:Texture
    init {
        pixels.setBlending(Pixmap.Blending.None)
        for(mask in 0..15) for(y in 0..31) for(x in 0..31) {
            val u=(x+.5f)/32
            val v=(y+.5f)/32
            fun edge(bit:Int)=(mask shr bit and 1)*(1-u)+(mask shr (bit+1) and 1)*u
            val coverage=edge(0)*(1-v)+edge(2)*v
            val noise=sin(u*12.566f)*sin(v*18.85f)*.03f
            val depth=coverage+noise
            val ripple=sin(v*31.416f+sin(u*6.283f)*1.5f)+cos(u*12.566f)
            val water=when {
                depth<.34f -> 0
                depth<.39f -> 0x756042
                depth<.45f -> 0xcaa569
                depth<.49f -> 0xf2da90
                depth<.53f -> 0x9de6c8
                depth<.65f -> 0x379f99
                depth<.79f -> 0x257d88
                ripple>1.65f -> 0x3f959d
                ripple>0f -> 0x206a7e
                else -> 0x1b6079
            }
            if(water!=0) pixels.drawPixel(mask*32+x,y,(water shl 8) or 255)
            val alpha=(255*(coverage*1.5f+noise)).toInt().coerceIn(0,255)
            pixels.drawPixel(mask*32+x,32+y,0x09161f00 or alpha)
        }
        texture=Texture(PixmapTextureData(pixels,pixels.format,false,false,true))
    }
    fun draw(batch:SpriteBatch,sim:Frontier,x:Int,y:Int,left:Int,top:Int,w:Int,h:Int,fog:Boolean) {
        fun sample(a:Int,b:Int):Int {
            val i=b.coerceIn(0,255)*256+a.coerceIn(0,255)
            return if(if(fog) !sim.seen[i] else sim.seen[i] && sim.terrain[i]==Frontier.WATER) 1 else 0
        }
        val mask=sample(x,y)+2*sample(x+1,y)+4*sample(x,y+1)+8*sample(x+1,y+1)
        if(mask==0 || fog && mask==15) return
        batch.color=Color.WHITE
        batch.draw(texture,left.toFloat(),720f-top-h,w.toFloat(),h.toFloat(),mask*32,if(fog) 32 else 0,32,32,false,false)
    }
    fun dispose()=texture.dispose()
}
