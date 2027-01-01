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
class VehiclePhysics(city:Boolean) : AutoCloseable {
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

    init {
        world.setGravity(Vector3.Zero)
        if(city) {
            for(i in 0..3) for(j in 0..3) box(8.5f+12*i,8.5f+12*j,3.5f,3.5f)
            for(edge in floatArrayOf(0f,52f)) {
                box(edge,26f,1f,26f)
                box(26f,edge,26f,1f)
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
        for(i in drivers.indices) {
            val d=drivers[i]
            if(tanks[i]==null) tanks[i]=box(d.x,d.y,1.05f,.69f,d.hull,12000f)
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

    fun lab(x:FloatArray,goal:FloatArray,dt:Float) {
        for(i in x.indices) if(tanks[i]==null) tanks[i]=box(x[i],0f,2.2f,1.5f,0f,12000f)
        advance(dt) {
            for(i in x.indices) {
                val tank=tanks[i]!!
                val error=goal[i]-tank.worldTransform.getTranslation(position).x
                tank.activate()
                val acceleration=100*error-20*tank.linearVelocity.x
                tank.applyCentralImpulse(impulse.set(12000f*fixed*acceleration,0f,0f))
            }
        }
        for(i in x.indices) x[i]=tanks[i]!!.worldTransform.getTranslation(position).x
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
