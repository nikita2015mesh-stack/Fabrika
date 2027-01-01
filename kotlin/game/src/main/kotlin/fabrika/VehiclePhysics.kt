package fabrika

import com.badlogic.gdx.math.Matrix4
import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.physics.bullet.Bullet
import com.badlogic.gdx.physics.bullet.collision.*
import com.badlogic.gdx.physics.bullet.dynamics.*
import kotlin.math.*

internal object NativePhysics {
    init { Bullet.init() }
    fun ready() = Unit
}

/** Planar tracked vehicles. City coordinates use the map scale, the lab uses metres. */
class VehiclePhysics(private val city:Boolean, private val streets:Streets=Streets()) : AutoCloseable {
    init { NativePhysics.ready() }
    private val config=btDefaultCollisionConfiguration()
    private val dispatcher=btCollisionDispatcher(config)
    private val broadphase=btDbvtBroadphase()
    private val solver=btSequentialImpulseConstraintSolver()
    private val world=btDiscreteDynamicsWorld(dispatcher,broadphase,solver,config)
    private val bodies=mutableListOf<Pair<btRigidBody,btBoxShape>>()
    private val tanks=arrayOfNulls<btRigidBody>(2)
    private val impulse=Vector3()
    private val pose=Matrix4()
    private val position=Vector3()
    private val fixed=1f/120
    private var remainder=0f
    private val versions=IntArray(16) { -1 }
    private val buildings=Array(16) { mutableListOf<btRigidBody>() }

    private fun syncBuildings() {
        for(i in buildings.indices) {
            if(versions[i]==streets.revisions[i]) continue
            versions[i]=streets.revisions[i]
            val pieces=buildings[i]
            for(body in pieces) {
                val pair=bodies.removeAt(bodies.indexOfFirst { it.first===body })
                world.removeRigidBody(body)
                body.dispose()
                pair.second.dispose()
            }
            pieces.clear()
            val x=5f+i%4*12
            val y=5f+i/4*12
            if(versions[i]==0) {
                pieces.add(box(x+3.5f,y+3.5f,3.5f,3.5f))
                continue
            }
            // Merge intact cells into horizontal runs only in the changed building.
            for(row in 0..27) {
                val cy=y+row*.25f+.125f
                var start=0
                for(col in 0..28) {
                    if(col<28 && streets.wall(x+col*.25f+.125f,cy)) continue
                    if(col>start) pieces.add(box(x+(start+col)*.125f,cy,(col-start)*.125f,.125f))
                    start=col+1
                }
            }
        }
    }

    init {
        world.setGravity(Vector3.Zero)
        if(city) {
            syncBuildings()
            for(edge in floatArrayOf(0f,52f)) {
                box(edge,26f,1f,26f)
                box(26f,edge,26f,1f)
            }
        } else {
            for(sign in listOf(-1f,1f)) {
                box(sign*7.2f,0f,.5f,5f)
                box(0f,sign*4.6f,8f,.5f)
            }
        }
    }

    private fun box(x:Float,y:Float,hx:Float,hy:Float,angle:Float=0f,mass:Float=0f):btRigidBody {
        val shape=btBoxShape(Vector3(hx,hy,.5f))
        val inertia=Vector3()
        if(mass>0) shape.calculateLocalInertia(mass,inertia)
        val body=btRigidBody(mass,null,shape,inertia)
        body.worldTransform=pose.setToTranslation(x,y,0f).rotateRad(Vector3.Z,angle)
        if(mass>0) {
            body.linearFactor=Vector3(1f,1f,0f)
            body.angularFactor=Vector3(0f,0f,1f)
            body.friction=.35f
        }
        world.addRigidBody(body)
        bodies.add(body to shape)
        return body
    }

    private inline fun advance(dt:Float,control:()->Unit) {
        remainder+=dt.coerceIn(0f,.1f)
        while(remainder>=fixed) {
            control()
            world.stepSimulation(fixed,0)
            remainder-=fixed
        }
    }

    fun drive(drivers:Array<CityDriver>,speed:FloatArray,yaw:FloatArray,dt:Float) {
        if(city) syncBuildings()
        for(i in drivers.indices) {
            val d=drivers[i]
            if(tanks[i]==null) tanks[i]=if(city) box(d.x,d.y,1.05f,.69f,d.hull,12000f)
                else box(d.x,d.y,2.2f,1.5f,d.hull,12000f)
        }
        advance(dt) {
            for(i in drivers.indices) {
                val tank=tanks[i]!!
                tank.activate()
                if(drivers[i].wreck.tracks==3) {
                    tank.linearVelocity=Vector3.Zero
                    tank.angularVelocity=Vector3.Zero
                    continue
                }
                pose.set(tank.worldTransform)
                val x=pose.`val`[Matrix4.M00]
                val y=pose.`val`[Matrix4.M10]
                val v=tank.linearVelocity
                val traction=(speed[i]-x*v.x-y*v.y)*4f
                val grip=(y*v.x-x*v.y)*18f
                tank.applyCentralImpulse(impulse.set(x*traction-y*grip,y*traction+x*grip,0f).scl(12000f*fixed))
                val turn=(yaw[i]-tank.angularVelocity.z)*12f
                tank.applyTorqueImpulse(impulse.set(0f,0f,turn*fixed/tank.invInertiaDiagLocal.z))
            }
        }
        for(i in drivers.indices) {
            val tank=tanks[i]!!
            pose.set(tank.worldTransform).getTranslation(position)
            val d=drivers[i]
            d.p=CityPoint(position.x,position.y)
            val x=pose.`val`[Matrix4.M00]
            val y=pose.`val`[Matrix4.M10]
            d.hull=atan2(y,x)
            val v=tank.linearVelocity
            d.speed=x*v.x+y*v.y
        }
    }

    override fun close() {
        for((body,shape) in bodies) {
            world.removeRigidBody(body)
            body.dispose()
            shape.dispose()
        }
        world.dispose()
        solver.dispose()
        broadphase.dispose()
        dispatcher.dispose()
        config.dispose()
    }
}
