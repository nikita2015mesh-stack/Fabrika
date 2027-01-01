package fabrika

import kotlin.math.*

/** A bit per 25 cm of height. Two layers of masonry surround an open interior. */
class Masonry {
    private val cells=IntArray(208*208)
    private val scars=ByteArray(cells.size)
    data class Chip(val x:Float,val y:Float,val z:Float,val nx:Float,val ny:Float)
    val chips=ArrayList<Chip>()

    init {
        for(y in 0 until 208) for(x in 0 until 208) {
            val a=x%48
            val b=y%48
            if(a<20 || b<20 || (a in 22..45 && b in 22..45)) continue
            val roof=5+(x/48*7+y/48)%4
            cells[y*208+x]=-1 ushr (32-roof*4)
        }
    }

    fun mask(x:Float,y:Float):Int {
        if(x<1 || y<1 || x>=51 || y>=51) return 255
        return cells[(y*4).toInt()*208+(x*4).toInt()]
    }

    fun at(x:Float,y:Float,h:Float):Boolean =
        h>=0 && h<8 && mask(x,y) and (1 shl (h*4).toInt())!=0

    // A shell may pass through a small hole before there is room for the hull.
    fun blocks(x:Float,y:Float)=mask(x,y) and 255 != 0

    fun punch(px:Float,py:Float,ammo:Int,revisions:IntArray):Boolean {
        val x0=(px*4).toInt()
        val y0=(py*4).toInt()
        val centre=y0*208+x0
        val power=when(ammo) { 2 -> .64f; 3,4,5 -> .53f; 1 -> .32f; else -> .41f }
        val radius=min(1.95f,power*(1f+scars[centre]*.58f))
        val before=chips.size
        val dirty=BooleanArray(16)
        for(y in max(4,y0-9)..min(203,y0+9)) for(x in max(4,x0-9)..min(203,x0+9)) {
            val i=y*208+x
            if(cells[i]==0) continue
            val cx=x*.25f+.125f
            val cy=y*.25f+.125f
            val dx=cx-px
            val dy=cy-py
            val distance=dx*dx+dy*dy
            if(distance>(radius+.12f)*(radius+.12f)) continue
            val nx=when(x%48) { 20,21 -> -1f; 46,47 -> 1f; else -> 0f }
            val ny=when(y%48) { 20,21 -> -1f; 46,47 -> 1f; else -> 0f }
            for(z in 0..13) {
                val bit=1 shl z
                if(cells[i] and bit==0) continue
                val cz=z*.25f+.125f
                val dz=cz-1.25f
                val rough=(((i*73856093) xor (z*19349663)) ushr 24)/255f
                val r=radius+(rough-.5f)*.21f
                if(distance+dz*dz>r*r) continue
                cells[i]=cells[i] and bit.inv()
                chips.add(Chip(cx,cy,cz,nx,ny))
                dirty[y/48*4+x/48]=true
            }
        }
        if(chips.size==before) return false
        for(i in dirty.indices) if(dirty[i]) revisions[i]++
        scars[centre]=(scars[centre]+1).coerceAtMost(12).toByte()
        return true
    }
}
