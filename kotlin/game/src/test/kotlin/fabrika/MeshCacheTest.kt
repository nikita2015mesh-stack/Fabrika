package fabrika

import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.Assert.*
import org.junit.Test

class MeshCacheTest {
    private val grid=VoxelGrid(1,IntArray(3),intArrayOf(2,1,1))
    private val render=Thread.currentThread()
    private val uploads=mutableListOf<Int>()
    private val released=mutableListOf<Int>()
    private val started=CountDownLatch(1)
    private val resume=CountDownLatch(1)
    private val cache=MeshCache({ snapshot:VoxelGrid ->
        if(snapshot.revision==2) {
            check(Thread.currentThread()!==render)
            started.countDown()
            check(resume.await(5,TimeUnit.SECONDS))
            check(snapshot.count==2)
            snapshot.mesh { _,_,_,_,_,rgb -> check(rgb==11 || rgb==22) }
        }
        snapshot.revision
    }, { revision ->
        check(Thread.currentThread()===render)
        uploads.add(revision)
        revision
    }, {
        check(Thread.currentThread()===render)
        released.add(it)
    })

    private fun startRebuild() {
        grid.fill(0,0,0,11)
        assertEquals(1,cache.geometry(grid))
        grid.fill(1,0,0,22)
        assertEquals(1,cache.geometry(grid))
        assertTrue(started.await(5,TimeUnit.SECONDS))
    }

    @Test fun rapidChangesSkipStaleUpload() {
        try {
            startRebuild()
            grid.fill(0,0,0,33)
            assertEquals(1,cache.geometry(grid))
            resume.countDown()
            val deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(5)
            while(cache.geometry(grid)!=3) {
                check(System.nanoTime()<deadline)
                Thread.sleep(1)
            }
            assertEquals(listOf(1,3),uploads)
            assertEquals(listOf(1),released)
            grid.clear()
            assertNull(cache.geometry(grid))
            assertEquals(listOf(1,3),released)
        } finally { resume.countDown(); cache.reset() }
    }

    @Test fun resetDropsPendingWorkAndAllowsReuse() {
        try {
            startRebuild()
            cache.reset()
            grid.fill(0,0,0,33)
            assertEquals(3,cache.geometry(grid))
            assertEquals(listOf(1,3),uploads)
            assertEquals(listOf(1),released)
        } finally { resume.countDown(); cache.reset() }
    }
}
