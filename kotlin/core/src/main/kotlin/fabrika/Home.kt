package fabrika

import kotlin.math.abs

class Home {
    companion object {
        const val W=13
        const val H=8
        const val ENTRY=6*W+6
        const val FLOOR=12
        const val WALL=13
        const val REMOVE=14
        const val PRICE=4
    }
    var site=-1
        private set
    val tiles=IntArray(W*H)
    var player=ENTRY
        private set
    init {
        for(y in 2..6) for(x in 3..9) tiles[y*W+x]=FLOOR
    }

    fun allowed(i:Int,map:Frontier,q:Quarry):Boolean {
        if(site!=-1 || i !in map.seen.indices || !map.seen[i] ||
            Frontier.distance(i,Frontier.BASE) !in 16..64) return false
        for(dy in -1..1) for(dx in -1..1) {
            val j=i+dy*Frontier.N+dx
            if(map.terrain[j]!=0 || map.ore[j]!=0 || j==q.furnace) return false
        }
        return !map.scout.uses(i) && !q.uses(i)
    }

    fun build(i:Int,map:Frontier,q:Quarry,f:Factory):Boolean {
        if(!allowed(i,map,q) || f.plates<PRICE) return false
        f.plates-=PRICE
        site=i
        map.homeSite=i
        return true
    }

    fun adjacent(a:Int,b:Int)=abs(a%W-b%W)+abs(a/W-b/W)==1
    fun route(to:Int,from:Int=player):List<Int>? {
        if(to !in tiles.indices || tiles[to]!=FLOOR) return null
        val prev=IntArray(tiles.size) { -1 }
        val queue=ArrayDeque<Int>()
        queue.add(from)
        prev[from]=from
        while(queue.isNotEmpty()) {
            val i=queue.removeFirst()
            if(i==to) {
                val path=mutableListOf<Int>()
                var j=i
                while(j!=from) { path.add(j); j=prev[j] }
                return path.asReversed()
            }
            for(j in intArrayOf(i-W,i+W,i-1,i+1))
                if(j in tiles.indices && adjacent(i,j) && tiles[j]==FLOOR && prev[j]<0) {
                    prev[j]=i
                    queue.add(j)
                }
        }
        return null
    }
    fun move(i:Int):Boolean {
        if(i !in tiles.indices || !adjacent(i,player) || tiles[i]!=FLOOR) return false
        player=i
        return true
    }

    fun edit(i:Int,tool:Int):String {
        if(i !in tiles.indices || i==ENTRY || i==ENTRY+W || i==player) return "ОСТАВЬ ПРОХОД"
        val old=tiles[i]
        val next=when {
            tool==REMOVE && old!=0 -> if(old==FLOOR) 0 else FLOOR
            tool==FLOOR && old==0 -> FLOOR
            tool in 4..13 && tool!=FLOOR && old==FLOOR -> tool
            else -> return "ВЫБЕРИ СВОБОДНОЕ МЕСТО"
        }
        tiles[i]=next
        // Every room and furnishing must stay connected to the front door.
        val seen=BooleanArray(tiles.size)
        fun visit(j:Int) {
            if(j !in tiles.indices || seen[j] || tiles[j]==0) return
            seen[j]=true
            if(tiles[j]!=FLOOR) return
            visit(j-W); visit(j+W)
            if(j%W>0) visit(j-1)
            if(j%W<W-1) visit(j+1)
        }
        visit(ENTRY)
        // A wall can extend behind furniture or another wall. It cannot float off the foundation.
        fun connectedWall(j:Int) {
            if(j !in tiles.indices || seen[j] || tiles[j]!=WALL) return
            seen[j]=true
            connectedWall(j-W); connectedWall(j+W)
            if(j%W>0) connectedWall(j-1)
            if(j%W<W-1) connectedWall(j+1)
        }
        for(j in tiles.indices) if(seen[j] && tiles[j]!=FLOOR) {
            connectedWall(j-W); connectedWall(j+W)
            if(j%W>0) connectedWall(j-1)
            if(j%W<W-1) connectedWall(j+1)
        }
        if(tiles.indices.any { tiles[it]!=0 && !seen[it] }) {
            tiles[i]=old
            return "НУЖЕН ПРОХОД ОТ ВХОДА"
        }
        return ""
    }

    fun encode()="$site,$player,"+tiles.joinToString("") { it.digitToChar(16).toString() }
    fun restore(data:String,map:Frontier) {
        val fields=data.split(',')
        if(fields.size!=3 || fields[2].length!=tiles.size) return
        val pos=fields[0].toIntOrNull() ?: return
        val hero=fields[1].toIntOrNull() ?: return
        if(!map.passable(pos) || Frontier.distance(pos,Frontier.BASE) !in 16..64 || hero !in tiles.indices) return
        val saved=IntArray(tiles.size) { fields[2][it].digitToIntOrNull(16) ?: return }
        if(saved[hero]!=FLOOR || saved[ENTRY]!=FLOOR || saved.any { it!=0 && it !in 4..13 }) return
        saved.copyInto(tiles)
        site=pos
        map.homeSite=site
        player=hero
    }
}
