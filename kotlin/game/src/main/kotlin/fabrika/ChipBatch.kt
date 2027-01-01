package fabrika

import com.badlogic.gdx.Application
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.*
import com.badlogic.gdx.graphics.glutils.ShaderProgram
import com.badlogic.gdx.math.Matrix4
import com.badlogic.gdx.math.Vector3

/** A single indexed cube and a bounded stream of launch parameters per tank. */
class ChipBatch : AutoCloseable {
    private companion object {
        const val LIMIT=512
        const val STRIDE=8
        const val LIFE=1.6f
    }
    private val data=FloatArray(LIMIT*STRIDE)
    private val point=Vector3()
    private var time=0f
    private var serial=0
    var count=0
        private set
    // Keep a VAO bound until libGDX has disabled the instance attributes.
    // Mesh's default VAO backend unbinds it before InstanceBufferObject.unbind.
    private val vao=IntArray(1).also { Gdx.gl30.glGenVertexArrays(1,it,0) }
    private val cube=Mesh(Mesh.VertexDataType.VertexBufferObject,true,8,36,VertexAttribute.Position()).apply {
        setVertices(FloatArray(24) { i -> if((i/3 shr (i%3)) and 1==0) -.5f else .5f })
        setIndices(shortArrayOf(0,2,3,0,3,1, 4,5,7,4,7,6, 0,1,5,0,5,4,
            2,6,7,2,7,3, 0,4,6,0,6,2, 1,3,7,1,7,5))
        enableInstancedRendering(false,LIMIT,
            VertexAttribute(VertexAttributes.Usage.Generic,4,"i_start"),
            VertexAttribute(VertexAttributes.Usage.Generic,4,"i_colorSeed"))
    }
    private val header=if(Gdx.app.type==Application.ApplicationType.Android)
        "#version 300 es\nprecision highp float;\n" else "#version 150\n"
    private val shader=ShaderProgram(header+"""
        in vec3 a_position;
        in vec4 i_start;
        in vec4 i_colorSeed;
        uniform mat4 u_view;
        uniform float u_time;
        out vec3 tint;
        void main() {
            float t = u_time - i_start.w;
            float seed = i_colorSeed.w;
            float angle = seed * 2.399963;
            float speed = 1.4 + 3.2 * fract(seed * 0.317);
            vec3 p = i_start.xyz;
            float up = 1.5 + 3.0 * fract(seed * 0.713);
            float landing = (up + sqrt(up*up + 19.62 * max(p.z,0.0))) / 9.81;
            float flight = min(t,landing);
            p.xy += vec2(cos(angle),sin(angle)) * speed * flight;
            p.z = max(0.055,p.z + flight*(up-4.905*flight));
            float spin = angle + flight*speed*4.0;
            vec3 v = a_position;
            v.xz = mat2(cos(spin),sin(spin),-sin(spin),cos(spin))*v.xz;
            float scale = (0.055 + 0.065 * fract(seed*0.127)) * clamp((1.6-t)*4.0,0.0,1.0);
            tint = i_colorSeed.rgb * (0.93 + 0.5*v.z);
            gl_Position = u_view * vec4(p+v*scale,1.0);
        }
    """,header+"""
        in vec3 tint;
        out vec4 pixel;
        void main() { pixel=vec4(tint,1.0); }
    """).also { check(it.isCompiled) { it.log } }

    fun update(hull:VoxelHull,pose:Matrix4,dt:Float) {
        time+=dt.coerceIn(0f,.1f)
        var drop=0
        while(drop<count && time-data[drop*STRIDE+3]>=LIFE) drop++
        drop=maxOf(drop,count+hull.chips.size-LIMIT)
        if(drop>0) {
            data.copyInto(data,0,drop*STRIDE,count*STRIDE)
            count-=drop
        }
        if(count==0) time=0f
        if(drop==0 && hull.chips.isEmpty()) return
        while(hull.chips.isNotEmpty()) {
            val chip=hull.chips.removeFirst()
            point.set(chip.x,chip.y,chip.z).mul(pose)
            var k=count++*STRIDE
            data[k++]=point.x
            data[k++]=point.y
            data[k++]=point.z
            data[k++]=time
            data[k++]=(chip.rgb shr 16 and 255)/255f
            data[k++]=(chip.rgb shr 8 and 255)/255f
            data[k++]=(chip.rgb and 255)/255f
            data[k]=(serial++ and 4095).toFloat()
        }
        if(count>0) cube.setInstanceData(data,0,count*STRIDE)
    }

    fun draw(view:Matrix4) {
        if(count==0) return
        shader.bind()
        shader.setUniformMatrix("u_view",view)
        shader.setUniformf("u_time",time)
        Gdx.gl30.glBindVertexArray(vao[0])
        try { cube.render(shader,GL20.GL_TRIANGLES) }
        finally { Gdx.gl30.glBindVertexArray(0) }
    }

    override fun close() {
        cube.dispose()
        Gdx.gl30.glDeleteVertexArrays(1,vao,0)
        shader.dispose()
    }
}
