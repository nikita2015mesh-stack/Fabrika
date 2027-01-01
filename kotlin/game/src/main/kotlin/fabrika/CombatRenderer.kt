package fabrika

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.Texture
import java.nio.ByteOrder
import kotlin.math.*

private const val WIDTH = 256
private const val HEIGHT = 144
private val models = arrayOfNulls<CombatRenderer>(2)
private var lastModel: CombatRenderer? = null

fun disposeTanks() {
    for (model in models) model?.dispose()
    models.fill(null)
    lastModel = null
}

fun tankHit(x: Int, y: Int) = lastModel?.hit(x,y) ?: 0

fun FactoryGame.tank(plan: Plan, x: Int, y: Int, w: Int, h: Int, yaw: Float, pitch: Float,
                     enemy: Boolean = false, turret: Float = 0f, damage: CombatDamage? = null,
                     selected: Int = 0, zoom: Float = 1f, aux: Float = 0f, mode: Int = 0, build: Boolean = false) {
    if (w <= 0 || h <= 0) return
    val slot = if (enemy) 1 else 0
    val model = models[slot] ?: CombatRenderer().also { models[slot] = it }
    lastModel = model
    val key = ModelKey(plan,plan.parts.hashCode(),yaw,pitch,zoom*1.42f,enemy,turret,aux,selected,
        damage,damage?.count ?: 0,mode,build,if (build) plan.paid.keys.hashCode() else 0)
    if (key != model.key) {
        // A pending sprite in the same batch can still reference the old texture.
        batch.flush()
        model.update(key)
    }
    model.x = x
    model.y = y
    model.w = w
    model.h = h
    batch.color = Color.WHITE
    batch.draw(model.texture,x.toFloat(),720f-y-h,w.toFloat(),h.toFloat())
}

private data class ModelKey(
    val plan: Plan, val revision: Int, val yaw: Float, val pitch: Float, val scale: Float, val enemy: Boolean,
    val main: Float, val aux: Float, val selected: Int, val damage: CombatDamage?, val count: Int,
    val mode: Int, val build: Boolean, val paid: Int
)

private class CombatRenderer {
    private val pixmap = Pixmap(WIDTH,HEIGHT,Pixmap.Format.RGBA8888)
    private val pixels = IntArray(WIDTH*HEIGHT)
    private val buffer = pixmap.pixels.order(ByteOrder.BIG_ENDIAN).asIntBuffer()
    val texture = Texture(pixmap)
    private val depth = FloatArray(pixels.size)
    private val ids = IntArray(pixels.size)
    var key: ModelKey? = null
    var x = 0
    var y = 0
    var w = 0
    var h = 0
    private var baked = emptyMap<Int,List<CombatVoxel>>()

    fun hit(px: Int, py: Int): Int {
        if (px !in x until x+w || py !in y until y+h) return 0
        return ids[(py-y)*HEIGHT/h*WIDTH+(px-x)*WIDTH/w]
    }

    fun dispose() {
        texture.dispose()
        pixmap.dispose()
    }

    fun update(next: ModelKey) {
        val plan = next.plan
        val prev = key
        if (next.damage != null) baked = next.damage.cells
        else if (prev == null || prev.damage != null || prev.plan !== plan || prev.revision != next.revision ||
            prev.selected != next.selected || prev.enemy != next.enemy)
            baked = plan.parts.associate { it.id to bakeVoxels(it,false,next.enemy,next.selected) }
        key = next
        pixels.fill(0)
        ids.fill(0)
        depth.fill(Float.NEGATIVE_INFINITY)
        val c = cos(next.yaw)
        val s = sin(next.yaw)
        val up = sin(next.pitch)
        val flat = cos(next.pitch)
        val primary = plan.parts.filter { it.k == Kind.Башня }.maxByOrNull { it.x }
        for (p in plan.parts) {
            if (next.build && p.id !in plan.paid && p.id != next.selected) continue
            if (next.mode == 1 && !p.inside && p.k != Kind.Днище && p.id != next.selected) continue
            if (next.mode == 2 && p.id != next.selected && p.parent != next.selected && plan.find(next.selected)?.parent != p.id) continue
            var root = p
            if (next.main != 0f || next.aux != 0f) {
                for (j in 0 until 12) {
                    if (root.k == Kind.Башня) break
                    root = plan.find(root.parent) ?: break
                }
            }
            val angle = when {
                root.k != Kind.Башня -> 0f
                root === primary -> next.main
                next.aux != 0f && plan.parts.any { it.gun && it.parent == root.id && it.angle == 180 } -> next.aux-PI.toFloat()
                else -> next.aux
            }
            val cr = cos(angle)
            val sr = sin(angle)
            val tint = next.enemy && p.paint.color == 0 && next.damage != null
            for (cell in baked[p.id] ?: continue) {
                if (cell.hidden) continue
                val dx = cell.p.x-root.x
                val dy = cell.p.y-root.y
                val vx = root.x+dx*cr-dy*sr
                val vy = root.y+dx*sr+dy*cr
                val vz = cell.p.z+if (next.mode == 3) p.layer*3 else 0
                val forward = vx*s+vy*c
                val u = (128+(vx*c-vy*s)*next.scale).toInt()
                val v = (72+(forward*up-(vz-22)*flat)*next.scale).toInt()
                val d = forward*flat+vz*up
                val r = max(1,ceil(cell.step*next.scale*.72f).toInt())
                var rgb = cell.color
                if (tint && !cell.burnt) {
                    val g = (rgb shr 8) and 255
                    rgb = (min(255,(1.35f*g).toInt()) shl 16) or ((.54f*g).toInt() shl 8) or (.72f*(rgb and 255)).toInt()
                }
                val top = if (next.damage == null) mixVoxel(rgb,0xffffff,.09f) else rgb
                val side = if (next.damage == null) mixVoxel(rgb,0x0f171f,.09f) else rgb
                for (j in max(0,v-r) until min(HEIGHT,v+r)) {
                    for (i in max(0,u-r) until min(WIDTH,u+r)) {
                        val index = j*WIDTH+i
                        if (depth[index] > d) continue
                        depth[index] = d
                        ids[index] = p.id
                        val color = if (j < v-r/2) top else if (i < u) side else rgb
                        pixels[index] = (color shl 8) or 255
                    }
                }
            }
        }
        buffer.position(0)
        buffer.put(pixels)
        texture.draw(pixmap,0,0)
    }
}
