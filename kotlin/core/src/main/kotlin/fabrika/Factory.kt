package fabrika

data class Recipe(val name: String, val cost: Int, val motors: Int, val left: Int,
                  val right: Int, val output: Int)

private class Inventory {
    var plates=18
    var gears=0
    var engines=0
    var precision=0
    var alloy=0
}

class Factory private constructor(private val inventory:Inventory,private val map:Frontier?) {
    constructor():this(Inventory(),null)
    fun onMap(frontier:Frontier)=Factory(inventory,frontier)
    companion object {
        const val WIDTH = 10
        const val AREA = 50
        val regions = listOf("ЖЕЛЕЗНАЯ БАЛКА","НИКЕЛЕВЫЙ ЛОГ","ТИТАНОВЫЙ КРЯЖ","МЕДНЫЙ КАНЬОН",
            "УГОЛЬНЫЙ РАЗРЕЗ","КВАРЦЕВЫЙ МЫС","КРАСНОЕ ПЛАТО","ЦИНКОВЫЙ ЯР","ГРАФИТОВЫЕ ПЕЩЕРЫ",
            "ВОЛЬФРАМОВЫЙ ПИК","СОЛЯНОЕ ОЗЕРО","ЗОЛОТАЯ ДОЛИНА")
        val ores = listOf(1,2,3,22,23,24,25,26,27,28,29,30)
        val goods = listOf("","ЖЕЛЕЗО","НИКЕЛЬ","ТИТАН","СПЛАВ","ШЕСТ.+","ПРУТ","ЛИСТ","ПРОВОД","ЛЕНТА","СТАЛЬ","ВАЛ","ОБОД","КАТУШКА","ПАНЦИРЬ","РОТОР","ШЕСТ.","МОТОР","СЛИТОК","ВТУЛКА","ПРУЖИНА","МОДУЛЬ",
            "МЕДЬ","УГОЛЬ","КВАРЦ","БОКСИТ","ЦИНК","ГРАФИТ","ВОЛЬФРАМ","ЛИТИЙ","ЗОЛОТО",
            "ШИНА","КОКС","СТЕКЛО","АЛЮМИНИЙ","ПОКРЫТИЕ","ЭЛЕКТРОД","КАРБИД","ЯЧЕЙКА","ФОЛЬГА",
            "КОНТАКТ","ЧУГУН","ЛИНЗА","РАДИАТОР","КОРПУС","ЩЕТКА","РЕЗЕЦ","БАТАРЕЯ","ПЛАТА",
            "ПРИВОД","ДАТЧИК","ТУРБИНА","АВТОМАТ")
        // Warehouse price in existing workshop currencies, indexed by product ID.
        enum class Stock(val label:String) { PLATE("СЛ."), GEAR("Ш."), ENGINE("М."), ALLOY("СПЛ."), PRECISION("ШЕСТ.+") }
        val storage = buildMap {
            put(4,Stock.ALLOY to 1)
            put(5,Stock.PRECISION to 1)
            put(16,Stock.GEAR to 1)
            put(17,Stock.ENGINE to 1)
            put(18,Stock.PLATE to 1)
            for(m in 31..39) put(m,Stock.PLATE to 2)
            for(m in 40..48) put(m,Stock.GEAR to 2)
            put(49,Stock.ENGINE to 3)
            put(50,Stock.PRECISION to 3)
            put(51,Stock.ENGINE to 3)
            put(52,Stock.ENGINE to 6)
        }

        val recipes = listOf(
            Recipe("ПРОКАТ",8,0,1,0,6),
            Recipe("ВАЛЬЦЫ",9,0,1,0,7),
            Recipe("ВОЛОЧИЛЬНЯ",10,0,2,0,8),
            Recipe("РЕЗАК",8,0,7,0,9),
            Recipe("КОНВЕРТЕР",14,0,6,1,10),
            Recipe("ТОКАРНЫЙ",12,0,6,0,11),
            Recipe("ГИБОЧНЫЙ",12,0,9,0,12),
            Recipe("НАМОТЧИК",14,0,8,6,13),
            Recipe("БРОНЕЦЕХ",20,1,10,3,14),
            Recipe("БАЛАНСИР",18,0,11,13,15),
            Recipe("ФРЕЗЕР",12,0,12,6,16),
            Recipe("МОТОРНЫЙ",22,0,15,10,17),
            Recipe("ЛИТЕЙНАЯ",9,0,1,0,18),
            Recipe("РАСТОЧКА",10,0,18,0,19),
            Recipe("НАВИВКА",14,0,9,2,20),
            Recipe("РЕДУКТОР",18,0,19,16,5),
            Recipe("СВАРКА",18,0,10,2,4),
            Recipe("АМОРТИЗАТОР",21,1,20,11,21),
            Recipe("КОМПОЗИТ",24,1,21,14,5),
            Recipe("ДИНАМО",20,1,13,21,17),
            Recipe("ШИНОПРОКАТ",10,0,22,0,31),
            Recipe("КОКСОВНЯ",11,0,23,0,32),
            Recipe("СТЕКЛОВАР",12,0,24,0,33),
            Recipe("ЭЛЕКТРОЛИЗ",13,0,25,0,34),
            Recipe("ЦИНКОВАНИЕ",14,0,26,0,35),
            Recipe("ОБЖИГ",15,0,27,0,36),
            Recipe("СПЕКАНИЕ",16,0,28,0,37),
            Recipe("ХИМРЕАКТОР",17,0,29,0,38),
            Recipe("ПОЗОЛОТА",18,0,30,0,39),
            Recipe("КЛЕПАЛЬЩИК",15,0,31,1,40),
            Recipe("ДОМНА",16,0,32,1,41),
            Recipe("ШЛИФОВКА",17,0,33,0,42),
            Recipe("ОХЛАДИТЕЛЬ",18,0,34,1,43),
            Recipe("ШТАМПОВКА",19,0,35,1,44),
            Recipe("ЩЕТОЧНЫЙ",20,0,36,1,45),
            Recipe("ЗАТОЧКА",21,0,37,1,46),
            Recipe("БАТАРЕЙНЫЙ",22,0,38,1,47),
            Recipe("ТРАВЛЕНИЕ",23,0,39,1,48),
            Recipe("СЕРВОЦЕХ",24,1,40,45,49),
            Recipe("ОПТИКА",26,1,42,48,50),
            Recipe("ТУРБОЦЕХ",28,1,41,43,51),
            Recipe("РОБОТОЦЕХ",30,2,47,50,52)
        )
        val process = List<Recipe?>(10) { null } + listOf(
            Recipe("ТИГЕЛЬ",18,0,1,2,4),
            Recipe("СТАНОК",24,1,4,3,5), null
        ) + recipes
        val names = listOf("СНОС","БУР","ЛЕНТА","ПЕЧЬ","ДРОБИЛКА","ДЕЛИТЕЛЬ","ПРЕСС","СБОРЩИК","ТУРБОБУР","ИНДУКТОР","ТИГЕЛЬ","СТАНОК","СКЛАД") + recipes.map { it.name }
        val costs = listOf(0,6,1,6,10,4,12,16,15,20,18,24,5) + recipes.map { it.cost }
        val motors = listOf(0,0,0,0,0,0,0,0,1,2,0,1,0) + recipes.map { it.motors }
        fun rotary(k: Int) = k in 1..2 || k in 4..5 || k == 8 || k in 10..11 || k >= 13
    }

    var plates by inventory::plates
    var gears by inventory::gears
    var engines by inventory::engines
    var precision by inventory::precision
    var alloy by inventory::alloy
    var steps = 0
    var open = 1
    var surveyed = 1
    val deposit = if(map==null) IntArray(AREA * regions.size).apply {
        for(i in listOf(11,12,31,32,37,38)) this[i]=1
    } else IntArray(map.ore.size) { i ->
        when(map.ore[i]) {
            1 -> 1
            2 -> 22
            3 -> 23
            else -> 0
        }
    }
    init {
        if(map!=null) {
            // New seams are independent of the original terrain and saved truck destinations.
            val rng=kotlin.random.Random(12305)
            val extra=ores.filter { it !in listOf(1,22,23) }
            repeat(1400) {
                val i=rng.nextInt(deposit.size)
                if(map.terrain[i]==0 && deposit[i]==0 && Frontier.distance(i,Frontier.BASE)>120)
                    deposit[i]=extra[rng.nextInt(extra.size)]
            }
            deposit[Frontier.BASE+3-9*Frontier.N]=2
            deposit[Frontier.BASE-6+8*Frontier.N]=3
        }
    }
    val kind = IntArray(deposit.size)
    val dir = IntArray(deposit.size)
    val cargo = IntArray(deposit.size)
    val material = IntArray(deposit.size)
    val branch = IntArray(deposit.size)
    val a = IntArray(deposit.size)
    val b = IntArray(deposit.size)
    private val incoming = IntArray(deposit.size)

    private val active=sortedSetOf<Int>()
    private var cells=IntArray(0)
    private val buffers get()=listOf(kind,dir,cargo,material,branch,a,b)

    fun encodeStations():String {
        val fields=buffers
        return active.joinToString(";") { i -> "$i,"+fields.joinToString(",") { it[i].toString() } }
    }

    fun restoreStations(data:String) {
        require(map!=null)
        val fields=buffers
        for(line in data.split(';')) {
            if(line.isEmpty()) continue
            val v=line.split(',').map { it.toInt() }
            val i=v[0]
            require(i in kind.indices && v.size==8 && v[1] in 1 until names.size && v[2] in 0..3 && v[4] in goods.indices)
            fields.forEachIndexed { n,field -> field[i]=v[n+1] }
            map.occupied[i]=kind[i]!=2
            active.add(i)
        }
        cells=active.toIntArray()
    }

    fun explore(): String {
        check(map==null)
        if (open >= regions.size) return "ВСЕ УЧАСТКИ ОТКРЫТЫ"
        val capital = plates + kind.sumOf { costs[it] }
        if (surveyed == open) {
            if (capital < 20 || plates < 8) return "НУЖНО 8 СЛИТКОВ И ЗАПАС 12"
            plates -= 8
            val sites = (AREA * open until AREA * (open + 1)).filter { it % WIDTH in 1..8 }.shuffled()
            for (j in 0..7) deposit[sites[j]] = when (j) {
                in 0..2 -> 1
                in 3..5 -> ores[open]
                else -> if(open<3) 2 else ores[open-1]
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

    internal fun nearStation(i:Int)=active.any { Frontier.distance(it,i)<=1 }

    fun place(i:Int,tool:Int,direction:Int,quarry:Quarry):String {
        val scene=checkNotNull(map)
        if(i !in kind.indices || !scene.seen[i]) return "СНАЧАЛА РАЗВЕДАЙ ТЕРРИТОРИЮ"
        if(tool!=0 && kind[i]==0) {
            if(quarry.furnace>=0 && Frontier.distance(i,quarry.furnace)<=1) return "ЗДЕСЬ ПЛАВИЛЬНЯ"
            if(tool!=2 && (scene.scout.uses(i) || quarry.uses(i))) return "ЗАНЯТО ТЕХНИКОЙ ИЛИ МАРШРУТОМ"
        }
        return build(i,tool,direction)
    }

    fun build(i: Int, tool: Int, direction: Int = 0): String {
        if(i !in kind.indices || map==null && i>=open*AREA) return "УЧАСТОК ЗАКРЫТ"
        if(map!=null && tool!=0) {
            if(!map.seen[i]) return "СНАЧАЛА РАЗВЕДАЙ ТЕРРИТОРИЮ"
            if(kind[i]==0 && !map.passable(i) || Frontier.distance(i,Frontier.BASE)<=2) return "ЗДЕСЬ СТРОИТЬ НЕЛЬЗЯ"
        }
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
        if(map!=null) {
            map.occupied[i]=tool!=0 && tool!=2
            if(tool==0) active.remove(i) else active.add(i)
            cells=active.toIntArray()
        }
        dir[i] = direction
        for (buffer in listOf(a,b,material,cargo,branch)) buffer[i] = 0
        return ""
    }

    fun next(i: Int, turn: Int = 0): Int = if(map!=null) when((dir[i]+turn)%4) {
        0 -> if(i%Frontier.N<Frontier.N-1) i+1 else -1
        1 -> if(i+Frontier.N<kind.size) i+Frontier.N else -1
        2 -> if(i%Frontier.N>0) i-1 else -1
        else -> if(i>=Frontier.N) i-Frontier.N else -1
    } else when ((dir[i] + turn) % 4) {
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
        if(map==null && cells.size!=open*AREA) cells=IntArray(open*AREA) { it }
        for(i in cells) incoming[i]=0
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
                    storage[material[i]]?.let { (stock,rate) ->
                        val amount=rate*cargo[i]
                        when(stock) {
                            Stock.PLATE -> plates+=amount
                            Stock.GEAR -> gears+=amount
                            Stock.ENGINE -> engines+=amount
                            Stock.ALLOY -> alloy+=amount
                            Stock.PRECISION -> precision+=amount
                        }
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
                        4 -> m in ores
                        12 -> m in storage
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
