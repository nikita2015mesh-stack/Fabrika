package fabrika

import kotlin.math.*

// Reuse the same projection buffer for every impact, drawing translucent lobes back to front.
internal class Blast {
    class Puff(val index:Int) {
        val dust=index<14
        private val angle=index*2.399963f
        private val vertical=if(dust) 0f else (index-13.5f)/18f
        private val radial=sqrt(1-vertical*vertical)
        val dx=cos(angle)*radial
        val dy=sin(angle)*radial
        val dz=vertical
        var depth=0f
        var side=0f
        var z=0f
        var size=0f
    }
    val puffs=Array(32) { Puff(it) }
    fun project(t:Float,base:Float,distance:Float,lateral:Float,f:CityPoint,right:CityPoint) {
        val ring=2.2f*(1-exp(-4*t))
        val radius=1.42f*(1-exp(-8*t))
        for(i in puffs.indices) {
            val p=puffs[i]
            val r=(if(p.dust) ring else radius)*(.82f+.06f*(p.index%5))
            p.depth=distance+r*(p.dx*f.x+p.dy*f.y)
            p.side=lateral+r*(p.dx*right.x+p.dy*right.y)
            p.z=if(p.dust) .12f+t*.24f else base+r*p.dz+t*.75f
            p.size=if(p.dust) .35f+ring*.5f else .58f+radius*.67f
            var j=i
            while(j>0 && puffs[j-1].depth<p.depth) {
                puffs[j]=puffs[j-1]
                j--
            }
            puffs[j]=p
        }
    }
}
