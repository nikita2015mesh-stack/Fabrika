package fabrika

import kotlin.math.abs

enum class Building(val title:String,val icon:Int) {
    HOME("МОЙ ДОМ",3), HQ("ШТАБ",8), FOUNDRY("ПЛАВИЛЬНЯ",11), WORKS("ФАБРИКА",5)
}

class Home(val building:Building=Building.HOME) {
    companion object {
        const val W=31
        const val H=20
        const val ENTRY=18*W+15
        fun oldCell(i:Int)=(i/13+12)*W+9+i%13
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
    val stations=linkedMapOf<Int,String>()
    private fun hall(x1:Int,y1:Int,x2:Int,y2:Int) {
        for(y in y1..y2) for(x in x1..x2) tiles[y*W+x]=FLOOR
    }
    private fun station(x:Int,y:Int,id:Int,title:String) {
        val i=y*W+x
        tiles[i]=id
        stations[i]=title
    }
    init {
        hall(12,14,18,18)
        if(building==Building.HOME) {
            hall(19,16,21,16)
            hall(22,11,28,18)
            hall(24,9,25,10)
            hall(15,3,28,8)
        } else {
            hall(14,3,16,17)
            hall(3,10,27,11)
            hall(11,13,19,18)
            when(building) {
                Building.HQ -> {
                    hall(9,1,21,7); hall(1,6,9,14); hall(21,5,29,16)
                    station(15,14,8,"РАЗВЕДКА")
                    station(4,8,6,"ЗАПАСЫ")
                    station(25,7,5,"ВЕРСТАК")
                    station(15,3,8,"ЦЕНТР СВЯЗИ")
                }
                Building.FOUNDRY -> {
                    hall(5,1,25,6); hall(1,8,10,17); hall(20,8,29,17)
                    station(15,14,11,"РЕЖИМ ПЕЧИ")
                    station(5,12,6,"СЫРЬЕ")
                    station(24,12,5,"ВЕРСТАК")
                    station(15,3,11,"ПЛАВКА")
                }
                Building.WORKS -> {
                    hall(1,1,29,6); hall(2,8,9,15); hall(21,8,28,15)
                    station(15,14,8,"ЛИНИИ")
                    station(4,9,6,"СКЛАД")
                    station(26,9,5,"ВЕРСТАК")
                    station(15,3,8,"ТАНКОВЫЙ ЦЕХ")
                }
                else -> error("Unknown building")
            }
            // Fixed machinery leaves a clear central aisle and cross passages.
            for(y in listOf(2,5,8,13,16)) for(x in 2..28 step 4) {
                val i=y*W+x
                if(tiles[i]!=FLOOR || x in 13..17 || i in stations) continue
                tiles[i]=when(building) {
                    Building.HQ -> listOf(7,8,9,10)[(x+y)%4]
                    Building.FOUNDRY -> if(y==5 || y==13) 11 else 6
                    else -> if(y==5 || y==13) 5 else 10
                }
            }
        }
    }

    fun approach(i:Int)=tiles.indices.filter { adjacent(i,it) }
        .mapNotNull { route(it) }.minByOrNull { it.size }

    fun allowed(i:Int,map:Frontier,q:Quarry):Boolean {
        if(site!=-1 || i !in map.seen.indices || !map.seen[i] ||
            Frontier.distance(i,Frontier.BASE) !in 16..64) return false
        for(dy in -1..1) for(dx in -1..1) {
            val j=i+dy*Frontier.N+dx
            if(j==map.worksSite || map.terrain[j]!=0 || map.ore[j]!=0 || j==q.furnace) return false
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
        if(fields.size!=3) return
        val legacy=fields[2].length==13*8
        if(!legacy && fields[2].length!=tiles.size) return
        val pos=fields[0].toIntOrNull() ?: return
        val index=fields[1].toIntOrNull() ?: return
        if(index !in fields[2].indices) return
        val hero=if(legacy) oldCell(index) else index
        if(!map.passable(pos) || Frontier.distance(pos,Frontier.BASE) !in 16..64 || hero !in tiles.indices) return
        val saved=IntArray(tiles.size)
        for(j in fields[2].indices) saved[if(legacy) oldCell(j) else j]=fields[2][j].digitToIntOrNull(16) ?: return
        if(saved[hero]!=FLOOR || saved[ENTRY]!=FLOOR || saved.any { it!=0 && it !in 4..13 }) return
        saved.copyInto(tiles)
        site=pos
        map.homeSite=site
        player=hero
    }
}
