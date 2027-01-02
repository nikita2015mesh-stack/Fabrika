package fabrika

import kotlin.math.*
import kotlin.random.Random

/** Coordinates are tile centres. Terrain is reproducible, only player progress is saved. */
class Frontier {
    companion object {
        const val N=256
        const val BASE=128*N+128
        const val WATER=1
        const val ROCK=2
        const val WOOD=3
        fun distance(a:Int,b:Int):Int {
            val x=a%N-b%N
            val y=a/N-b/N
            return x*x+y*y
        }
    }

    val terrain=IntArray(N*N)
    val ore=IntArray(N*N)
    val seen=BooleanArray(N*N)
    var discovered=0
        private set
    private val parent=IntArray(N*N)
    private val queue=IntArray(N*N)

    class Rover(var cell:Int) {
        fun uses(i:Int)=cell==i || (index until route.size).any { route[it]==i }
        var progress=0f
        var route=IntArray(0)
        var index=0
        val moving get()=index<route.size
        val next get()=if(moving) route[index] else cell
        val x get()=cell%N+(next%N-cell%N)*progress
        val y get()=cell/N+(next/N-cell/N)*progress
        fun start(path:IntArray) { route=path; index=0; progress=0f }
        fun advance(tiles:Float,onArrival:(Int)->Unit) {
            progress+=tiles
            while(moving && progress>=1f) {
                progress--
                cell=route[index++]
                onArrival(cell)
            }
            if(!moving) progress=0f
        }
    }
    val scout=Rover(BASE+2*N)

    init {
        val rng=Random(7342)
        val heights=FloatArray(N*N)
        for(scale in listOf(24,10,4)) {
            val stride=N/scale+2
            val noise=FloatArray(stride*stride) { rng.nextFloat()-.5f }
            for(i in heights.indices) {
                val x=i%N
                val y=i/N
                val p=y/scale*stride+x/scale
                val a=x%scale/scale.toFloat()
                val b=y%scale/scale.toFloat()
                fun line(j:Int)=noise[j]*(1-a)+noise[j+1]*a
                heights[i]+=(line(p)*(1-b)+line(p+stride)*b)*sqrt(scale.toFloat())
            }
        }
        for(i in terrain.indices) {
            val d=distance(i,BASE)
            terrain[i]=when {
                d<=100 -> 0
                heights[i]<-1.6f -> WATER
                heights[i]>1.85f -> ROCK
                heights[i]>.65f -> WOOD
                else -> 0
            }
        }
        // A pond and wooded ridge near the landing site.
        for(y in -9..9) for(x in -12..12) {
            val i=BASE+y*N+x
            if((x+10)*(x+10)+2*(y+4)*(y+4)<19) terrain[i]=WATER
            if((x-8)*(x-8)+(y-6)*(y-6)<10) terrain[i]=WOOD
        }
        repeat(850) {
            val i=rng.nextInt(N*N)
            if(terrain[i]==0 && distance(i,BASE)>120) ore[i]=1+rng.nextInt(3)
        }
        ore[BASE+6-2*N]=1
        ore[BASE-6+3*N]=2
        ore[BASE-3-5*N]=3
        reveal(BASE,10)
        reveal(scout.cell,7)
    }

    private fun reveal(center:Int,r:Int) {
        for(y in max(0,center/N-r)..min(N-1,center/N+r))
            for(x in max(0,center%N-r)..min(N-1,center%N+r)) {
                val i=y*N+x
                if(!seen[i] && distance(i,center)<=r*r) { seen[i]=true; discovered++ }
            }
    }
    fun visible(i:Int)=distance(i,BASE)<=100 || distance(i,scout.cell)<=49
    var worksSite=BASE-3*N+2
        private set
    fun locateWorks(furnace:Int) {
        // Keep existing buildings in old saves, then reserve a free plot.
        worksSite=intArrayOf(2,-1,5,-4,7).map { BASE-3*N+it }
            .first { distance(it,homeSite)>4 && distance(it,furnace)>4 }
    }
    var homeSite=-1
        internal set
    fun passable(i:Int)=i!=homeSite && i in terrain.indices && terrain[i]!=WATER && terrain[i]!=ROCK

    /** Shortest four-way path, excluding start. Never wrap across the east/west edges. */
    fun path(start:Int,end:Int,exploredOnly:Boolean=false):IntArray? {
        if(!passable(end)) return null
        parent.fill(-1)
        var head=0
        var tail=1
        queue[0]=start
        parent[start]=start
        fun visit(i:Int,from:Int) {
            if(passable(i) && parent[i]<0 && (!exploredOnly || seen[i])) {
                parent[i]=from
                queue[tail++]=i
            }
        }
        while(head<tail && parent[end]<0) {
            val i=queue[head++]
            if(i%N>0) visit(i-1,i)
            if(i%N<N-1) visit(i+1,i)
            visit(i-N,i)
            visit(i+N,i)
        }
        if(parent[end]<0) return null
        var i=end
        var length=0
        while(i!=start) { queue[length++]=i; i=parent[i] }
        return IntArray(length) { queue[length-1-it] }
    }

    fun scoutTo(end:Int):Boolean {
        val route=path(scout.next,end) ?: return false
        if(scout.moving) {
            val progress=scout.progress
            scout.start(intArrayOf(scout.next)+route)
            scout.progress=progress
        } else scout.start(route)
        return true
    }
    fun step(dt:Float) {
        scout.advance(dt*4f) { reveal(it,7) }
    }
    fun encode():String {
        val bits=StringBuilder()
        for(i in seen.indices step 4) {
            var v=0
            for(j in 0..3) if(seen[i+j]) v=v or (1 shl j)
            bits.append(v.digitToChar(16))
        }
        return "${scout.cell},${if(scout.moving) scout.route.last() else scout.cell},$bits"
    }
    fun restore(data:String) {
        val parts=data.split(',')
        if(parts.size!=3 || parts[2].length!=seen.size/4) return
        val cell=parts[0].toIntOrNull() ?: return
        if(!passable(cell)) return
        for(i in seen.indices) if(!seen[i] && (parts[2][i/4].digitToInt(16) and (1 shl (i%4)))!=0) {
            seen[i]=true
            discovered++
        }
        scout.cell=cell
        reveal(cell,7)
        scoutTo(parts[1].toIntOrNull() ?: cell)
    }
}
