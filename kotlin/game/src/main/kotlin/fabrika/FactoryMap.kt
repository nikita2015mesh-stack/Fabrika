package fabrika

import kotlin.math.*

/** Horizontal camera over adjoining 10 x 5 plots. Touch coordinates use the game's viewport. */
internal class FactoryMap {
    companion object {
        const val TILE=96
        const val WIDTH=Factory.WIDTH*TILE
        fun inside(x:Int,y:Int)=x in 20 until 20+WIDTH && y in 80 until 560
    }
    var scroll=0
        private set
    val center get()=(scroll+WIDTH/2)/WIDTH
    private var startX=0
    private var startY=0
    private var origin=0
    private var active=false
    private var moved=false
    private var overview=false

    fun jump(x:Int,plots:Int) {
        scroll=x.coerceIn(0,(plots-1)*WIDTH)
    }
    fun down(x:Int,y:Int,plots:Int) {
        overview=y in 370..437 && x in 990..1179
        active=overview || inside(x,y)
        if(overview) seek(x,plots)
        moved=false
        startX=x
        startY=y
        origin=scroll
    }
    private fun seek(x:Int,plots:Int) {
        jump(((x-1000)*plots*WIDTH/170)-WIDTH/2,plots)
    }
    fun drag(x:Int,y:Int,plots:Int) {
        if(!active) return
        if(overview) return seek(x,plots)
        if(abs(x-startX)>9 || abs(y-startY)>9) moved=true
        if(moved) jump(origin+startX-x,plots)
    }
    fun cancel() { active=false }
    fun release(x:Int,y:Int,plots:Int):Int? {
        if(!active) return null
        drag(x,y,plots)
        cancel()
        if(overview || moved || !inside(x,y)) return null
        val wx=startX-20+scroll
        return wx/WIDTH*Factory.AREA+(startY-80)/TILE*Factory.WIDTH+wx%WIDTH/TILE
    }
}
