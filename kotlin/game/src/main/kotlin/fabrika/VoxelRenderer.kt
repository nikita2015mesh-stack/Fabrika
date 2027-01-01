package fabrika

import com.badlogic.gdx.*
import com.badlogic.gdx.graphics.*
import com.badlogic.gdx.graphics.glutils.ShaderProgram
import com.badlogic.gdx.math.Matrix4
import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.utils.FloatArray as Vertices

/** A module keeps its mesh across frames until a voxel changes. */
internal class VoxelRenderer {
    private var shader:ShaderProgram?=null
    private val meshes=MeshCache(::vertices,::upload,Mesh::dispose)
    private val triangleCorners=intArrayOf(0,1,2,2,3,0)
    private val projection=Matrix4()
    private val pose=Matrix4()
    private val partMatrix=Matrix4()
    private val debris=mutableMapOf<VoxelHull,Debris>()
    private val chips=mutableMapOf<VoxelHull,ChipBatch>()
    fun update(hull:VoxelHull,world:Matrix4,dt:Float) {
        if(hull.chips.isNotEmpty()) chips.getOrPut(hull) { ChipBatch() }
        chips[hull]?.update(hull,world,dt)
        if(hull.fragments.isNotEmpty())
            debris.getOrPut(hull) { Debris(meshes::remove) }.spawn(hull,world)
        debris[hull]?.step(dt)
    }

    fun fragments(hull:VoxelHull,view:Matrix4) {
        val active=checkNotNull(shader)
        active.setUniformf("u_tint",1f,1f,1f)
        debris[hull]?.draw { grid,matrix ->
            active.setUniformMatrix("u_mvp",partMatrix.set(view).mul(matrix))
            meshes.geometry(grid)?.render(active,GL20.GL_TRIANGLES)
        }
        chips[hull]?.let {
            it.draw(view)
            active.bind()
        }
    }

    private fun program():ShaderProgram {
        val version=if(Gdx.app.type==Application.ApplicationType.Android) "#version 300 es\nprecision highp float;\n" else "#version 150\n"
        return ShaderProgram(version+"""
            in vec3 a_position;
            in vec3 a_color;
            uniform mat4 u_mvp;
            uniform vec3 u_tint;
            out vec3 tint;
            void main() {
                tint = a_color * u_tint;
                gl_Position = u_mvp * vec4(a_position,1.0);
            }
        """,version+"""
            in vec3 tint;
            out vec4 pixel;
            uniform float u_shadow;
            void main() { pixel = u_shadow > 0.0 ? vec4(0.0,0.0,0.0,u_shadow) : vec4(tint,1.0); }
        """).also { check(it.isCompiled) { it.log } }
    }

    private fun vertices(module:VoxelGrid):Vertices {
        val data=Vertices()
        module.mesh { corner,axis,side,w,h,rgb ->
            val u=(axis+1)%3
            val v=(axis+2)%3
            val shade=when(axis) { 2 -> if(side>0) 1.24f else .5f; 1 -> .95f; else -> .76f }
            for(i in triangleCorners) {
                for(a in 0..2) {
                    val offset=when { a==u && i in 1..2 -> w; a==v && i>=2 -> h; else -> 0 }
                    data.add((corner[a]+offset)*CELL_METRES)
                }
                data.add((rgb shr 16 and 255)*shade/255,(rgb shr 8 and 255)*shade/255,(rgb and 255)*shade/255)
            }
        }
        return data
    }

    private fun upload(data:Vertices)=Mesh(true,data.size/6,0,VertexAttribute.Position(),
        VertexAttribute(VertexAttributes.Usage.ColorUnpacked,3,"a_color")).setVertices(data.items,0,data.size)

    fun begin(g:FactoryGame) {
        g.batch.end()
        Gdx.gl.glEnable(GL20.GL_DEPTH_TEST)
        Gdx.gl.glDepthMask(true)
        Gdx.gl.glClear(GL20.GL_DEPTH_BUFFER_BIT)
        val active=shader ?: program().also { shader=it }
        active.bind()
        active.setUniformf("u_tint",1f,1f,1f)
    }

    fun end(g:FactoryGame) {
        Gdx.gl.glDisable(GL20.GL_DEPTH_TEST)
        g.batch.begin()
    }

    // Keep the same mesh revision for both passes even if a worker finishes mid-frame.
    private class Part {
        lateinit var mesh:Mesh
        val transform=Matrix4()
        var red=false
    }
    private val parts=mutableListOf<Part>()
    private var count=0
    private val ground=Matrix4().apply {
        `val`[Matrix4.M02]=.62f
        `val`[Matrix4.M12]=-.38f
        `val`[Matrix4.M22]=0f
    }
    private val shadowView=Matrix4()

    private fun queue(grid:VoxelGrid,transform:Matrix4,red:Boolean=false) {
        val mesh=meshes.geometry(grid) ?: return
        if(count==parts.size) parts.add(Part())
        val part=parts[count++]
        part.mesh=mesh
        part.transform.set(transform)
        part.red=red
    }

    fun model(hull:VoxelHull,world:Matrix4) {
        for(grid in hull.modules) queue(grid,world)
    }

    fun drawModels(view:Matrix4) {
        val active=checkNotNull(shader)
        val gl=Gdx.gl
        shadowView.set(view).mul(ground)
        // Equal depth + strict LESS blends each covered pixel only once, including overlaps.
        gl.glDepthFunc(GL20.GL_LESS)
        gl.glDepthRangef(0f,0f)
        gl.glEnable(GL20.GL_BLEND)
        gl.glBlendFunc(GL20.GL_SRC_ALPHA,GL20.GL_ONE_MINUS_SRC_ALPHA)
        active.setUniformf("u_shadow",.40f)
        for(i in 0 until count) {
            val part=parts[i]
            active.setUniformMatrix("u_mvp",partMatrix.set(shadowView).mul(part.transform))
            part.mesh.render(active,GL20.GL_TRIANGLES)
        }
        gl.glDisable(GL20.GL_BLEND)
        gl.glDepthRangef(0f,1f)
        gl.glClear(GL20.GL_DEPTH_BUFFER_BIT)
        active.setUniformf("u_shadow",0f)
        for(i in 0 until count) {
            val part=parts[i]
            if(part.red) active.setUniformf("u_tint",1.75f,.5f,.64f)
            else active.setUniformf("u_tint",1f,1f,1f)
            active.setUniformMatrix("u_mvp",partMatrix.set(view).mul(part.transform))
            part.mesh.render(active,GL20.GL_TRIANGLES)
        }
        count=0
    }
    fun world(d:CityDriver) = Matrix4().setToTranslation(d.x,d.y,0f).rotateRad(Vector3.Z,d.hull)

    fun cityTank(g:FactoryGame,d:CityDriver,enemy:Boolean,x:Int,y:Int,size:Int,yaw:Float,pitch:Float) {
        begin(g)
        // Plan coordinates use three drawing units per 12.5 cm cell.
        val unit=CELL_METRES/3f
        val scale=size*1.48f/(256*unit)
        projection.setToOrtho2D(0f,0f,1200f,720f,-5000f,5000f)
        pose.set(projection).translate(x.toFloat(),720f-y,0f).scale(scale,scale,-scale)
            .rotateRad(Vector3.X,-CITY_PI/2-pitch)
            .translate(0f,0f,-22f*unit)
        for((i,grid) in d.wreck.hull.modules.withIndex()) {
            val part=d.plan.parts[i]
            val pivot=d.wreck.pivot(part)
            partMatrix.setToRotationRad(Vector3.Z,yaw)
            if(pivot!=null) {
                val angle=d.wreck.rotation(pivot,d.aim-d.hull,d.aux-d.hull)
                partMatrix.translate(pivot.x*unit,pivot.y*unit,0f).rotateRad(Vector3.Z,angle)
                    .translate(-pivot.x*unit,-pivot.y*unit,0f)
            }
            queue(grid,partMatrix,enemy && part.paint.color==0)
        }
        drawModels(pose)
        fragments(d.wreck.hull,pose.rotateRad(Vector3.Z,yaw).mul(world(d).inv()))
        end(g)
    }

    fun dispose() {
        parts.clear()
        count=0
        meshes.reset()
        debris.values.forEach { it.dispose() }
        debris.clear()
        chips.values.forEach { it.close() }
        chips.clear()
        shader?.dispose()
        shader=null
    }
}
