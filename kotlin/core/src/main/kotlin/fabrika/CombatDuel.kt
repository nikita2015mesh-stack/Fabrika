package fabrika

import kotlin.math.*
import kotlin.random.Random

fun Plan.duelReady() = parts.any { it.gun } && parts.any { it.k == Kind.Днище }
fun Plan.duelHealth() = 90 + min(60, parts.sumOf {
    if (it.k == Kind.Днище || it.k == Kind.Борт || it.k == Kind.Лоб) it.armor else 0
} * 6)
fun Plan.duelDamage() = (17 + parts.filter { it.gun }.maxOf { it.bore } / 8).coerceIn(20,42)

class CombatDuel(val left: Plan, val right: Plan, private val random: Random = Random.Default) {
    val tanks = listOf(left,right)
    val health = tanks.map { it.duelHealth() }
    val hp = health.toIntArray()
    val pos = intArrayOf(150,970)
    val power = intArrayOf(65,65)
    var turn = 0
        private set
    var moved = false
        private set
    var wind = random.nextInt(-8,9)*10
        private set
    var travel = 0
        private set
    var impact = 0
        private set
    var result = ""
        private set
    var flight = 0f
        private set
    var delay = 0f
        private set
    val distance get() = pos[1]-pos[0]
    val range get() = power[turn]*10+wind*(1-2*turn)
    val won get() = hp[0] == 0 || hp[1] == 0
    val ready get() = !won && flight == 0f && delay == 0f

    fun adjust(delta: Int) {
        if (ready) power[turn] = (power[turn]+delta).coerceIn(15,100)
    }

    fun move(dir: Int) {
        if (!ready || moved) return
        val step = (Balance.speed(tanks[turn])*10).toInt().coerceIn(30,100)
        val x = (pos[turn]+dir*step).coerceIn(130+590*turn,400+590*turn)
        moved = pos[turn] != x
        pos[turn] = x
    }

    fun shoot() {
        if (!ready) return
        travel = range
        flight = 1f
        result = ""
    }

    fun tick(dt: Float) {
        if (won) return
        if (flight > 0) {
            flight = max(0f,flight-dt)
            if (flight > 0) return
            impact = pos[turn]+(1-2*turn)*travel
            val miss = abs(travel-distance)
            val damage = tanks[turn].duelDamage()
            val hit = when {
                miss < 45 -> damage
                miss < 90 -> damage/2
                else -> 0
            }
            hp[1-turn] = max(0,hp[1-turn]-hit)
            result = if (hit == 0) "ПРОМАХ" else "УРОН $hit"
            delay = 1f
        } else if (delay > 0) {
            delay = max(0f,delay-dt)
            if (delay == 0f) {
                turn = 1-turn
                moved = false
                wind = random.nextInt(-8,9)*10
            }
        }
    }
}
