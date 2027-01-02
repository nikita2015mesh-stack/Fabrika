package fabrika

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Reads the .NET BinaryWriter saves from versions 2 to 6. */
fun loadLegacy(bytes: ByteArray): Pair<Factory, Workshop> {
    val input = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
    val f = Factory()
    var shop = Workshop()
    fun read(buffer: IntArray, start: Int = 0, end: Int = Factory.AREA * 3) {
        for (i in start until end) buffer[i] = input.get().toInt() and 255
    }
    // BinaryWriter prefixes a UTF-8 string with its byte count, in 7-bit groups.
    fun readJson(): String {
        var length = 0
        for (shift in 0..28 step 7) {
            val b = input.get().toInt() and 255
            require(shift < 28 || b <= 7)
            length = length or ((b and 127) shl shift)
            if (b < 128) {
                require(length <= input.remaining())
                return String(ByteArray(length).also { input.get(it) }, Charsets.UTF_8)
            }
        }
        error("Некорректная длина сохранения")
    }

    f.plates = input.int
    f.gears = input.int
    f.engines = input.int
    f.steps = input.int
    val buffers = listOf(f.kind, f.dir, f.cargo, f.branch)
    for (a in buffers) read(a,0,Factory.AREA)
    f.material.fill(1,0,Factory.AREA)
    if (input.hasRemaining()) {
        val stage = input.int
        val tanks = input.int
        val version = if (input.hasRemaining()) input.int else 3
        when (version) {
            3, 4 -> {
                val count = if (version == 3) listOf(0,8,16,22,30)[stage.coerceIn(0,4)] else stage
                if (count < 30) for (i in 0 until count) shop.current.paid[i+1] = Price.old(i)
            }
            5, 6 -> {
                shop = Workshop.decode(readJson())
                if (version == 6) {
                    f.open = input.int
                    f.surveyed = input.int
                    f.alloy = input.int
                    f.precision = input.int
                    for (a in buffers) read(a,Factory.AREA)
                    for (a in listOf(f.deposit, f.material, f.a, f.b)) read(a)
                }
            }
            else -> error("Версия сохранения $version")
        }
        shop.tanks = tanks
    }
    require(f.open in 1..3 && f.surveyed in f.open..3)
    require(f.kind.all { it in Factory.names.indices } && f.dir.all { it in 0..3 })
    require(f.deposit.all { it in 0..3 } && f.material.all { it in 0..21 })
    return f to shop
}

// Use explicit field names so Android shrinking cannot change saved blueprints.
internal object WorkshopCodec {
    private fun JsonObject.int(key: String, default: Int = 0) = get(key)?.asInt ?: default
    private fun JsonObject.array(key: String) = getAsJsonArray(key) ?: JsonArray()
    private fun JsonObject.obj(key: String) = getAsJsonObject(key) ?: JsonObject()
    private fun JsonObject.paint() = Paint(int("Color"), int("Pattern"), int("Scale", 5), int("Angle"), int("Wear"))
    private fun JsonObject.path(key: String) = array(key).mapTo(mutableListOf()) {
        val point = it.asJsonObject
        Vec(point["X"].asFloat, point["Y"].asFloat).also { v -> require(v.x.isFinite() && v.y.isFinite()) }
    }

    private fun readPart(node: JsonObject): Part {
        val p = Part(
            k = Kind.entries[node.int("K")],
            id = node.int("Id"),
            parent = node.int("Parent"),
            group = node.int("Group"),
            layer = node.int("Layer"),
            x = node.int("X"),
            y = node.int("Y"),
            z = node.int("Z"),
            l = node.int("L", 12),
            w = node.int("W", 10),
            h = node.int("H", 6),
            angle = node.int("Angle"),
            slope = node.int("Slope"),
            armor = node.int("Armor", 1),
            material = node.int("Material"),
            cylinders = node.int("Cylinders", 4),
            bore = node.int("Bore", 76),
            style = node.int("Style"),
            sector = node.int("Sector", 180),
            number = node.int("Number", 1),
            classic = node.int("Classic", -1),
            frontInset = node.int("FrontInset"),
            rearInset = node.int("RearInset"),
            topInset = node.int("TopInset"),
            paint = node.obj("Paint").paint(),
            points = node.path("Points"),
            profile = node.path("Profile"),
            mounts = node.array("Mounts").mapTo(mutableListOf()) { it.asInt }
        )
        require(p.id > 0 && p.classic in -1..29 && p.bore > 0 && p.h > 0 && p.w > 0 && p.l > 0)
        return p
    }

    fun decode(text: String): Workshop {
        val root = JsonParser.parseString(text).asJsonObject
        val workshop = Workshop()
        workshop.scheme = root.obj("Scheme").paint()
        workshop.tanks = root.int("Tanks")
        val plans = root.getAsJsonArray("Plans") ?: error("Отсутствуют чертежи")
        if (plans.size() == 0) return workshop
        workshop.plans.clear()
        for (item in plans) {
            val node = item.asJsonObject
            val plan = Plan(node["Name"]?.asString ?: "ПРОЕКТ")
            node.array("Parts").mapTo(plan.parts) { readPart(it.asJsonObject) }
            require(plan.parts.distinctBy { it.id }.size == plan.parts.size)
            plan.next = maxOf(node.int("Next"), (plan.parts.maxOfOrNull { it.id } ?: 0) + 1)
            for ((id,value) in node.obj("Work").entrySet()) plan.work[id.toInt()] = value.asInt
            for ((id,value) in node.obj("Paid").entrySet()) {
                val c = value.asJsonObject
                plan.paid[id.toInt()] = Price(c.int("P"), c.int("G"), c.int("E"))
            }
            workshop.plans.add(plan)
        }
        workshop.open(root.int("Index").coerceIn(workshop.plans.indices))
        return workshop
    }

    private fun Paint.toNode() = JsonObject().apply {
        addProperty("Color", color)
        addProperty("Pattern", pattern)
        addProperty("Scale", scale)
        addProperty("Angle", angle)
        addProperty("Wear", wear)
    }

    private fun path(points: List<Vec>) = JsonArray().apply {
        for (point in points) add(JsonObject().apply {
            addProperty("X", point.x)
            addProperty("Y", point.y)
        })
    }

    private fun writePart(p: Part) = JsonObject().apply {
        addProperty("K", p.k.ordinal)
        addProperty("Id", p.id)
        addProperty("Parent", p.parent)
        addProperty("Group", p.group)
        addProperty("Layer", p.layer)
        addProperty("X", p.x)
        addProperty("Y", p.y)
        addProperty("Z", p.z)
        addProperty("L", p.l)
        addProperty("W", p.w)
        addProperty("H", p.h)
        addProperty("Angle", p.angle)
        addProperty("Slope", p.slope)
        addProperty("Armor", p.armor)
        addProperty("Material", p.material)
        addProperty("Cylinders", p.cylinders)
        addProperty("Bore", p.bore)
        addProperty("Style", p.style)
        addProperty("Sector", p.sector)
        addProperty("Number", p.number)
        addProperty("Classic", p.classic)
        addProperty("FrontInset", p.frontInset)
        addProperty("RearInset", p.rearInset)
        addProperty("TopInset", p.topInset)
        add("Paint", p.paint.toNode())
        add("Points", path(p.points))
        add("Profile", path(p.profile))
        add("Mounts", JsonArray().apply { for (id in p.mounts) add(id) })
    }

    private fun writePlan(plan: Plan) = JsonObject().apply {
        addProperty("Name", plan.name)
        addProperty("Next", plan.next)
        add("Parts", JsonArray().apply { for (p in plan.parts) add(writePart(p)) })
        add("Work", JsonObject().apply { for ((id,count) in plan.work) addProperty(id.toString(),count) })
        add("Paid", JsonObject().apply {
            for ((id,price) in plan.paid) add(id.toString(), JsonObject().apply {
                addProperty("P", price.p)
                addProperty("G", price.g)
                addProperty("E", price.e)
            })
        })
    }

    fun encode(shop: Workshop): String = JsonObject().apply {
        addProperty("Index", shop.index)
        addProperty("Tanks", shop.tanks)
        add("Scheme", shop.scheme.toNode())
        add("Plans", JsonArray().apply { for (plan in shop.plans) add(writePlan(plan)) })
    }.toString()
}
