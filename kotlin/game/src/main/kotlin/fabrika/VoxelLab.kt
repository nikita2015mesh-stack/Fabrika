package fabrika

import com.badlogic.gdx.*
import com.badlogic.gdx.Input.Keys
import kotlin.math.*
import com.badlogic.gdx.graphics.*
import com.badlogic.gdx.math.Matrix4
import com.badlogic.gdx.math.Vector3

/** Separate lab for testing module meshes without changing the existing combat rules. */
class VoxelLab {
    private val camera=PerspectiveCamera(35f,1200f,720f)
    private val renderer=VoxelRenderer()
    private lateinit var tanks:Array<CityDriver>
    private val speed=FloatArray(2)
    private val yaw=FloatArray(2)
    private val point=Vector3()
    private var physics:VehiclePhysics?=null
    private var active=0
    private var aim=.8f
    private var removed=0
    private val mvp=Matrix4()
    private val matrix=Matrix4()

    fun draw(g:FactoryGame,dt:Float) {
        if(physics==null) {
            physics=VehiclePhysics(false)
            tanks=Array(2) { i -> CityDriver(g.samples[i],i).apply {
                p=CityPoint(if(i==0) -3.7f else 3.7f,0f)
            } }
        }
        fun held(index:Int,key:Int)=if(Gdx.input.isKeyPressed(key) || g.fingers.values.any {
            it.y in 610f..690f && it.x >= 10+index*110 && it.x < 120+index*110
        }) 1f else 0f
        speed.fill(0f)
        yaw.fill(0f)
        speed[active]=2f*(held(1,Keys.W)-held(0,Keys.S))
        yaw[active]=1.2f*(held(2,Keys.A)-held(3,Keys.D))
        physics!!.drive(tanks,speed,yaw,dt)
        if(Gdx.input.isKeyJustPressed(Keys.SPACE)) fire()
        renderer.begin(g)
        camera.position.set(0f,-16f,11f)
        camera.up.set(Vector3.Z)
        camera.lookAt(0f,0f,.9f)
        camera.near=.1f
        camera.far=60f
        camera.update()
        for(i in 0..1) {
            val d=tanks[i]
            matrix.setToTranslation(d.x,d.y,0f).rotateRad(Vector3.Z,d.hull)
            renderer.update(tanks[i].wreck.hull,matrix,dt)
            renderer.model(tanks[i].wreck.hull,mvp.set(camera.combined).mul(matrix))
        }
        for(d in tanks) renderer.fragments(d.wreck.hull,camera.combined)
        renderer.end(g)
        val d=tanks[active]
        for(i in 0..48) {
            val r=i*.25f
            point.set(d.x+r*cos(d.hull),d.y+r*sin(d.hull),aim).prj(camera.combined)
            val px=((1+point.x)*600).toInt()
            val py=((1-point.y)*360).toInt()
            if(px in 0..1195 && py in 155..540) g.box(px-2,py-2,4,4,Color.GOLD)
        }
        g.btn(15,15,200,64,"< ЦЕХ") { g.garage() }
        g.text("ПОЛИГОН / ВОКСЕЛЬ 12.5 СМ",600,48,18,Color.GOLD)
        g.btn(982,15,202,64,"СБРОС") { reset() }
        for(i in 0..1) g.text("ТАНК ${i+1}   ${tanks[i].wreck.hull.count}",285+i*630,137,15,if(i==active) Color.GOLD else Color.WHITE)
        g.text("ВЫСОТА ${(aim*100).toInt()} СМ    УДАЛЕНО $removed",600,564,15)
        g.btn(10,610,110,80,"НАЗАД") {}
        g.btn(120,610,110,80,"ВПЕРЁД") {}
        g.btn(230,610,110,80,"ВЛЕВО") {}
        g.btn(340,610,110,80,"ВПРАВО") {}
        g.btn(450,610,110,80,"НИЖЕ") { aim=(aim-CELL_METRES).coerceAtLeast(.05f) }
        g.btn(560,610,110,80,"ВЫШЕ") { aim=(aim+CELL_METRES).coerceAtMost(2.3f) }
        g.btn(670,610,245,80,"СМЕНА ТАНКА") { active=1-active }
        g.btn(915,610,275,80,"ОГОНЬ") { fire() }
    }

    private fun fire() {
        val shooter=tanks[active]
        val target=tanks[1-active]
        // The voxel grids are in the target's local coordinate system.
        val delta=shooter.p-target.p
        val c=cos(target.hull)
        val s=sin(target.hull)
        val angle=shooter.hull-target.hull
        removed=target.wreck.hull.fire(
            floatArrayOf(delta.x*c+delta.y*s,delta.y*c-delta.x*s,aim),
            floatArrayOf(cos(angle),sin(angle),0f))
    }

    private fun reset() {
        physics?.close()
        physics=null
        renderer.dispose()
        active=0; removed=0; aim=.8f
    }
    fun dispose() = reset()
    fun dropTexture() = renderer.dispose()
}
