package fabrika

import fabrika.Frontier.Companion.BASE
import fabrika.Frontier.Companion.N

/** A shovel serves one claim. Trucks keep their cargo when the shovel is reassigned. */
class Quarry(private val map:Frontier) {
    private companion object { const val LOAD_TIME=1.8f }
    class Truck(val dock:Int) {
        val unit=Frontier.Rover(dock)
        var cargo=0
        var loaded=0f
        val loading get()=(loaded/LOAD_TIME).coerceIn(0f,1f)
    }
    val shovel=Frontier.Rover(BASE-2)
    val trucks=listOf(Truck(BASE+2*N-2),Truck(BASE+2*N+2))
    val stock=IntArray(4)
    var site=-1
        private set
    var furnace=-1
        private set
    var copper=false
    private var heat=0f
    private val outbound=Array(2) { IntArray(0) }
    private val inbound=Array(2) { IntArray(0) }

    fun uses(i:Int)=shovel.uses(i) || trucks.any { it.unit.uses(i) || it.dock==i } ||
        outbound.any { i in it }

    fun assign(i:Int):Boolean {
        if(i !in map.ore.indices || !map.seen[i] || map.ore[i]==0) return false
        if(site==i) return true
        val dig=map.path(shovel.cell,i,true) ?: return false
        val paths=trucks.map { map.path(it.dock,i,true) ?: return false }
        site=i
        shovel.start(dig)
        trucks.forEachIndexed { n,t ->
            outbound[n]=paths[n]
            inbound[n]=(intArrayOf(t.dock)+paths[n]).reversedArray().drop(1).toIntArray()
            if(t.cargo==0) {
                t.loaded=0f
                t.unit.start(checkNotNull(map.path(t.unit.cell,i,true)))
            }
        }
        return true
    }

    fun build(i:Int,f:Factory):String {
        if(furnace>=0) return "ПЛАВИЛЬНЯ УЖЕ ПОСТРОЕНА"
        if(!map.passable(i) || Frontier.distance(map.worksSite,i)<=4 || (map.homeSite>=0 && Frontier.distance(i,map.homeSite)<=4) || trucks.any { it.dock==i } || map.ore[i]!=0 || Frontier.distance(BASE,i) !in 10..81)
            return "ВЫБЕРИ СВОБОДНУЮ КЛЕТКУ РЯДОМ С БАЗОЙ"
        if(f.plates<5) return "НУЖНО 5 СЛИТКОВ"
        f.plates-=5
        furnace=i
        return "ПЛАВИЛЬНЯ / 2 ЖЕЛЕЗА + УГОЛЬ > 3 СЛИТКА"
    }

    fun step(dt:Float,f:Factory) {
        val input=if(copper) 2 else 1
        if(furnace>=0 && stock[input]>=2 && stock[3]>0) {
            heat+=dt
            if(heat>=2f) {
                heat-=2f
                stock[input]-=2
                stock[3]--
                if(copper) f.gears++ else f.plates+=3
            }
        }
        if(site<0) return
        shovel.advance(dt*2.7f) {}
        for((j,t) in trucks.withIndex()) {
            val u=t.unit
            u.advance(dt*3.6f) {}
            if(u.moving) continue
            if(u.cell==t.dock && t.cargo!=0) {
                stock[t.cargo]+=3
                t.cargo=0
                u.start(outbound[j])
            } else if(u.cell==site && shovel.cell==site && trucks.none { it!==t && it.loaded>0f }) {
                t.loaded+=dt
                if(t.loaded>=LOAD_TIME) {
                    t.loaded=0f
                    t.cargo=map.ore[site]
                    u.start(inbound[j])
                }
            }
        }
    }

    fun encode()=(listOf(if(copper) 1 else 0)+stock.drop(1)+listOf(site,furnace,shovel.cell)+trucks.flatMap {
        listOf(it.unit.cell,it.cargo)
    }).joinToString(",")

    fun restore(data:String) {
        val v=data.split(',').map { it.toIntOrNull() ?: return }
        if(v.size!=11) return
        copper=v[0]==1
        for(i in 1..3) stock[i]=v[i]
        furnace=v[5]
        if(v[4]<0) return
        shovel.cell=v[6]
        for((n,t) in trucks.withIndex()) {
            t.unit.cell=v[7+n*2]
            t.cargo=v[8+n*2]
            if(t.cargo!=0) t.unit.start(checkNotNull(map.path(t.unit.cell,t.dock,true)))
        }
        assign(v[4])
    }
}
