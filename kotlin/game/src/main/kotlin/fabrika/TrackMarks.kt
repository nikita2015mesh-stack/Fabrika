package fabrika

import kotlin.math.*

/** Local, battle-long tread impressions on the 52 m street map. */
internal class TrackMarks(drivers: Array<CityDriver>) {
    private companion object {
        const val SCALE = 12
        const val SIZE = 52 * SCALE
        const val STEP = .25f
    }

    private val cells = ByteArray(SIZE * SIZE)
    var revision = 0
        private set

    private class Belt(val driver: CityDriver, part: Part) {
        private val unit = CELL_METRES / 3f
        val along = part.x * unit
        val across = part.y * unit
        val halfWidth = part.w * unit / 2
        var x = driver.x + along*cos(driver.hull) - across*sin(driver.hull)
        var y = driver.y + along*sin(driver.hull) + across*cos(driver.hull)
        var remainder = 0f
    }

    private val belts = drivers.flatMap { driver ->
        driver.plan.parts.filter { it.k == Kind.Лента }.map { Belt(driver,it) }
    }

    fun shade(x: Float, y: Float): Float {
        if (x < 0 || y < 0 || x >= 52 || y >= 52) return 0f
        return cells[(y*SCALE).toInt()*SIZE + (x*SCALE).toInt()] * .01f
    }

    fun update() {
        for (belt in belts) {
            val d = belt.driver
            val c = cos(d.hull)
            val s = sin(d.hull)
            val x = d.x + belt.along*c - belt.across*s
            val y = d.y + belt.along*s + belt.across*c
            val dx = x - belt.x
            val dy = y - belt.y
            val distance = sqrt(dx*dx + dy*dy)
            if (distance == 0f) continue
            // Do not connect disconnected positions after a network correction.
            if (distance > 3f) belt.remainder = 0f
            else {
                var offset = STEP - belt.remainder
                while (offset <= distance) {
                    stamp(belt.x + dx*(offset/distance), belt.y + dy*(offset/distance), c,s,belt.halfWidth)
                    offset += STEP
                }
                belt.remainder = (distance + STEP - offset).coerceIn(0f,STEP)
            }
            belt.x = x
            belt.y = y
        }
    }

    private fun stamp(x: Float, y: Float, c: Float, s: Float, width: Float) {
        val radius = width + .13f
        for (j in max(0,((y-radius)*SCALE).toInt())..min(SIZE-1,((y+radius)*SCALE).toInt())) {
            for (i in max(0,((x-radius)*SCALE).toInt())..min(SIZE-1,((x+radius)*SCALE).toInt())) {
                val dx = (i+.5f)/SCALE - x
                val dy = (j+.5f)/SCALE - y
                val lateral = abs(dy*c - dx*s)
                val along = abs(dx*c + dy*s)
                if (lateral > width || along > .125f) continue
                val shade = if (along < .074f || lateral > width*.78f) 48 else 17
                val index = j*SIZE + i
                if (cells[index] < shade) {
                    cells[index] = shade.toByte()
                    revision++
                }
            }
        }
    }
}
