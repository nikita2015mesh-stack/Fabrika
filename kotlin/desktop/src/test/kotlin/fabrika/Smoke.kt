package fabrika

import com.badlogic.gdx.*
import com.badlogic.gdx.backends.lwjgl3.*
import com.badlogic.gdx.graphics.*
import com.badlogic.gdx.math.Matrix4
import com.badlogic.gdx.math.Vector3

private fun checkDebris() {
    val hull=VoxelHull(Plan.sample(1))
    val barrel=hull.modules.last()
    val before=barrel.count
    for(y in 0 until barrel.size[1]) for(z in 0 until barrel.size[2])
        barrel.crater(barrel.size[0]/2,y,z,0)
    val removed=before-barrel.count
    check(removed>0)
    hull.separate(barrel)
    check(barrel.count>0 && barrel.count+hull.fragments.single().grid.count+removed==before)
    var freed=0
    val simulation=Debris { freed++ }
    try {
        simulation.spawn(hull,Matrix4())
        fun height():Float {
            var z=Float.NaN
            simulation.draw { grid,m ->
                fun center(i:Int)=(grid.start[i]+grid.size[i]*.5f)*CELL_METRES
                val c=Vector3(center(0),center(1),center(2))
                z=c.mul(m).z
            }
            return z
        }
        val initial=height()
        repeat(12) { simulation.step(1f/60) }
        check(height()>initial)
        repeat(240) { simulation.step(1f/60) }
        check(height() in .01f..initial)
        repeat(130) { simulation.step(1f/60) }
        check(freed==1)
    } finally { simulation.dispose() }
}

fun main() {
    val config=Lwjgl3ApplicationConfiguration().apply {
        setOpenGLEmulation(Lwjgl3ApplicationConfiguration.GLEmulation.GL30,3,2)
        setInitialVisible(false)
        setWindowedMode(1200,720)
        disableAudio(true)
        setPreferencesConfig("build/smoke/prefs",Files.FileType.Local)
    }
    Lwjgl3Application(object:ApplicationAdapter() {
        private val game=FactoryGame("test-world")
        override fun create() {
            checkDebris()
            Gdx.app.getPreferences("test-world").apply { clear(); flush() }
            game.create()
        }
        override fun resize(w:Int,h:Int) { game.resize(w,h) }
        override fun render() {
            fun frame(name:String) {
                game.render()
                Gdx.gl.glFinish()
                check(Gdx.gl.glGetError()==GL20.GL_NO_ERROR) { "GL error: $name" }
                val pix=Pixmap.createFromFrameBuffer(0,0,1200,720)
                PixmapIO.writePNG(Gdx.files.local("build/smoke/$name.png"),pix,-1,true)
                pix.dispose()
                println("Frame $name: ${game.screen}")
            }
            fun tap(x:Int,y:Int,expected:String) {
                val input=Gdx.input.inputProcessor
                input.touchDown(x,y,0,0)
                input.touchUp(x,y,0,0)
                check(game.screen==expected) { "tap $x $y expected $expected, got ${game.screen}" }
                game.render()
            }
            game.world.plates=1000
            game.world.gears=100
            game.world.engines=100
            game.world.build(11,1)
            game.world.build(12,2,1)
            game.world.build(22,3)
            game.world.tick()
            check(game.world.curve(12)==1)
            frame("factory")
            tap(1065,474,"catalog")
            tap(595,50,"catalog")
            frame("catalog")
            tap(240,150,"factory")
            tap(1050,110,"garage")
            frame("garage")
            tap(130,470,"hull")
            frame("hull")
            repeat(4) { tap(970,680,"hull") }
            tap(970,680,"design")
            check(game.shop.current.parts.size==6)
            tap(90,685,"garage")
            tap(500,470,"samples")
            frame("samples")
            tap(125,220,"design")
            frame("design")
            tap(300,630,"add")
            tap(90,170,"sketch")
            frame("sketch")
            tap(630,675,"templates")
            frame("templates")
            tap(115,178,"sketch")
            tap(555,360,"design")
            tap(970,675,"design")
            check(game.shop.current.parts.size==31)
            tap(100,560,"design")
            tap(100,560,"design")
            tap(370,561,"design")
            check(game.shop.current.parts.size==30)
            tap(100,560,"design")
            tap(355,560,"design")
            frame("plan")
            tap(930,678,"production")
            frame("production")
            tap(960,345,"bench")
            frame("bench")
            val shop=game.shop
            val plan=shop.current
            val part=plan.parts.first()
            val kit=Kit.pieces(part)
            for((i,piece) in kit.withIndex()) {
                val slots=minOf(3,kit.size-i)
                val j=(0 until slots).first { (it+2*i+part.id)%slots==0 }
                tap(945,199+j*140,"bench")
                tap(40+15*piece.x,133+15*piece.y,"bench")
                check(plan.work[part.id]==i+1)
            }
            tap(955,360,"production")
            check(part.id in plan.paid)
            for(other in plan.parts.drop(1)) check(shop.install(game.world,other))
            tap(970,660,"release")
            frame("release")
            tap(570,658,"test")
            frame("test")
            tap(970,658,"production")
            tap(95,665,"design")
            tap(85,680,"garage")
            tap(285,565,"arena")
            frame("arena")
            tap(910,560,"arena")
            tap(925,600,"arena")
            frame("duel")
            tap(140,675,"arena")
            tap(490,565,"city")
            frame("lobby")
            tap(95,670,"arena")
            tap(125,570,"city")
            frame("city")
            tap(1040,550,"city")
            frame("city-shot")
            game.pause()
            game.resume()
            frame("city-resumed")
            tap(65,32,"arena")
            tap(130,665,"garage")
            tap(980,560,"voxels")
            frame("voxels")
            tap(1040,650,"voxels")
            frame("damage")
            tap(700,650,"voxels")
            tap(1040,650,"voxels")
            tap(100,50,"garage")
            game.pause()
            game.resume()
            frame("resumed")
            Gdx.app.exit()
        }
        override fun dispose() { game.dispose() }
    },config)
}
