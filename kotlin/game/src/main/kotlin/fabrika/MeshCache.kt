package fabrika

import java.util.concurrent.Executors
import java.util.concurrent.Future

/** Only prepare runs off the render thread. Keep at most one job per live grid. */
internal class MeshCache<D,M:Any>(
    private val prepare:(VoxelGrid)->D,
    private val upload:(D)->M,
    private val release:(M)->Unit
) {
    private class Entry<D,M>(var revision:Int,var mesh:M) {
        var pending:Future<D>?=null
        var requested=0
    }
    private val entries=mutableMapOf<VoxelGrid,Entry<D,M>>()
    private var worker=executor()
    private fun executor()=Executors.newSingleThreadExecutor { task ->
        Thread(task,"voxel-mesh").apply { isDaemon=true }
    }

    fun geometry(grid:VoxelGrid):M? {
        if(grid.count==0) {
            remove(grid)
            return null
        }
        // Draw a complete vehicle on its very first frame.
        val entry=entries.getOrPut(grid) { Entry<D,M>(grid.revision,upload(prepare(grid))) }
        if(entry.revision==grid.revision) return entry.mesh
        entry.pending?.let { job ->
            if(!job.isDone) return entry.mesh
            entry.pending=null
            val data=job.get()
            if(entry.requested==grid.revision) {
                val next=upload(data)
                release(entry.mesh)
                entry.mesh=next
                entry.revision=entry.requested
                return next
            }
        }
        val snapshot=grid.snapshot()
        entry.requested=snapshot.revision
        entry.pending=worker.submit<D> { prepare(snapshot) }
        return entry.mesh
    }

    fun remove(grid:VoxelGrid) {
        val entry=entries.remove(grid) ?: return
        entry.pending?.cancel(false)
        release(entry.mesh)
    }

    fun reset() {
        worker.shutdownNow()
        entries.values.forEach { release(it.mesh) }
        entries.clear()
        worker=executor()
    }
}
