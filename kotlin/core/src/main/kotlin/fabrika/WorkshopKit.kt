package fabrika

data class Piece(val name: String, val x: Int, val y: Int, val art: String, val description: String)

object Kit {
    fun pieces(p: Part): List<Piece> {
        val items = mutableListOf<Piece>()
        fun piece(name: String, x: Int, y: Int, art: String) {
            items.add(Piece(name, x, y, art, PieceLore.describe(p, name)))
        }
        fun pair(name: String, x: Int, y: Int, art: String) {
            piece("$name Л", x, y, art)
            piece("$name П", 48-x, y, art)
        }
        when (p.k) {
            Kind.Пулемет, Kind.Ракетница, Kind.Модуль -> {
                piece("ОПОРА",24,21,"rail")
                piece("ПРИВОД",24,16,"wheel")
                piece(p.k.name.uppercase(),24,11,"box")
                pair("КРЕПЕЖ",20,11,"pin")
            }
            Kind.Мотор -> {
                piece("БЛОК ЦИЛИНДРОВ",24,15,"block")
                piece("КОЛЕНВАЛ",24,22,"shaft")
                for (i in 0 until p.cylinders) {
                    val x = 24-4*(p.cylinders-1)+8*i
                    val y = if (i == 0 || i == p.cylinders-1) 10 else 13
                    piece("ШАТУН "+(i+1),x,y+5,"rod")
                    piece("ПОРШЕНЬ "+(i+1),x,y,"piston")
                }
                piece("МАХОВИК",42,22,"wheel")
                piece("ГОЛОВКА БЛОКА",24,5,"rail")
                piece("ФИЛЬТР",12,3,"box")
            }
            Kind.Лента -> {
                for (i in 0 until 7) piece("ТРАК "+(i+1),6+i*6,7,"link")
                piece("ПЕРЕХОД",44,11,"joint")
                piece("ПЕРЕХОД",44,17,"joint")
                for (i in 0 until 7) piece("ТРАК "+(8+i),42-i*6,21,"link")
                piece("ПЕРЕХОД",4,17,"joint")
                piece("ЗАМОК",4,11,"joint")
            }
            Kind.Подвеска -> {
                piece("БАЛКА",24,10,"rail")
                pair("КРОНШТЕЙН",10,14,"rod")
                pair("ПРУЖИНА",17,15,"spring")
                piece("ОСЬ",24,20,"shaft")
                pair("ВТУЛКА",10,20,"hub")
                if(p.classic>=0)for (i in 0 until 5) piece("КАТОК "+(i+1),8+i*8,20,"roller")
            }
            Kind.Каток, Kind.Звезда, Kind.Направляющее -> {
                piece(if (p.k == Kind.Звезда) "ВЕНЕЦ" else "ОБОД",24,14,"rim")
                piece("ДИСК",24,14,"wheel")
                piece("СТУПИЦА",24,14,"hub")
                pair("БОЛТ",19,14,"pin")
            }
            Kind.Экипаж -> {
                piece("ПЛАТФОРМА",24,23,"rail")
                pair("СИДЕНЬЕ",15,19,"box")
                pair("СПИНКА",15,13,"piston")
                pair("ЧЛЕН ЭКИПАЖА",15,9,"crew")
                piece("ПРИБОРЫ",24,14,"box")
            }
            Kind.Башня, Kind.Рубка, Kind.Надстройка -> {
                piece("ОСНОВАНИЕ",24,22,"rail")
                pair("СТЕНКА",9,15,"wall")
                piece("ПАНЕЛЬ",24,15,"panel")
                piece("КРЫША",24,8,"rail")
                piece("ЛЮК",19,5,"box")
                piece("ПРИБОР",33,6,"hub")
            }
            Kind.Погон, Kind.Привод, Kind.Трансмиссия -> {
                piece("КАРТЕР",24,14,"block")
                piece("ВАЛ",24,14,"shaft")
                pair("ШЕСТЕРНЯ",16,14,"wheel")
                pair("ПОДШИПНИК",16,14,"hub")
            }
            Kind.Ствол, Kind.Спарка, Kind.Кожух, Kind.Насадка, Kind.Маска -> {
                piece("ЗАГОТОВКА",24,14,"rail")
                pair("КОЖУХ",13,14,"box")
                pair("МЕТКА",13,14,"pin")
            }
            Kind.Выхлоп, Kind.Трос, Kind.Поручень, Kind.Антенна -> {
                piece("ОПОРА",24,20,"rail")
                pair("СТОЙКА",12,14,"rod")
                piece(if (p.k == Kind.Выхлоп) "ТРУБА" else "ПЕРЕМЫЧКА",24,9,"shaft")
            }
            Kind.Решетка, Kind.Бак, Kind.Радиатор, Kind.Аккумулятор, Kind.Укладка -> {
                piece("КОРПУС",24,14,"panel")
                val label = when (p.k) {
                    Kind.Радиатор -> "ТРУБКА "
                    Kind.Укладка -> "ЯЧЕЙКА "
                    Kind.Бак -> "ПЕРЕГОРОДКА "
                    Kind.Решетка -> "РЕЙКА "
                    else -> "СЕКЦИЯ "
                }
                for (i in 0 until 4) piece(label+(i+1),15+i*6,14,"rod")
                pair("РАЗЪЕМ",15,7,"hub")
            }
            Kind.Фара, Kind.Прибор, Kind.Люк, Kind.Башенка -> {
                piece("РАМКА",24,14,"rim")
                piece(if (p.k == Kind.Люк) "КРЫШКА" else "ЛИНЗА",24,14,"wheel")
                piece("ФИКСАТОР",24,22,"box")
            }
            else -> {
                if(p.k>=Kind.Фара){
                    piece(p.k.name.uppercase(),24,14,"box")
                pair("КРЕПЕЖ",20,14,"pin")
                }else{
                    piece("ЛИСТ",24,14,"panel")
                pair("РЕБРО",12,14,"wall")
                    piece("ВЕРХНЯЯ ПЛАНКА",24,7,"rail")
                piece("НИЖНЯЯ ПЛАНКА",24,21,"rail")
                    pair("КРЕПЕЖ",12,7,"pin")
                pair("КРЕПЕЖ",12,21,"pin")
                }
            }
        }
        return items
    }
}
