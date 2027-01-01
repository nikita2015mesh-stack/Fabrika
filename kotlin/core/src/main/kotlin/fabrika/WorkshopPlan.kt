package fabrika

enum class Kind {
    Подвеска,Каток,Звезда,Направляющее,Лента,Крыло,Экран,
    Днище,Борт,Лоб,Корма,Крыша,Перегородка,Надстройка,
    Мотор,Трансмиссия,Бак,Радиатор,Аккумулятор,Экипаж,Укладка,Прибор,
    Погон,Привод,Башня,Рубка,Ниша,Маска,Башенка,Люк,
    Ствол,Кожух,Насадка,Спарка,Модуль,
    Фара,Решетка,Выхлоп,Антенна,Трос,Ящик,Поручень,Трак,Болт,Накладка,Полоса,Номер,Эмблема,Пулемет,Ракетница
}

data class Price(val p: Int = 0, val g: Int = 0, val e: Int = 0) {
    operator fun plus(other: Price) = Price(p + other.p, g + other.g, e + other.e)
    override fun toString() = "${p}С ${g}Ш ${e}М"

    companion object {
        fun old(i: Int) = Price(
            when (i) {
                in 0..7 -> 1
                in 8..15, 24, 27 -> 2
                in 16..21 -> 0
                in 22..29 -> 1
                else -> 0
            },
            if (i in listOf(2, 3, 22, 23, 28)) 1 else 0,
            if (i in 16..17) 1 else 0
        )
    }
}

data class Paint(var color: Int = 0, var pattern: Int = 0, var scale: Int = 5, var angle: Int = 0, var wear: Int = 0)

private val classicNames = listOf(
        "ЛЕВЫЕ КАТКИ","ПРАВЫЕ КАТКИ","ЛЕВАЯ ЗВЕЗДА","ПРАВАЯ ЗВЕЗДА",
        "ЛЕВАЯ ЛЕНТА","ПРАВАЯ ЛЕНТА","ЛЕВЫЙ КОЖУХ","ПРАВЫЙ КОЖУХ",
        "ОСНОВАНИЕ","ЛЕВЫЙ БОРТ","ПРАВЫЙ БОРТ","ЛОБОВАЯ ПЛИТА",
        "КОРМОВАЯ ПЛИТА","ПАЛУБА","ЛЮК ВОДИТЕЛЯ","ФАРЫ",
        "ЛЕВЫЙ МОТОР","ПРАВЫЙ МОТОР","РЕМЕНЬ","РАДИАТОР","КРЫШКА МОТОРА","ВЫХЛОП",
        "ПОГОН","ПРИВОД","ОСНОВА БАШНИ","МАСКА","СТВОЛ","КРЫША БАШНИ","ЛЮК КОМАНДИРА","ЭМБЛЕМА"
)

data class Part(
    var k: Kind = Kind.Подвеска,
    var id: Int = 0, var parent: Int = 0, var group: Int = 0, var layer: Int = 0,
    var x: Int = 0, var y: Int = 0, var z: Int = 0, var l: Int = 12,
    var w: Int = 10, var h: Int = 6, var angle: Int = 0, var slope: Int = 0,
    var armor: Int = 1, var material: Int = 0, var cylinders: Int = 4, var bore: Int = 76,
    var style: Int = 0, var sector: Int = 180, var number: Int = 1, var classic: Int = -1,
    var frontInset: Int = 0, var rearInset: Int = 0, var topInset: Int = 0,
    var paint: Paint = Paint(),
    var points: MutableList<Vec> = mutableListOf(),
    var profile: MutableList<Vec> = mutableListOf(),
    var mounts: MutableList<Int> = mutableListOf()
) {
    val name get() = classicNames.getOrNull(classic) ?: k.name.uppercase()
    val gun get() = k == Kind.Ствол || k == Kind.Спарка
    val wheel get() = k in Kind.Каток..Kind.Направляющее
    val inside get() = k in Kind.Мотор..Kind.Прибор
    val pos get() = Vec(x, y)
    val width get() = if (gun) w + bore / 10f else w.toFloat()
    fun dependencies(): List<Int> = if (parent == 0) mounts else mounts + parent

    fun copy() = copy(
        paint = paint.copy(), points = points.toMutableList(),
        profile = profile.toMutableList(), mounts = mounts.toMutableList()
    )

    fun mirror() {
        y = -y
        angle = -angle
        points = points.map { Vec(it.x, -it.y) }.toMutableList()
    }
}

class Plan(var name: String = "ПРОЕКТ") {
    val parts = mutableListOf<Part>()
    val paid = mutableMapOf<Int, Price>()
    val work = mutableMapOf<Int, Int>()
    var next = 1

    fun find(id: Int) = parts.find { it.id == id }

    // Payment and work are reconciled on commit rather than copied by the editor.
    fun copy() = Plan(name).also { plan ->
        plan.next = next
        parts.mapTo(plan.parts) { it.copy() }
    }

    fun add(k: Kind, x: Int, y: Int, z: Int, l: Int, w: Int, h: Int, parent: Int = 0, layer: Int = 0): Part {
        val color = when {
            k <= Kind.Лента -> 2
            k >= Kind.Фара -> 3
            else -> 0
        }
        return Part(k, id = next++, x = x, y = y, z = z, l = l, w = w, h = h,
            parent = parent, layer = layer, paint = Paint(color)).also { parts.add(it) }
    }

    fun duplicate(p: Part, mirror: Boolean): Part {
        val q = p.copy()
        q.id = next++
        q.classic = -1
        if (mirror) q.mirror() else q.y += q.width.toInt() + 2
        parts.add(q)
        return q
    }

    fun row(side: Int, count: Int, radius: Int = 6) {
        require(count >= 2)
        val y = side * 33
        val mount = add(Kind.Подвеска,0,y,5,96,10,4)
        val wheels = MutableList(count) { i ->
            val kind = when (i) {
                0 -> Kind.Звезда
                count - 1 -> Kind.Направляющее
                else -> Kind.Каток
            }
            val wheel = add(kind,-43 + 86 * i / (count - 1),y,0,2 * radius,8,2 * radius,mount.id,1)
            wheel.group = mount.id
            wheel.id
        }
        add(Kind.Лента,0,y,0,102,14,14,mount.id,2).mounts = wheels
    }

    companion object {
        val sampleNames = listOf("КЛАССИКА", "РАЗВЕДЧИК", "ДВЕ БАШНИ", "САУ", "КОМЕТА")

        fun sample(n: Int): Plan {
            if (n == 0) return classic()
            val d = Plan(sampleNames[n])
            val floor = d.add(Kind.Днище,0,0,6,104,54,18)
            if (n == 4) floor.points = mutableListOf(Vec(-50,-27),Vec(10,-16),Vec(72,0),Vec(10,16),Vec(-50,27),Vec(-40,0))
            d.row(-1,7)
            d.row(1,7)
            d.add(Kind.Мотор,-31,0,7,16,14,10,floor.id,1)
            for (x in if (n == 2) listOf(-20,20) else listOf(10)) {
                val turret = if (n == 3) floor else d.add(Kind.Башня,x,0,24,36,32,14,floor.id,3)
                val gun = d.add(Kind.Ствол,x + (if (x < 0) -29 else 29),0,if (n == 3) 14 else 28,44,2,6,turret.id,4)
                gun.angle = if (x < 0) 180 else 0
                if (n == 3) gun.bore = 122
            }
            return d
        }

        private fun classic(): Plan {
            val d = Plan(sampleNames[0])
            fun part(k: Kind, x: Int, y: Int, z: Int, l: Int, w: Int, h: Int, parent: Int = 0) {
                val i = d.parts.size
                d.add(k,x,y,z,l,w,h,parent,i).classic = i
            }
            for (s in listOf(-1, 1)) part(Kind.Подвеска,4,s*34,0,96,10,12)
            for (s in listOf(-1, 1)) part(Kind.Звезда,-47,s*34,0,14,12,14,if (s < 0) 1 else 2)
            for (s in listOf(-1, 1)) part(Kind.Лента,-1,s*34,0,108,14,14,if (s < 0) 3 else 4)
            for (s in listOf(-1, 1)) part(Kind.Крыло,0,s*32,14,112,10,3,if (s < 0) 5 else 6)
            part(Kind.Днище,0,0,6,104,54,18)
            for (s in listOf(-1, 1)) part(Kind.Борт,0,s*23,7,100,10,17,9)
            part(Kind.Лоб,45,0,7,16,48,17,9)
            part(Kind.Корма,-47,0,7,12,48,17,9)
            part(Kind.Крыша,9,0,24,66,44,2,9)
            part(Kind.Люк,34,0,26,16,18,3,14)
            part(Kind.Фара,49,-19,24,6,6,5,12)
            for (s in listOf(-1, 1)) part(Kind.Мотор,-34,s*11,8,22,14,12,9)
            part(Kind.Трансмиссия,-48,0,7,6,22,10,9)
            part(Kind.Радиатор,-18,0,7,8,36,15,9)
            part(Kind.Крыша,-35,0,24,28,40,2,9)
            part(Kind.Выхлоп,-51,12,18,12,7,5,13)
            part(Kind.Погон,4,0,26,42,42,2,14)
            part(Kind.Привод,4,0,28,24,24,2,23)
            part(Kind.Башня,4,0,30,48,42,16,24)
            part(Kind.Маска,29,0,33,16,20,10,25)
            part(Kind.Ствол,57,0,34,48,2,7,26)
            part(Kind.Крыша,4,0,46,42,34,2,25)
            part(Kind.Люк,-5,0,48,18,18,3,28)
            part(Kind.Эмблема,15,0,48,10,10,1,28)
            return d
        }
    }
}
