package fabrika

class Workshop {
    val plans = mutableListOf(Plan.sample(0))
    var index = 0
    var tanks = 0
    var scheme = Paint()
    val current get() = plans[index]
    private val undo = ArrayDeque<Plan>()
    private val redo = ArrayDeque<Plan>()

    fun open(i: Int) {
        require(i in plans.indices)
        index = i
        undo.clear()
        redo.clear()
    }

    fun add(plan: Plan) {
        plans.add(plan)
        open(plans.lastIndex)
    }

    private fun stack(direction: Int) = if (direction < 0) undo else redo
    fun history(direction: Int) = stack(direction).lastOrNull()?.copy()

    fun ready(p: Part?) = p != null && p.id !in current.paid && p.dependencies().all { it in current.paid }
    fun fasten(f: Factory, p: Part) = ready(p) && current.work[p.id] == Kit.pieces(p).size && install(f,p)

    fun install(f: Factory, vararg row: Part): Boolean {
        if (row.isEmpty() || row.distinctBy { it.id }.size != row.size ||
            row.any { current.find(it.id) !== it || !ready(it) }) return false
        val price = Balance.total(row.asList())
        if (f.plates < price.p || f.gears < price.g || f.engines < price.e) return false
        for (p in row) {
            current.paid[p.id] = Balance.cost(p)
            current.work.remove(p.id)
        }
        f.plates -= price.p
        f.gears -= price.g
        f.engines -= price.e
        return true
    }

    fun removeSet(next: Plan, remove: Int = 0): Set<Int> {
        val gone = current.paid.keys.filterTo(mutableSetOf()) { it == remove || current.find(it) != next.find(it) }
        do {
            val added = current.parts.count { p ->
                p.id in current.paid && p.dependencies().any { it in gone } && gone.add(p.id)
            }
        } while (added > 0)
        return gone
    }

    fun commit(f: Factory, next: Plan?, confirmed: Boolean = false, history: Int = 0, remove: Int = 0): Boolean {
        if (next == null || next.parts.any { Shape.bad(Shape.top(it)).first >= 0 || Shape.area(it) < .1f }) return false
        val gone = removeSet(next,remove)
        if (gone.isNotEmpty() && !confirmed) return false
        if (remove == 0) {
            if (history == 0) redo.clear() else if (stack(history).removeLastOrNull() == null) return false
            if (history < 0) redo.addLast(current.copy()) else undo.addLast(current.copy())
        }
        val work = current.work.filterKeys { id -> current.find(id)?.let { it == next.find(id) } == true }
        val paid = current.paid.toMap()
        next.work.clear()
        next.work.putAll(work)
        next.paid.clear()
        next.paid.putAll(paid)
        for (id in gone) {
            val price = next.paid.remove(id) ?: continue
            f.plates += price.p
            f.gears += price.g
            f.engines += price.e
        }
        plans[index] = next
        return true
    }

    fun remaining() = Balance.total(current.parts.filterNot { it.id in current.paid })

    // Validate the entire dependency chain and budget before spending anything.
    fun assemble(f:Factory):Boolean {
        if(current.parts.isEmpty() || Balance.check(current).any { it.critical }) return false
        val cost=remaining()
        if(f.plates<cost.p || f.gears<cost.g || f.engines<cost.e) return false
        val mounted=current.paid.keys.toMutableSet()
        val pending=current.parts.filterNot { it.id in mounted }.toMutableList()
        while(pending.isNotEmpty()) {
            val part=pending.firstOrNull { mounted.containsAll(it.dependencies()) } ?: return false
            mounted.add(part.id)
            pending.remove(part)
        }
        f.plates-=cost.p
        f.gears-=cost.g
        f.engines-=cost.e
        complete()
        return true
    }

    private fun complete() {
        current.work.clear()
        current.paid.clear()
        tanks++
    }

    fun release(f: Factory): Boolean {
        if (current.parts.any { it.id !in current.paid } || Balance.check(current).any { it.critical }) return false
        complete()
        return true
    }

    fun encode(): String = WorkshopCodec.encode(this)
    companion object {
        fun decode(text: String): Workshop = WorkshopCodec.decode(text)
    }
}
