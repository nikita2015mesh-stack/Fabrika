package fabrika

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import kotlin.math.*

/** Render the 3D street view once per camera change, nearest-neighbour scaled. */
internal class CityBackdrop {
    private val pixels = Pixmap(280,185,Pixmap.Format.RGBA8888).apply { setBlending(Pixmap.Blending.None) }
    private val texture = Texture(pixels)
    private var lastEye: CityPoint? = null
    private var lastForward: CityPoint? = null
    private var lastMap:Streets?=null
    private var revision=-1
    private var markRevision=-1
    private val ink = 0x0d1922
    private val haze = 0xa4b8be
    private val sky = IntArray(185) { mixVoxel(0x5c98bc,0xeedeb8,min(1f,it/70f)) }

    fun draw(batch: SpriteBatch, streets:Streets, marks:TrackMarks, eye: CityPoint, forward: CityPoint, right: CityPoint, height: Float) {
        if (lastMap!==streets || revision!=streets.revision || markRevision!=marks.revision || lastEye != eye || lastForward != forward) {
            for (x in 0 until 280) {
                val ray = forward + right*((x-140)/182f)
                var z = .04f
                while (z < 74 && streets.masonry.mask(eye.x+ray.x*z,eye.y+ray.y*z)==0) z += .18f
                if (z > .18f) {
                    z -= .18f
                    while (z < 74 && streets.masonry.mask(eye.x+ray.x*z,eye.y+ray.y*z)==0) z += .045f
                }
                val hit = eye + ray*z
                val vertical = abs(hit.x*2-round(hit.x*2)) < abs(hit.y*2-round(hit.y*2))
                val mask=streets.masonry.mask(hit.x,hit.y)
                val u = if (vertical) hit.y else hit.x
                val id = (hit.x/12).toInt()*7 + (hit.y/12).toInt()
                val roof = if (hit.x<1 || hit.y<1 || hit.x>=51 || hit.y>=51) 2 else 5+id%4
                var wall = when (id%3) { 0 -> 0xa37d5e; 1 -> 0xa0a699; else -> 0xbe9e79 }
                if (vertical) wall = mixVoxel(wall,ink,.27f)
                val fog = min(.7f,z*.012f)
                val shade = mixVoxel(mixVoxel(wall,ink,.5f),haze,fog)
                val mortar = mixVoxel(mixVoxel(wall,ink,.13f),haze,fog)
                wall = mixVoxel(wall,haze,fog)
                val glass = mixVoxel(0x324850,haze,fog)
                val frame = mixVoxel(ink,haze,fog)
                val a = u%1.75f
                for (y in 0 until 185) {
                    val h = height+(66-y)*z/182
                    val color = when {
                        h > roof -> if (y<34 && ((x+3)/28+y/6)%8==3) 0xd1dedd else sky[y]
                        h >= 0 -> {
                            val b = h%2.1f
                            when {
                                h<8 && mask and (1 shl (h*4).toInt())==0 ->
                                    opening(streets.masonry,eye,ray,z,height,(66-y)/182f)
                                h > roof-.26f || h<.18f || b<.09f -> shade
                                a>.36f && a<1.32f && b>.54f && b<1.76f -> when {
                                    b<.6f -> 0xd3d3d3
                                    a<.45f || a>1.23f || b<.68f -> frame
                                    a>.8f && a<.91f || b>1.17f && b<1.25f -> wall
                                    else -> glass
                                }
                                (h*16).toInt()%5 == 0 -> mortar
                                else -> wall
                            }
                        }
                        else -> {
                            val dist = height*182/(y-66)
                            val wx=eye.x+ray.x*dist
                            val wy=eye.y+ray.y*dist
                            if(streets.depth(wx,wy)>0) crater(streets,eye,ray,dist,height,z)
                            else {
                                val base=ground(wx,wy)
                                val shade=marks.shade(wx,wy)
                                if(shade>0f) mixVoxel(base,ink,shade) else base
                            }
                        }
                    }
                    pixels.drawPixel(x,y,(color shl 8) or 255)
                }
            }
            texture.draw(pixels,0,0)
            lastMap=streets
            revision=streets.revision
            markRevision=marks.revision
            lastEye = eye
            lastForward = forward
        }
        batch.color = Color.WHITE
        batch.draw(texture,0f,0f,1200f,720f)
    }

    // Only the pixels inside a breach need a second ray.
    private fun opening(w:Masonry,eye:CityPoint,ray:CityPoint,start:Float,height:Float,slope:Float):Int {
        var t=start+.045f
        while(t<74f) {
            val x=eye.x+ray.x*t
            val y=eye.y+ray.y*t
            val h=height+slope*t
            val depth=t-start
            if(h<=0) return mixVoxel(ground(x,y),ink,.72f)
            if(w.at(x,y,h)) {
                val row=(h*8).toInt()
                val u=(x+y)*3.6f+row%2*.5f
                val brick=((u.toInt()*31+row*13)%17)/17f
                val color=if(u%1<.055f || (h*8)%1<.08f) 0x43332a
                    else mixVoxel(0x88503a,0xe2bc8a,brick)
                return mixVoxel(color,0x100e11,min(.94f,.18f+depth*.46f))
            }
            t+=if(depth<.85f) .045f else .14f
        }
        return haze
    }

    // Continue the viewing ray below street level until it meets the excavated surface.
    private fun crater(map:Streets,eye:CityPoint,ray:CityPoint,start:Float,height:Float,wall:Float):Int {
        var t=start
        val slope=height/start
        while(t<wall && (t-start)*slope<map.depth(eye.x+ray.x*t,eye.y+ray.y*t)) t+=.1f
        val x=eye.x+ray.x*t
        val y=eye.y+ray.y*t
        val depth=(t-start)*slope
        val grain=((x*11).toInt()*31+(y*11).toInt()*17)%13
        val rim=if(depth<.18f) 0xaf8862 else 0x86593b
        val shade=(.12f+depth*.52f+grain*.014f).coerceAtMost(.89f)
        return mixVoxel(mixVoxel(rim,0x170f0c,shade),haze,min(.65f,t*.012f))
    }

    private fun ground(x: Float, y: Float): Int {
        val a = x%12
        val b = y%12
        var c = if (a>1 && a<4 || b>1 && b<4) 0x575c5f else 0x8b867b
        if (abs(a-2.5f)<.045f && b%3<1.5f || abs(b-2.5f)<.045f && a%3<1.5f) c = 0xccb26e
        if ((x*15).toInt()%6 == 0 || (y*15).toInt()%6 == 0) c = mixVoxel(c,ink,.11f)
        if (a>4 && b>4) c = mixVoxel(c,ink,.31f)
        return c
    }

    fun dispose() {
        texture.dispose()
        pixels.dispose()
    }
}
