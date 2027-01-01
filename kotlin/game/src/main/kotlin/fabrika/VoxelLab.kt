package fabrika

import com.badlogic.gdx.*
import com.badlogic.gdx.graphics.*
import com.badlogic.gdx.math.Matrix4
import com.badlogic.gdx.math.Vector3

/** Separate lab for testing module meshes without changing the existing combat rules. */
class VoxelLab {
    private val camera=PerspectiveCamera(35f,1200f,720f)
    private val renderer=VoxelRenderer()
    private val models=mutableListOf<VoxelHull>()
    private val x=floatArrayOf(-3.7f,3.7f)
    private val goal=x.copyOf()
    private var physics:VehiclePhysics?=null
    private var active=0
    private var aim=.8f
    private var removed=0
    private val mvp=Matrix4()
    private val matrix=Matrix4()

    fun draw(g:FactoryGame,dt:Float) {
        if(models.isEmpty()) {
            physics=VehiclePhysics(false)
            models.add(VoxelHull(g.samples[0]))
            models.add(VoxelHull(g.samples[1]))
        }
        physics?.lab(x,goal,dt)
        renderer.begin(g)
        camera.position.set(1f,-14f,8f)
        camera.up.set(Vector3.Z)
        camera.lookAt(0f,0f,.9f)
        camera.near=.1f
        camera.far=60f
        camera.update()
        for(i in 0..1) {
            matrix.setToTranslation(x[i],0f,0f).rotate(Vector3.Z,180f*i)
            renderer.update(models[i],matrix,dt)
            renderer.model(models[i],mvp.set(camera.combined).mul(matrix))
        }
        for(model in models) renderer.fragments(model,camera.combined)
        renderer.end(g)
        g.btn(15,15,200,64,"< ЦЕХ") { g.garage() }
        g.text("ПОЛИГОН / ВОКСЕЛЬ 12.5 СМ",600,48,18,Color.GOLD)
        g.btn(982,15,202,64,"СБРОС") { reset() }
        for(i in 0..1) g.text("ТАНК ${i+1}   ${models[i].count}",285+i*630,137,15,if(i==active) Color.GOLD else Color.WHITE)
        g.text("ВЫСОТА ${(aim*100).toInt()} СМ    УДАЛЕНО $removed",600,564,15)
        g.btn(20,610,140,80,"<") { move(-.3f) }
        g.btn(165,610,140,80,">") { move(.3f) }
        g.btn(310,610,135,80,"НИЖЕ") { aim=(aim-CELL_METRES).coerceAtLeast(.05f) }
        g.btn(450,610,135,80,"ВЫШЕ") { aim=(aim+CELL_METRES).coerceAtMost(2.3f) }
        g.btn(590,610,285,80,"СМЕНА ТАНКА") { active=1-active }
        g.btn(880,610,300,80,"ОГОНЬ") {
            removed=models[1-active].fire(floatArrayOf(x[1]-x[0],.02f,aim),floatArrayOf(-1f,0f,0f))
        }
    }

    private fun move(delta:Float) {
        goal[active]=(goal[active]+delta).coerceIn(if(active==0) -4.5f else 2.5f,if(active==0) -2.5f else 4.5f)
    }
    private fun reset() {
        physics?.close()
        physics=null
        renderer.dispose()
        models.clear()
        x[0]=-3.7f; x[1]=3.7f
        x.copyInto(goal)
        active=0; removed=0; aim=.8f
    }
    fun dispose() = reset()
    fun dropTexture() = renderer.dispose()
}
