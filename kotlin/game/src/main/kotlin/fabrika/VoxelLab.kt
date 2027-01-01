package fabrika

import com.badlogic.gdx.*
import com.badlogic.gdx.graphics.*
import com.badlogic.gdx.graphics.glutils.ShaderProgram
import com.badlogic.gdx.math.Matrix4
import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.utils.FloatArray as Vertices

/** Separate lab for testing module meshes without changing the existing combat rules. */
class VoxelLab {
    private val camera=PerspectiveCamera(35f,1200f,720f)
    private var shader:ShaderProgram?=null
    private val models=mutableListOf<VoxelHull>()
    private val meshes=mutableMapOf<VoxelGrid,Pair<Int,Mesh?>>()
    private val x=floatArrayOf(-3.7f,3.7f)
    private var active=0
    private var aim=.8f
    private var removed=0
    private val mvp=Matrix4()
    private val matrix=Matrix4()

    private fun program():ShaderProgram {
        val version=if(Gdx.app.type==Application.ApplicationType.Android) "#version 300 es\nprecision highp float;\n" else "#version 150\n"
        return ShaderProgram(version+"""
            in vec3 a_position;
            in vec3 a_color;
            uniform mat4 u_mvp;
            out vec3 tint;
            void main() {
                tint = a_color;
                gl_Position = u_mvp * vec4(a_position,1.0);
            }
        """,version+"""
            in vec3 tint;
            out vec4 pixel;
            void main() { pixel=vec4(tint,1.0); }
        """).also { check(it.isCompiled) { it.log } }
    }

    private fun geometry(module:VoxelGrid):Mesh? {
        val previous=meshes[module]
        if(previous?.first==module.revision) return previous.second
        previous?.second?.dispose()
        val data=Vertices()
        module.mesh { corner,axis,side,w,h,rgb ->
            val u=(axis+1)%3
            val v=(axis+2)%3
            val shade=when(axis) { 2 -> if(side>0) 1.24f else .5f; 1 -> .95f; else -> .76f }
            for(i in intArrayOf(0,1,2,2,3,0)) {
                for(a in 0..2) {
                    val offset=when { a==u && i in 1..2 -> w; a==v && i>=2 -> h; else -> 0 }
                    data.add((corner[a]+offset)*CELL_METRES)
                }
                data.add((rgb shr 16 and 255)*shade/255,(rgb shr 8 and 255)*shade/255,(rgb and 255)*shade/255)
            }
        }
        val mesh=if(data.size==0) null else Mesh(true,data.size/6,0,VertexAttribute.Position(),
            VertexAttribute(VertexAttributes.Usage.ColorUnpacked,3,"a_color")).setVertices(data.items,0,data.size)
        meshes[module]=module.revision to mesh
        return mesh
    }

    fun draw(g:FactoryGame,dt:Float) {
        if(models.isEmpty()) {
            models.add(VoxelHull(g.samples[0]))
            models.add(VoxelHull(g.samples[1]))
        }
        g.batch.end()
        val gl=Gdx.gl
        gl.glEnable(GL20.GL_DEPTH_TEST)
        gl.glDepthMask(true)
        gl.glClear(GL20.GL_DEPTH_BUFFER_BIT)
        val program=shader ?: program().also { shader=it }
        camera.position.set(1f,-14f,8f)
        camera.up.set(Vector3.Z)
        camera.lookAt(0f,0f,.9f)
        camera.near=.1f
        camera.far=60f
        camera.update()
        program.bind()
        for(i in 0..1) {
            matrix.setToTranslation(x[i],0f,0f).rotate(Vector3.Z,180f*i)
            program.setUniformMatrix("u_mvp",mvp.set(camera.combined).mul(matrix))
            for(part in models[i].modules) geometry(part)?.render(program,GL20.GL_TRIANGLES)
        }
        gl.glDisable(GL20.GL_DEPTH_TEST)
        g.batch.begin()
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
        x[active]=(x[active]+delta).coerceIn(if(active==0) -4.5f else 2.5f,if(active==0) -2.5f else 4.5f)
    }
    private fun reset() {
        for(pair in meshes.values) pair.second?.dispose()
        meshes.clear()
        models.clear()
        x[0]=-3.7f; x[1]=3.7f
        active=0; removed=0; aim=.8f
    }
    fun dispose() { reset(); shader?.dispose(); shader=null }
}
