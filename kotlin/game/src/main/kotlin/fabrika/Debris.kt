package fabrika

import com.badlogic.gdx.math.Matrix4
import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.physics.bullet.Bullet
import com.badlogic.gdx.physics.bullet.collision.*
import com.badlogic.gdx.physics.bullet.dynamics.*

/** Cosmetic simulation in metres. Only the voxel split is replicated over LAN. */
class Debris(private val release:(VoxelGrid)->Unit) {
    companion object { init { Bullet.init() } }
    private val config=btDefaultCollisionConfiguration()
    private val dispatcher=btCollisionDispatcher(config)
    private val broadphase=btDbvtBroadphase()
    private val solver=btSequentialImpulseConstraintSolver()
    private val world=btDiscreteDynamicsWorld(dispatcher,broadphase,solver,config)
    private val plane=btStaticPlaneShape(Vector3.Z,0f)
    private val ground=btRigidBody(0f,null,plane,Vector3.Zero)
    private class Piece(val grid:VoxelGrid,val shape:btBoxShape,val body:btRigidBody,
                        val center:Vector3,var age:Float=0f)
    private val pieces=ArrayDeque<Piece>()
    init {
        world.setGravity(Vector3(0f,0f,-9.81f))
        world.addRigidBody(ground)
    }

    fun spawn(hull:VoxelHull,pose:Matrix4) {
        while(hull.fragments.isNotEmpty()) {
            if(pieces.size>=32) remove()
            val (grid,pivot,angle)=hull.fragments.removeFirst()
            val transform=Matrix4(pose)
            if(pivot!=null) {
                val x=pivot.x*CELL_METRES/3
                val y=pivot.y*CELL_METRES/3
                transform.translate(x,y,0f).rotateRad(Vector3.Z,angle).translate(-x,-y,0f)
            }
            val half=Vector3(grid.size[0].toFloat(),grid.size[1].toFloat(),grid.size[2].toFloat()).scl(CELL_METRES/2)
            val center=Vector3(grid.start[0].toFloat(),grid.start[1].toFloat(),grid.start[2].toFloat())
                .scl(CELL_METRES).add(half)
            val shape=btBoxShape(half)
            val mass=grid.count*2f
            val inertia=Vector3()
            shape.calculateLocalInertia(mass,inertia)
            val body=btRigidBody(mass,null,shape,inertia)
            body.worldTransform=transform.translate(center)
            body.restitution=.26f
            val sign=if(center.y<0) -1f else 1f
            body.linearVelocity=Vector3(center.x,sign*2f,3.2f).rot(transform)
            body.angularVelocity=Vector3(sign*4f,3f,-2f)
            world.addRigidBody(body)
            pieces.add(Piece(grid,shape,body,center))
        }
    }

    fun step(dt:Float) {
        val delta=dt.coerceIn(0f,.1f)
        if(pieces.isEmpty()) return
        world.stepSimulation(delta,12,1f/120)
        for(piece in pieces) piece.age+=delta
        while(pieces.isNotEmpty() && pieces.first().age>=6f) remove()
    }

    fun draw(emit:(VoxelGrid,Matrix4)->Unit) {
        for(p in pieces) {
            val c=p.center
            emit(p.grid,Matrix4(p.body.worldTransform).translate(-c.x,-c.y,-c.z))
        }
    }

    private fun remove() {
        val p=pieces.removeFirst()
        world.removeRigidBody(p.body)
        p.body.dispose()
        p.shape.dispose()
        release(p.grid)
    }

    fun dispose() {
        while(pieces.isNotEmpty()) remove()
        world.removeRigidBody(ground)
        ground.dispose()
        plane.dispose()
        world.dispose()
        solver.dispose()
        broadphase.dispose()
        dispatcher.dispose()
        config.dispose()
    }
}
