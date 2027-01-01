package fabrika

data class Recipe(val name: String, val cost: Int, val motors: Int, val left: Int,
                  val right: Int, val output: Int, val icon: Int)

class Factory {
    companion object {
        const val WIDTH = 10
        const val AREA = 50
        val recipes = listOf(
            Recipe("ПРОКАТ",8,0,1,0,6,5),
            Recipe("ВАЛЬЦЫ",9,0,1,0,7,3),
            Recipe("ВОЛОЧИЛЬНЯ",10,0,2,0,8,7),
            Recipe("РЕЗАК",8,0,7,0,9,3),
            Recipe("КОНВЕРТЕР",14,0,6,1,10,8),
            Recipe("ТОКАРНЫЙ",12,0,6,0,11,6),
            Recipe("ГИБОЧНЫЙ",12,0,9,0,12,5),
            Recipe("НАМОТЧИК",14,0,8,6,13,7),
            Recipe("БРОНЕЦЕХ",20,1,10,3,14,5),
            Recipe("БАЛАНСИР",18,0,11,13,15,6),
            Recipe("ФРЕЗЕР",12,0,12,6,16,3),
            Recipe("МОТОРНЫЙ",22,0,15,10,17,6),
            Recipe("ЛИТЕЙНАЯ",9,0,1,0,18,2),
            Recipe("РАСТОЧКА",10,0,18,0,19,7),
            Recipe("НАВИВКА",14,0,9,2,20,6),
            Recipe("РЕДУКТОР",18,0,19,16,5,5),
            Recipe("СВАРКА",18,0,10,2,4,8),
            Recipe("АМОРТИЗАТОР",21,1,20,11,21,7),
            Recipe("КОМПОЗИТ",24,1,21,14,5,8),
            Recipe("ДИНАМО",20,1,13,21,17,6)
        )
        val process = List<Recipe?>(10) { null } + listOf(
            Recipe("ТИГЕЛЬ",18,0,1,2,4,8),
            Recipe("СТАНОК",24,1,4,3,5,5), null
        ) + recipes
        val names = listOf("СНОС","БУР","ЛЕНТА","ПЕЧЬ","ДРОБИЛКА","ДЕЛИТЕЛЬ","ПРЕСС","СБОРЩИК","ТУРБОБУР","ИНДУКТОР","ТИГЕЛЬ","СТАНОК","СКЛАД") + recipes.map { it.name }
        val costs = listOf(0,6,1,6,10,4,12,16,15,20,18,24,5) + recipes.map { it.cost }
        val motors = listOf(0,0,0,0,0,0,0,0,1,2,0,1,0) + recipes.map { it.motors }
        fun rotary(k: Int) = k in 1..2 || k in 4..5 || k == 8 || k in 10..11 || k >= 13
    }

    var plates = 18
    var gears = 0
    var engines = 0
    var precision = 0
    var alloy = 0
    var steps = 0
    var open = 1
    var surveyed = 1
    val deposit = IntArray(AREA * 3).apply { for (i in listOf(11,12,31,32,37,38)) this[i] = 1 }
    val kind = IntArray(deposit.size)
    val dir = IntArray(deposit.size)
    val cargo = IntArray(deposit.size)
    val material = IntArray(deposit.size)
    val branch = IntArray(deposit.size)
    val a = IntArray(deposit.size)
    val b = IntArray(deposit.size)
    private val incoming = IntArray(deposit.size)

    fun explore(): String {
        if (open >= 3) return "ВСЕ УЧАСТКИ ОТКРЫТЫ"
        val capital = plates + kind.sumOf { costs[it] }
        if (surveyed == open) {
            if (capital < 20 || plates < 8) return "НУЖНО 8 СЛИТКОВ И ЗАПАС 12"
            plates -= 8
            val sites = (AREA * open until AREA * (open + 1)).filter { it % WIDTH in 1..8 }.shuffled()
            for (j in 0..7) deposit[sites[j]] = when (j) {
                in 0..2 -> 1
                in 3..5 -> open + 1
                else -> 2
            }
            surveyed++
            return "РАЗВЕДКА ЗАВЕРШЕНА"
        }
        if (open == 1) {
            if (capital < 42 || plates < 30 || gears < 3) return "НУЖНО 30 СЛ. 3 Ш. И ЗАПАС 12"
            plates -= 30
            gears -= 3
        } else {
            if (alloy < 5 || engines < 2) return "НУЖНО 5 СПЛАВОВ И 2 МОТОРА"
            alloy -= 5
            engines -= 2
        }
        open++
        return "УЧАСТОК ОТКРЫТ"
    }

    fun build(i: Int, tool: Int, direction: Int = 0): String {
        if (i !in 0 until open * AREA) return "УЧАСТОК ЗАКРЫТ"
        require(tool in names.indices && direction in 0..3)
        val old = kind[i]
        when {
            (tool == 1 || tool == 8) && deposit[i] == 0 -> return "БУР СТАВЬ НА РУДУ"
            tool != 0 && old != 0 && old != tool -> return "СНАЧАЛА СНЕСИ"
            old == tool -> {
                if (tool in 6..7) branch[i] = branch[i] xor 1
                if (rotary(tool)) dir[i] = (dir[i] + 1) % 4
                return ""
            }
            plates < costs[tool] -> return "МАЛО СЛИТКОВ"
            engines < motors[tool] -> return "МАЛО МОТОРОВ"
        }
        plates += costs[old] - costs[tool]
        engines += motors[old] - motors[tool]
        waiting[i] = false
        kind[i] = tool
        dir[i] = direction
        for (buffer in listOf(a,b,material,cargo,branch)) buffer[i] = 0
        return ""
    }

    fun next(i: Int, turn: Int = 0): Int = when ((dir[i] + turn) % 4) {
        0 -> if (i % WIDTH < WIDTH - 1) i + 1 else if (i / AREA + 1 < open) i + AREA - WIDTH + 1 else -1
        1 -> if (i % AREA < AREA - WIDTH) i + WIDTH else -1
        2 -> if (i % WIDTH > 0) i - 1 else if (i >= AREA) i - AREA + WIDTH - 1 else -1
        else -> if (i % AREA >= WIDTH) i - WIDTH else -1
    }

    val waiting = BooleanArray(kind.size)
    fun curve(i:Int):Int {
        fun feeds(turn:Int):Boolean {
            val j=next(i,turn)
            return j>=0 && rotary(kind[j]) && (next(j)==i || kind[j]==5 && next(j,1)==i)
        }
        if(kind[i]!=2 || feeds(2)) return 0
        return (if(feeds(1)) 1 else 0)-(if(feeds(3)) 1 else 0)
    }

    fun tick() {
        steps++
        incoming.fill(0)
        val cells = 0 until open * AREA
        for (i in cells) {
            val k = kind[i]
            when (k) {
                1,8 -> { material[i] = deposit[i]; cargo[i] = if (k == 1) 1 else 2 }
                3,9 -> { plates += cargo[i] * (if (k == 9) 2 else 1); cargo[i] = 0 }
                6 -> if (branch[i] == 0 && steps % 4 == 0 && plates >= 4) { plates -= 2; gears++ }
                7 -> if (branch[i] == 0 && steps % 6 == 0) {
                    if (precision > 0) { precision--; engines += 2 }
                    else if (gears >= 2 && plates >= 2) { gears -= 2; plates -= 2; engines++ }
                }
                12 -> {
                    when (material[i]) {
                        4 -> alloy += cargo[i]
                        5 -> precision += cargo[i]
                        16 -> gears += cargo[i]
                        17 -> engines += cargo[i]
                        18 -> plates += cargo[i]
                    }
                    cargo[i] = 0
                }
                else -> process[k]?.let { r ->
                    if (cargo[i] == 0 && a[i] > 0 && (r.right == 0 || b[i] > 0)) {
                        a[i]--
                        if (r.right != 0) b[i]--
                        cargo[i] = 1
                        material[i] = r.output
                    }
                }
            }
        }
        // Reserve each destination until the next tick to prevent double moves.
        for (i in cells) {
            if (cargo[i] == 0) continue
            val ways = if (kind[i] == 5) 2 else 1
            for (n in 0 until ways) {
                val turn = (branch[i] + n) % ways
                val j = next(i, turn)
                if (j < 0) continue
                val m = material[i]
                val target = process[kind[j]]
                if (target != null) {
                    val bin = when (m) {
                        target.left -> a
                        target.right -> b
                        else -> continue
                    }
                    if (bin[j] + cargo[i] > 8) continue
                    bin[j] += cargo[i]
                } else {
                    if (cargo[j] != 0 || incoming[j] != 0) continue
                    val accepts = when (kind[j]) {
                        2,5 -> true
                        3,9 -> m == 1
                        4 -> m <= 3
                        12 -> m in 4..5 || m in 16..18
                        else -> false
                    }
                    if (!accepts) continue
                    material[j] = m
                    incoming[j] = if (kind[i] == 4) minOf(4, cargo[i] * 2) else cargo[i]
                }
                cargo[i] = 0
                if (ways == 2) branch[i] = 1 - turn
                break
            }
        }
        for (i in cells) {
            waiting[i] = kind[i]==2 && cargo[i]>0
            if (incoming[i] > 0) cargo[i] = incoming[i]
        }
    }
}
