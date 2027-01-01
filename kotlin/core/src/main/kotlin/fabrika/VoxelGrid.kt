package fabrika

import kotlin.math.*

// One cell is 12.5 cm. The original drawing used three plan units per battle voxel.
const val CELL_METRES = .125f
data class VoxelHit(val distance: Float, val x: Int, val y: Int, val z: Int, val module: VoxelGrid)

class VoxelGrid(val part: Int, val start: IntArray, val size: IntArray) {
    private val cells = ByteArray(size[0]*size[1]*size[2])
    private val palette = IntArray(256)
    private var colors = 0
    var revision = 0
        private set
    var count = 0
        private set

    private fun index(x: Int, y: Int, z: Int) = x+size[0]*(y+size[1]*z)
    private fun get(x: Int, y: Int, z: Int) =
        if (x in 0 until size[0] && y in 0 until size[1] && z in 0 until size[2])
            cells[index(x,y,z)].toInt() and 255 else 0

    fun fill(x: Int, y: Int, z: Int, rgb: Int) {
        val i = index(x,y,z)
        var color = 1
        while (color <= colors && palette[color] != rgb) color++
        if (color > colors && colors < 255) palette[++colors] = rgb
        if (cells[i] == 0.toByte()) count++
        cells[i] = color.coerceAtMost(255).toByte()
        revision++
    }

    var scorchCount = 0
        private set

    /** Capture on the simulation thread before handing geometry to a worker. */
    fun snapshot() = VoxelGrid(part,start.copyOf(),size.copyOf()).also {
        copyInto(it)
        it.revision=revision
        it.scorchCount=scorchCount
    }

    internal fun copyInto(other:VoxelGrid) {
        cells.copyInto(other.cells)
        palette.copyInto(other.palette)
        other.colors=colors
        other.count=count
    }

    internal fun emitCells(emit:(Int,Int,Int,Int)->Unit) {
        for(z in 0 until size[2]) for(y in 0 until size[1]) for(x in 0 until size[0]) {
            val color=get(x,y,z)
            if(color!=0) emit(x,y,z,palette[color])
        }
    }

    fun clear() {
        if (count==0) return
        cells.fill(0)
        count=0
        revision++
    }

    // Local shell damage uses the same drawing units as saved plans and LAN impacts.
    fun damage(center:CombatPoint,removed:((Int,Int,Int,Int)->Unit)?=null) {
        val origin=floatArrayOf(center.x,center.y,center.z)
        val lo=IntArray(3) { max(0,floor((origin[it]-24)/3).toInt()-start[it]) }
        val hi=IntArray(3) { min(size[it]-1,floor((origin[it]+24)/3).toInt()-start[it]) }
        for(z in lo[2]..hi[2]) for(y in lo[1]..hi[1]) for(x in lo[0]..hi[0]) {
            if(get(x,y,z)==0) continue
            val px=(x+start[0])*3+1.5f
            val py=(y+start[1])*3+1.5f
            val pz=(z+start[2])*3+1.5f
            val dx=px-center.x
            val dy=py-center.y
            val dz=pz-center.z
            val distance=dx*dx+dy*dy+dz*dz
            val rough=abs(px*13+py*7+pz*5).toInt()%5*13
            if(distance < 212+rough) {
                removed?.invoke(x,y,z,palette[get(x,y,z)])
                cells[index(x,y,z)]=0
                count--
                revision++
            } else if(distance < 360+rough) {
                val rgb=when {
                    distance < 283+rough -> if(rough<25) 0x101317 else 0x2e2724
                    rough>38 -> 0xa97340
                    else -> 0x484941
                }
                fill(x,y,z,rgb)
                scorchCount++
            }
        }
    }

    // Keep the component nearest the attachment point (the breech for a barrel).
    fun split(anchor: CombatPoint, emit: (VoxelGrid) -> Unit) {
        if (count < 2) return
        val visited = BooleanArray(cells.size)
        val queue = IntArray(count)
        val row = size[0]
        val layer = row * size[1]
        var root = -1
        var nearest = Float.MAX_VALUE
        for (i in cells.indices) if (cells[i].toInt()!=0) {
            val x = (start[0]+i%row)*3+1.5f-anchor.x
            val y = (start[1]+i%layer/row)*3+1.5f-anchor.y
            val z = (start[2]+i/layer)*3+1.5f-anchor.z
            val distance = x*x+y*y+z*z
            if (distance < nearest) { nearest=distance; root=i }
        }
        fun flood(seed:Int):Int {
            var tail=0
            fun add(i:Int) {
                if (!visited[i] && cells[i].toInt()!=0) {
                    visited[i]=true
                    queue[tail++]=i
                }
            }
            add(seed)
            var head=0
            while (head<tail) {
                val i=queue[head++]
                if(i%row>0) add(i-1)
                if(i%row<row-1) add(i+1)
                if(i%layer>=row) add(i-row)
                if(i%layer<layer-row) add(i+row)
                if(i>=layer) add(i-layer)
                if(i<cells.size-layer) add(i+layer)
            }
            return tail
        }
        if (flood(root)==count) return
        for (seed in cells.indices) {
            if (visited[seed] || cells[seed].toInt()==0) continue
            val n=flood(seed)
            val lo=size.copyOf()
            val hi=IntArray(3)
            for(j in 0 until n) {
                val i=queue[j]
                val p=intArrayOf(i%row,i%layer/row,i/layer)
                for(a in 0..2) { lo[a]=min(lo[a],p[a]); hi[a]=max(hi[a],p[a]) }
            }
            val chunk=VoxelGrid(part,IntArray(3){start[it]+lo[it]},IntArray(3){hi[it]-lo[it]+1})
            for(j in 0 until n) {
                val i=queue[j]
                chunk.fill(i%row-lo[0],i%layer/row-lo[1],i/layer-lo[2],palette[cells[i].toInt() and 255])
                cells[i]=0
            }
            count-=n
            revision++
            emit(chunk)
        }
    }

    fun crater(x: Int, y: Int, z: Int, radius: Int,removed:((Int,Int,Int,Int)->Unit)?=null): Int {
        val before = count
        for (c in max(0,z-radius)..min(size[2]-1,z+radius))
            for (b in max(0,y-radius)..min(size[1]-1,y+radius))
                for (a in max(0,x-radius)..min(size[0]-1,x+radius)) {
                    val dx = a-x
                    val dy = b-y
                    val dz = c-z
                    val i = index(a,b,c)
                    if (dx*dx+dy*dy+dz*dz <= radius*radius && cells[i] != 0.toByte()) {
                        removed?.invoke(a,b,c,palette[get(a,b,c)])
                        cells[i] = 0
                        count--
                    }
                }
        if (before != count) revision++
        return before-count
    }

    // Slab clipping followed by Amanatides-Woo traversal. Input coordinates are metres.
    fun cast(origin: FloatArray, direction: FloatArray, limit: Float = 100f): VoxelHit? {
        var entry = 0f
        var exit = limit
        val o = FloatArray(3) { origin[it]/CELL_METRES-start[it] }
        val d = FloatArray(3) { direction[it]/CELL_METRES }
        if (d.all { it == 0f }) return null
        for (a in 0..2) {
            if (d[a] == 0f) {
                if (o[a] < 0f || o[a] >= size[a]) return null
                continue
            }
            val t0 = -o[a]/d[a]
            val t1 = (size[a]-o[a])/d[a]
            entry = max(entry,min(t0,t1))
            exit = min(exit,max(t0,t1))
            if (entry >= exit) return null
        }
        val p = IntArray(3) { floor(o[it]+entry*d[it]).toInt().coerceIn(0,size[it]-1) }
        val step = IntArray(3) { d[it].sign.toInt() }
        val delta = FloatArray(3) { abs(1f/d[it]) }
        val next = FloatArray(3) {
            if (step[it] == 0) Float.POSITIVE_INFINITY
            else (p[it]+(if (step[it] > 0) 1 else 0)-o[it])/d[it]
        }
        while (entry < exit) {
            if (get(p[0],p[1],p[2]) != 0) return VoxelHit(entry,p[0],p[1],p[2],this)
            entry = min(next[0],min(next[1],next[2]))
            for (a in 0..2) if (next[a] <= entry) {
                p[a] += step[a]
                if (p[a] !in 0 until size[a]) return null
                next[a] += delta[a]
            }
        }
        return null
    }

    // Merge coplanar runs of equal material into maximal rectangles in each slice.
    // The callback consumes the lower corner immediately, before it is reused.
    fun mesh(emit: (IntArray,Int,Int,Int,Int,Int) -> Unit) {
        if (count == 0) return
        val p = IntArray(3)
        val corner = IntArray(3)
        for (axis in 0..2) {
            val u = (axis+1)%3
            val v = (axis+2)%3
            val width = size[u]
            val height = size[v]
            val mask = IntArray(width*height)
            for (side in -1..1 step 2) for (slice in 0 until size[axis]) {
                p[axis] = slice
                for (j in 0 until height) for (i in 0 until width) {
                    p[u] = i
                    p[v] = j
                    val material = get(p[0],p[1],p[2])
                    p[axis] += side
                    mask[j*width+i] = if (material != 0 && get(p[0],p[1],p[2]) == 0) material else 0
                    p[axis] -= side
                }
                for (j in 0 until height) for (i in 0 until width) {
                    val material = mask[j*width+i]
                    if (material == 0) continue
                    var w = 1
                    var h = 1
                    while (i+w < width && mask[j*width+i+w] == material) w++
                    rows@ while (j+h < height) {
                        for (a in i until i+w) if (mask[(j+h)*width+a] != material) break@rows
                        h++
                    }
                    for (b in j until j+h) mask.fill(0,b*width+i,b*width+i+w)
                    corner[axis] = start[axis]+slice+max(0,side)
                    corner[u] = start[u]+i
                    corner[v] = start[v]+j
                    emit(corner,axis,side,w,h,palette[material])
                }
            }
        }
    }

    companion object {
        fun from(part: Part): VoxelGrid {
            val points = bakeVoxels(part,true)
            val lo = intArrayOf(Int.MAX_VALUE,Int.MAX_VALUE,Int.MAX_VALUE)
            val hi = intArrayOf(Int.MIN_VALUE,Int.MIN_VALUE,Int.MIN_VALUE)
            if (points.isEmpty()) return VoxelGrid(part.id,IntArray(3),intArrayOf(1,1,1))
            fun visit(action: (Int,Int,Int,Int) -> Unit) {
                for (voxel in points) {
                    val pos = voxel.p
                    action(floor(pos.x/3).toInt(),floor(pos.y/3).toInt(),floor(pos.z/3).toInt(),voxel.color)
                }
            }
            visit { x,y,z,_ ->
                lo[0] = min(lo[0],x); lo[1] = min(lo[1],y); lo[2] = min(lo[2],z)
                hi[0] = max(hi[0],x); hi[1] = max(hi[1],y); hi[2] = max(hi[2],z)
            }
            val grid = VoxelGrid(part.id,lo,IntArray(3) { hi[it]-lo[it]+1 })
            visit { x,y,z,color -> grid.fill(x-lo[0],y-lo[1],z-lo[2],color) }
            return grid
        }
    }
}

class VoxelHull(plan: Plan) {
    val modules = plan.parts.map { VoxelGrid.from(it) }
    data class Fragment(val grid:VoxelGrid,val pivot:Part?,val angle:Float)
    val fragments = ArrayDeque<Fragment>()
    data class Chip(val x:Float,val y:Float,val z:Float,val rgb:Int)
    val chips=ArrayDeque<Chip>()

    // Sample excavated material in hull space, including rotated gun mounts.
    fun sampler(grid:VoxelGrid,pivot:Part?=null,angle:Float=0f,stride:Int=4): (Int,Int,Int,Int)->Unit {
        val px=(pivot?.x ?: 0)*CELL_METRES/3
        val py=(pivot?.y ?: 0)*CELL_METRES/3
        val c=cos(angle)
        val s=sin(angle)
        var index=0
        return { x,y,z,rgb ->
            if(index++%stride==0 && chips.size<256) {
                val dx=(grid.start[0]+x+.5f)*CELL_METRES-px
                val dy=(grid.start[1]+y+.5f)*CELL_METRES-py
                chips.add(Chip(px+c*dx-s*dy,py+s*dx+c*dy,(grid.start[2]+z+.5f)*CELL_METRES,rgb))
            }
        }
    }
    private val parts = plan.parts.associateBy { it.id }

    fun separate(grid:VoxelGrid,pivot:Part?=null,angle:Float=0f,detach:Boolean=false) {
        val p=parts.getValue(grid.part)
        fun emit(piece:VoxelGrid) {
            if(piece.count>=4 && fragments.size<32) fragments.add(Fragment(piece,pivot,angle))
            if(piece.count in 1..3) piece.emitCells(sampler(piece,pivot,angle,1))
        }
        if(detach && grid.count>0) {
            val piece=VoxelGrid(grid.part,grid.start,grid.size)
            grid.copyInto(piece)
            emit(piece)
            grid.clear()
            return
        }
        val a=p.angle*PI.toFloat()/180
        val back=if(p.gun) p.l*.5f else 0f
        grid.split(CombatPoint(p.x-cos(a)*back,p.y-sin(a)*back,p.z.toFloat()),::emit)
    }

    val count get() = modules.sumOf { it.count }
    fun fire(origin: FloatArray, direction: FloatArray, radius: Int = 4): Int {
        val hit = modules.mapNotNull { it.cast(origin,direction) }.minByOrNull { it.distance } ?: return 0
        val base = hit.module.start
        val before=count
        for(grid in modules) {
            if(grid.crater(hit.x+base[0]-grid.start[0],hit.y+base[1]-grid.start[1],hit.z+base[2]-grid.start[2],radius,sampler(grid))>0)
                separate(grid)
        }
        return before-count
    }
}
