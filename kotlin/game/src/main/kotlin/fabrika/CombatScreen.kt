package fabrika

import com.badlogic.gdx.graphics.Color
import kotlin.math.*

class CombatScreen {
    private val choice = intArrayOf(0,1)
    private var duel: CombatDuel? = null
    private val gold = Color.valueOf("ffb637")
    private val mint = Color.valueOf("5de8bd")
    private val salmon = Color.valueOf("fa8072")
    private val sky = Color.valueOf("304d63")
    private val sun = Color.valueOf("ffcc78")
    private val far = Color.valueOf("426272")
    private val near = Color.valueOf("213a4b")
    private val dirt = Color.valueOf("6d4f3f")
    private val grass = Color.valueOf("de9f56")
    private val panel = Color.valueOf("263643")

    fun reset() { duel = null }

    fun draw(g: FactoryGame, dt: Float) {
        val battle = duel
        if (battle == null) choose(g)
        else {
            battle.tick(dt)
            fight(g,battle)
        }
    }

    private fun choose(g: FactoryGame) = with(g) {
        val options = shop.plans.filter { it.duelReady() } + samples
        text("ДУЭЛЬ  /  ВЫБОР МАШИН",600,62,24,gold)
        val tanks = List(2) { options[choice[it] % options.size] }
        for (i in 0..1) {
            val x = 36+i*570
            val plan = tanks[i]
            tank(plan,x,114,550,290,if (i == 0) .45f else PI.toFloat()-.45f,.38f,i == 1)
            btn(x,400,550,64,plan.name + "  >") { choice[i] = (choice[i]+1)%options.size }
            val extra = (min(plan.parts.count { it.k == Kind.Башня },plan.parts.count { it.gun })-1).coerceIn(0,3)
            val bonus = if (extra > 0) " + ${2*extra}" else ""
            text("БРОНЯ ${plan.duelHealth()}   УРОН ${plan.duelDamage()}$bonus",x+275,494,16,if (i == 0) mint else salmon)
        }
        btn(36,540,374,80,"БОЙ С БОТОМ") { city(tanks[0],tanks[1],false) }
        btn(414,540,374,80,"ПО СЕТИ") { city(tanks[0],tanks[1],true) }
        btn(792,540,374,80,"ПО ХОДАМ / 2 ИГРОКА") { duel = CombatDuel(tanks[0],tanks[1]) }
        btn(36,636,300,66,"< ЦЕХ") { garage() }
    }

    private fun fight(g: FactoryGame, d: CombatDuel) = with(g) {
        box(60,133,1080,330,sky)
        box(845,181,78,78,sun)
        for (i in 0 until 108) {
            val a = (87+37*sin(i*.21)+19*sin(i*.47)).toInt()
            val b = (40+27*cos(i*.14)+8*cos(i*.64)).toInt()
            box(60+i*10,438-a,10,a,far)
            box(60+i*10,438-b,10,b,near)
        }
        box(60,438,1080,44,dirt)
        box(60,438,1080,7,grass)
        for (i in 0..1) {
            val tint = if (i == 0) mint else salmon
            text("ИГРОК ${i+1} / ${d.hp[i]}",240+720*i,66,18,tint)
            box(70+i*720,96,340,14,panel)
            box(70+i*720,96,340*d.hp[i]/d.health[i],14,tint)
            tank(d.tanks[i],d.pos[i]-85,339,250,141,if (i == 0) .15f else PI.toFloat()-.15f,.23f,i == 1,zoom=1.07f)
        }
        text("ВЕТЕР "+(if (d.wind >= 0) "> " else "< ")+abs(d.wind),600,82,16,gold)
        if (d.flight > 0) {
            val t = 1-d.flight
            box(34+d.pos[d.turn]+((1-2*d.turn)*d.travel*t).toInt(),392-(870*t*(1-t)).toInt(),14,14,gold)
        } else if (d.delay > 0) {
            for (i in 0 until 18) box(40+d.impact+(sin(i*7.0)*45*d.delay).toInt(),428-(i*5*d.delay).toInt(),
                12,12,if (i%2 == 0) gold else Color.ORANGE)
            text(d.result,600,254,25,gold)
        }
        btn(60,650,200,62,"< АРЕНА") { reset() }
        if (d.won) {
            text("ПОБЕДА / ИГРОК ${d.turn+1}",600,528,24,gold)
            btn(390,598,420,76,"РЕВАНШ") { duel = CombatDuel(d.left,d.right) }
            return@with
        }
        text("ХОД / ИГРОК ${d.turn+1}    ЦЕЛЬ ${d.distance}    ДАЛЬНОСТЬ ${d.range}",600,523,16)
        if (!d.ready) return@with
        btn(60,565,150,70,"- 5") { d.adjust(-5) }
        btn(215,565,150,70,"+ 5") { d.adjust(5) }
        if (!d.moved) {
            btn(380,565,210,70,"< ЕХАТЬ") { d.move(-1) }
            btn(595,565,210,70,"ЕХАТЬ >") { d.move(1) }
        }
        btn(830,565,310,70,"ОГОНЬ") { d.shoot() }
        text("МЕНЯЙ СИЛУ ВЫСТРЕЛА КНОПКАМИ - И +",690,680,13,mint)
    }
}
