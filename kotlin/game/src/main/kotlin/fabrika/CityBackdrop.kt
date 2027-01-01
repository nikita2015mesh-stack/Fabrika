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
    private val ink = 0x0d1922
    private val haze = 0xa4b8be
    private val sky = IntArray(185) { mixVoxel(0x5c98bc,0xeedeb8,min(1f,it/70f)) }

    fun draw(batch: SpriteBatch, eye: CityPoint, forward: CityPoint, right: CityPoint, height: Float) {
        if (lastEye != eye || lastForward != forward) {
            for (x in 0 until 280) {
                val ray = forward + right*((x-140)/182f)
                var z = .04f
                while (z < 74 && !Streets.wall(eye.x+ray.x*z,eye.y+ray.y*z)) z += .35f
                if (z > .35f) {
                    z -= .35f
                    while (z < 74 && !Streets.wall(eye.x+ray.x*z,eye.y+ray.y*z)) z += .045f
                }
                val hit = eye + ray*z
                val vertical = abs(hit.x-round(hit.x)) < abs(hit.y-round(hit.y))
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
                                h > roof-.26f || h<.35f || b<.09f -> shade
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
                            ground(eye.x+ray.x*dist,eye.y+ray.y*dist)
                        }
                    }
                    pixels.drawPixel(x,y,(color shl 8) or 255)
                }
            }
            texture.draw(pixels,0,0)
            lastEye = eye
            lastForward = forward
        }
        batch.color = Color.WHITE
        batch.draw(texture,0f,0f,1200f,720f)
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
