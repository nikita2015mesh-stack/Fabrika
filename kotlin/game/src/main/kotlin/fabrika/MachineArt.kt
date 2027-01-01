package fabrika

import com.badlogic.gdx.graphics.*
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.PixmapTextureData

/** Bake four pixel-art frames per machine once, including transparent overlays for the original atlas. */
internal class MachineArt {
    private val pixels = Pixmap(32*16,32*((Factory.names.size+3)/4),Pixmap.Format.RGBA8888)
    private val texture:Texture
    private var ox=0
    private var oy=0
    private val ink=0x080f22
    private val steel=0x566d97
    private val light=0xb7d8f6
    private val white=0xf5ffff
    private val cyan=0x33eafa
    private val fire=0xff7226
    private val yellow=0xffce36
    private val colors=intArrayOf(0xf09332,0x33cbdf,0xe5ac43,0x508de8,0xda5551,0x29b992,0xba84f5,0xf6be2d,0x63bfec)
    private var paint=0
    private var t=0
    private var lift=0

    init {
        for(k in 1 until Factory.names.size) for(frame in 0..3) {
            ox=(k%4*4+frame)*32
            oy=k/4*32
            t=frame
            lift=if(t==3) 1 else t
            paint=colors[(k+2)%colors.size]
            draw(k)
        }
        texture=Texture(PixmapTextureData(pixels,pixels.format,false,false,true))
    }
    fun show(batch:SpriteBatch,k:Int,x:Int,y:Int,size:Int,d:Int,frame:Int) {
        val r=size*.5f
        batch.draw(texture,x-r,720-y-r,r,r,size.toFloat(),size.toFloat(),1f,1f,-90f*d,
            (k%4*4+frame)*32,k/4*32,32,32,false,false)
    }
    fun dispose() { texture.dispose(); pixels.dispose() }

    private fun rect(x:Int,y:Int,w:Int,h:Int,c:Int) {
        pixels.setColor((c shl 8) or 255)
        pixels.fillRectangle(ox+x,oy+y,w,h)
    }
    private fun plate(x:Int,y:Int,w:Int,h:Int,c:Int=paint) {
        rect(x,y,w,h,ink)
        rect(x+1,y+1,w-2,h-2,c)
        rect(x+1,y+1,w-2,1,light)
        rect(x+1,y+h-2,w-2,1,steel)
        rect(x+1,y+1,1,1,white)
    }
    private fun wheel(x:Int,y:Int,r:Int,c:Int=steel) {
        for(i in 0..2) {
            pixels.setColor(((when(i){0->ink;1->c;else->ink}) shl 8) or 255)
            pixels.fillCircle(ox+x,oy+y,r-i)
        }
        rect(x-1,y-1,3,3,light)
        val a=intArrayOf(1,0,-1,0)
        rect(x+a[t]*(r-1),y+a[(t+3)%4]*(r-1),1,1,white)
    }
    private fun piston(x:Int,y:Int) {
        plate(x,y,6,12,steel)
        plate(x-1,y+lift*2,8,7)
    }
    private fun tank(x:Int,y:Int,w:Int,h:Int,c:Int) {
        plate(x,y,w,h)
        rect(x+2,y+3,w-4,h-6,ink)
        rect(x+2,y+5+lift,w-4,h-8-lift,c)
        rect(x+3,y+4,1,h-8,white)
        rect(x+2,y-2,w-4,2,steel)
    }
    private fun spark(x:Int,y:Int) {
        rect(x-t,y-t*2,2,2,yellow)
        rect(x+2+t,y-t,1,2,white)
        rect(x,y,3,2,fire)
    }
    private fun draw(k:Int) {
        if(k<10) {
            when(k) {
                1 -> wheel(23,16,5)
                2 -> for(i in 0..2) rect(4+i*9+t*2,15,2,2,yellow)
                3,9 -> spark(16,21-lift)
                4 -> for(x in 8..22 step 4) rect(x,13+lift,2,3,light)
                5 -> rect(14,15-lift*2,3,3,yellow)
                6 -> plate(10,13+lift*2,12,5,steel)
                7 -> spark(23,19+lift)
                8 -> for(y in listOf(10,21)) rect(21+lift,y,3,2,white)
            }
            return
        }
        plate(3,22,26,7,steel)
        for(x in 6..24 step 6) rect(x,25,3,2,if((x/6+t)%4==0) cyan else ink)
        when(k) {
            10 -> { plate(6,10,20,15); plate(4,8,24,6,fire); rect(7,10,18,2,yellow); spark(15,9) }
            11 -> { plate(3,7,8,17); plate(20,12,9,12); wheel(15,15,7,light); rect(18-lift,14,9,2,cyan) }
            12 -> { for(x in listOf(4,16)) plate(x,14,12,11); plate(10,4,12,11); rect(14,6,4,7,yellow) }
            13 -> { plate(4,6,24,18); for(y in listOf(11,20)) wheel(16,y,5); rect(2,15,27,2,light) }
            14 -> { for(x in listOf(8,22)) wheel(x,17,7,paint); wheel(15,8,5); rect(5,24,22,1,yellow) }
            15 -> { wheel(10,15,9,fire); rect(11,14,18,2,yellow); piston(21,10) }
            16 -> { plate(5,5,6,20); plate(6,5,20,6); plate(10,9+lift*3,16,6,light); rect(9,21,20,2,yellow) }
            17 -> { tank(8,7,16,18,fire); plate(4,4,6,17); spark(19,12) }
            18 -> { plate(4,10,8,14); rect(8,14,20,4,light); wheel(11,16,6,paint); piston(21-lift,10) }
            19 -> { wheel(10,11,6,paint); wheel(20,19,6); rect(2,16,14,2,yellow); rect(14,16,2,9,yellow) }
            20 -> { for(x in listOf(6,20)) piston(x,11); for(x in 10..20 step 3) rect(x,9+lift,2,13,fire) }
            21 -> { plate(4,6,24,19); plate(6,9,20,14,steel); for(i in 0..2) rect(9,12+i*4,14,2,if(i==lift) cyan else light) }
            22 -> { wheel(16,14,11,paint); wheel(16,14,5,cyan) }
            23 -> { plate(6,4,20,7); piston(13,7); wheel(16,18+lift,5,light); spark(20,22) }
            24 -> { for(x in listOf(5,13,21)) piston(x,8+if(x==13) lift*2 else 4-lift*2); plate(4,19,24,6) }
            25 -> { plate(4,4,9,18); rect(12,10,9,3,fire); rect(19,10,2,11,yellow); plate(14,19,14,6); spark(19,19) }
            26 -> { plate(4,5,7,19); plate(7,5,17,6); rect(16,9,3,11+lift,light); wheel(17,21,6,paint) }
            27 -> { for(x in 5..24 step 4) plate(x,9+if(x%8==5) lift else 0,5,14); rect(3,15,26,2,light) }
            28 -> { wheel(10,11,7,paint); wheel(21,19,8,light); wheel(23,7,4) }
            29 -> { plate(5,5,7,17); plate(8,5,15,6); rect(18,9,3,9,cyan); spark(18,19); plate(10,21,18,5) }
            30 -> { for(x in listOf(6,19)) { piston(x,5); wheel(x+3,20,5,paint) } }
            31 -> { tank(4,9,10,16,cyan); tank(16,5,12,20,fire) }
            32 -> { wheel(16,15,10,cyan); for(x in listOf(4,22)) plate(x,9,6,13,fire) }
        }
        // Output port rotates with the machine.
        if(Factory.rotary(k)) for(i in 0..3) rect(27+i,12+i,1,8-i*2,yellow)
    }
}
