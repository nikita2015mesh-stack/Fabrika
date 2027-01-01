package fabrika

import kotlin.math.*

// Both sides and the roof share dimensions with the floor and end plates.
data class Hull(
    val l: Int = 52, val w: Int = 27, val h: Int = 18, val nose: Int = 12,
    val tail: Int = 2, val front: Int = 2, val rear: Int = 0, val lip: Int = 0
) {
    fun outline(step: Int): List<Vec> {
        val half = h / 2f
        return when (step) {
            1 -> listOf(Vec(-l+tail,-half),Vec(l-nose,-half),Vec(l,half),Vec(-l,half))
            2, 3 -> {
                val top = w - if (step == 2) front else rear
                listOf(Vec(-top,-half),Vec(top,-half),Vec(w,half),Vec(-w,half))
            }
            4 -> {
                val a = l-tail
                val b = l-nose
                val c = w+lip-rear
                val d = w+lip-front
                listOf(Vec(-a,-c),Vec(b,-d),Vec(b,d),Vec(-a,c))
            }
            else -> listOf(Vec(-l,-w),Vec(l,-w),Vec(l,w),Vec(-l,w))
        }
    }

    fun moveCorner(step: Int, corner: Int, point: Vec): Hull {
        val x = round(abs(point.x)).toInt()
        val y = round(abs(point.y)).toInt()
        val left = corner == 0 || corner == 3
        return when (step) {
            0 -> copy(l = x.coerceIn(36,60), w = y.coerceIn(20,30))
            1 -> {
                val inset = round(l + if (left) point.x else -point.x).toInt().coerceIn(0,20)
                copy(h = (2*y).coerceIn(12,30), tail = if (left) inset else tail, nose = if (left) nose else inset)
            }
            2 -> copy(front = (w-x).coerceIn(0,8))
            3 -> copy(rear = (w-x).coerceIn(0,8))
            else -> copy(lip = (y-w + if (left) rear else front).coerceIn(0,5))
        }
    }

    fun variant(step: Int) = when (step) {
        0 -> if (l > 46) copy(l=42,w=24) else copy(l=56,w=28)
        1 -> if (nose > 0) copy(nose=0,tail=0,h=24) else copy(nose=18,tail=6,h=16)
        2 -> copy(front = if (front > 4) 0 else 7)
        3 -> copy(rear = if (rear > 4) 0 else 7)
        else -> copy(lip = if (lip > 0) 0 else 4)
    }

    fun reset(step: Int) = when (step) {
        0 -> copy(l=52,w=27)
        1 -> copy(h=18,nose=12,tail=2)
        2 -> copy(front=2)
        3 -> copy(rear=0)
        else -> copy(lip=0)
    }

    fun build(step: Int): Plan {
        val d = Plan()
        val floor = d.add(Kind.Днище,0,0,6,2*l,2*w,2)
        floor.points = outline(0).toMutableList()
        if (step == 0) return d
        for (sign in listOf(-1,1)) {
            val side = d.add(Kind.Борт,0,sign*(w-1),8,2*l,2,h,floor.id,1)
            side.profile = outline(1).toMutableList()
            side.frontInset = front
            side.rearInset = rear
        }
        val right = d.parts.last()
        if (step >= 2) {
            val plate = d.add(Kind.Лоб,l-1,0,8,2,2*w,h,floor.id,2)
            plate.frontInset = nose
            plate.topInset = front
        }
        if (step >= 3) {
            val plate = d.add(Kind.Корма,1-l,0,8,2,2*w,h,floor.id,2)
            plate.rearInset = tail
            plate.topInset = rear
        }
        if (step == 4) {
            val roof = d.add(Kind.Крыша,(tail-nose)/2,0,8+h,2*l-nose-tail,2*(w+lip-min(front,rear)),2,right.id,3)
            roof.points = outline(4).mapTo(mutableListOf()) { it-roof.pos }
            d.parts.filter { it.k in Kind.Борт..Kind.Корма && it !== right }.mapTo(roof.mounts) { it.id }
        }
        return d
    }
}
