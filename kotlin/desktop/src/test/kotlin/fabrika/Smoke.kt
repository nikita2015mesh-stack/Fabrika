package fabrika

import com.badlogic.gdx.*
import com.badlogic.gdx.backends.lwjgl3.*
import com.badlogic.gdx.graphics.*
import com.badlogic.gdx.math.Matrix4
import com.badlogic.gdx.math.Vector3

private fun checkVehicles() {
    val plan=Plan.sample(1)
    fun scenario(test:(CityMatch)->Unit) {
        VehiclePhysics(true).use { physics ->
            val m=CityMatch(plan,plan,bot=false)
            m.movement=physics::drive
            test(m)
        }
    }
    scenario { m ->
        m.commands[0]=CityCommand(gas=1f)
        m.commands[1]=CityCommand(gas=1f)
        repeat(360) { m.simulate(1f/60) }
        val gap=m.other.x-m.self.x
        check(gap in 2f..2.2f) { "Hull contact: $gap" }
    }
    scenario { m ->
        m.self.p=CityPoint(3f,8f)
        m.commands[0]=CityCommand(gas=1f)
        repeat(120) { m.simulate(1f/60) }
        check(m.self.x in 3.8f..4.05f) { "Building contact: ${m.self.p}" }
    }
    scenario { m ->
        m.commands[0]=CityCommand(gas=-1f,steer=1f)
        repeat(30) { m.simulate(1f/60) }
        check(m.self.x<14f && m.self.hull>.4f)
        val p=m.self.p
        val angle=m.self.hull
        m.self.wreck.tracks=3
        repeat(60) { m.simulate(1f/60) }
        check((m.self.p-p).length()<.001f && kotlin.math.abs(m.self.hull-angle)<.001f)
    }
    val breach=CityMatch(plan,plan,false)
    VehiclePhysics(true,breach.streets).use { physics ->
        breach.movement=physics::drive
        breach.self.p=CityPoint(3f,8.5f)
        breach.commands[0]=CityCommand(gas=1f)
        repeat(90) { breach.simulate(1f/60) }
        check(breach.self.x < 4.1f)
        breach.streets.blast(CityPoint(5.25f,8.5f),2)
        repeat(30) { breach.simulate(1f/60) }
        check(breach.self.x<4.1f)
        for(x in listOf(5.25f,11.75f)) repeat(5) { breach.streets.blast(CityPoint(x,8.5f),2) }
        repeat(360) { breach.simulate(1f/60) }
        check(breach.self.x in 13.1f..16.1f) { "Breach blocked: ${breach.self.x}" }
    }
    VehiclePhysics(false).use { physics ->
        val pair=Array(2) { CityDriver(plan,it).apply { p=CityPoint(if(it==0) -3.7f else 3.7f,0f) } }
        val speed=floatArrayOf(1f,0f)
        val yaw=floatArrayOf(1f,0f)
        repeat(60) { physics.drive(pair,speed,yaw,1f/60) }
        check(pair[0].x > -3.7f && pair[0].y > .1f && pair[0].hull > .5f)
        check(pair[1].x == 3.7f)
        speed[0]=0f
        yaw[0]=0f
        speed[1]=1f
        repeat(30) { physics.drive(pair,speed,yaw,1f/60) }
        check(pair[1].x < 3.6f)
    }
    val samples=listOf(plan,Plan.sample(2))
    VehiclePhysics(true).use { physics ->
        CityNetwork(samples,0,port=0).use { host ->
            host.match.movement=physics::drive
            CityNetwork(samples,1,"127.0.0.1",host.localPort).use { peer ->
                peer.match.commands[1]=CityCommand(gas=1f,steer=.2f)
                repeat(40) {
                    peer.tick(.04f)
                    host.tick(.04f)
                    Thread.sleep(2)
                }
                peer.tick(.04f)
                check(host.connected && peer.connected)
                check(peer.match.self.x<37f)
                check((host.match.other.p-peer.match.self.p).length()<.001f)
                check(kotlin.math.abs(host.match.other.hull-peer.match.self.hull)<.001f)
            }
        }
    }
}

private fun checkInstances() {
    val hull=VoxelHull(Plan.sample(1))
    val view=Matrix4().setToOrtho2D(-1f,-1f,2f,2f,-10f,10f)
    ChipBatch().use { batch ->
        hull.chips.add(VoxelHull.Chip(-.5f,0f,.5f,0xff0000))
        hull.chips.add(VoxelHull.Chip(.5f,0f,.5f,0x00ff00))
        batch.update(hull,Matrix4(),0f)
        Gdx.gl.glClearColor(0f,0f,0f,1f)
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT)
        batch.draw(view)
        val frame=Pixmap.createFromFrameBuffer(0,0,1200,720)
        try {
            check(frame.getPixel(300,360) ushr 24>50) { "Missing red instance" }
            check((frame.getPixel(900,360) ushr 16 and 255)>50) { "Missing green instance" }
        } finally { frame.dispose() }
        repeat(3) {
            repeat(256) { hull.chips.add(VoxelHull.Chip(0f,0f,.5f,0xffffff)) }
            batch.update(hull,Matrix4(),.01f)
            batch.draw(view)
        }
        check(batch.count==512)
        repeat(18) { batch.update(hull,Matrix4(),.1f) }
        check(batch.count==0 && Gdx.gl.glGetError()==GL20.GL_NO_ERROR)
    }
}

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
        setOpenGLEmulation(Lwjgl3ApplicationConfiguration.GLEmulation.GL30,3,3)
        setInitialVisible(false)
        setWindowedMode(1200,720)
        disableAudio(true)
        setPreferencesConfig("build/smoke/prefs",Files.FileType.Local)
    }
    Lwjgl3Application(object:ApplicationAdapter() {
        private val game=FactoryGame("test-world")
        override fun create() {
            checkVehicles()
            checkInstances()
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
                if(name=="voxels") {
                    // Image coordinates from the top. Sample the barrel and overlapping hull faces.
                    fun blue(x:Int,y:Int)=pix.getPixel(x,719-y) ushr 8 and 255
                    val expected=blue(600,490)*.6f
                    for(x in listOf(520,590)) {
                        check(kotlin.math.abs(blue(x,425)-expected)<=1.5f) { "Shadow coverage at $x" }
                    }
                }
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
            frame("frontier")
            val pan=Gdx.input.inputProcessor
            pan.touchDown(600,355,0,0)
            pan.touchDragged(390,250,0)
            pan.touchUp(390,250,0,0)
            check(!game.frontier.scout.moving)
            tap(100,680,"frontier")
            tap(920,340,"frontier")
            check(game.frontier.scout.moving)
            frame("route")
            tap(867,260,"frontier")
            check(game.quarry.site==Frontier.BASE+6-512)
            repeat(40) {
                if(game.quarry.trucks.none { it.loading>0f }) game.renderFrame(.1f)
            }
            check(game.quarry.trucks.any { it.loading>0f })
            frame("dig")
            repeat(5) { game.renderFrame(.2f) }
            frame("bucket")
            repeat(40) { game.renderFrame(.2f) }
            check(game.quarry.stock[1]>0)
            tap(820,680,"frontier")
            tap(760,340,"frontier")
            check(game.quarry.furnace>=0)
            frame("mining")
            tap(480,140,"frontier")
            repeat(80) { game.renderFrame(.2f) }
            check(game.world.plates>13)
            frame("smelting")
            tap(90,110,"frontier")
            tap(400,340,"frontier")
            frame("home-placement")
            tap(110,193,"frontier")
            check(game.home.site==Frontier.BASE-5)
            frame("home-outside")
            tap(400,340,"home")
            fun furnish(slot:Int,x:Int,y:Int) {
                tap(980+135*(slot%2),130+91*(slot/2),"home")
                tap(82+x*64,130+y*64,"home")
            }
            furnish(1,2,4)
            furnish(1,2,5)
            furnish(4,3,2)
            furnish(5,6,2)
            furnish(6,7,2)
            furnish(7,9,2)
            furnish(8,9,5)
            furnish(9,8,5)
            furnish(10,4,2)
            furnish(11,2,4)
            furnish(2,5,2)
            furnish(2,5,3)
            check(game.home.tiles[Home.oldCell(3*13+5)]==Home.WALL)
            tap(980,130,"home")
            val gears=game.world.gears
            tap(466,258,"home")
            repeat(12) { game.renderFrame(.1f) }
            check(game.world.gears==gears+1)
            frame("home-inside")
            tap(466,578,"home")
            repeat(12) { game.renderFrame(.1f) }
            check(game.screen=="frontier")
            tap(90,110,"home")
            check(game.home.tiles[Home.oldCell(2*13+6)]==5)
            tap(1060,36,"frontier")
            tap(100,680,"frontier")
            tap(600,340,"home")
            frame("hq")
            tap(1070,520,"home")
            repeat(40) { game.renderFrame(.1f) }
            frame("hq-north")
            tap(1060,36,"frontier")
            tap(760,340,"home")
            frame("foundry")
            tap(1070,330,"home")
            repeat(12) { game.renderFrame(.1f) }
            check(game.quarry.copper)
            tap(1060,36,"frontier")
            tap(680,220,"home")
            frame("works")
            tap(1070,330,"home")
            repeat(12) { game.renderFrame(.1f) }
            check(game.screen=="factory")
            game.world.plates=1000
            game.world.gears=100
            game.world.engines=100
            game.world.build(11,1)
            game.world.build(12,2,1)
            game.world.build(22,3)
            game.world.tick()
            check(game.world.curve(12)==1)
            frame("factory")
            tap(1080,320,"factory")
            tap(1080,320,"factory")
            val drag=Gdx.input.inputProcessor
            val before=game.world.kind.copyOf()
            drag.touchDown(836,416,0,0)
            drag.touchDragged(356,416,0)
            drag.touchUp(356,416,0,0)
            check(game.world.kind.contentEquals(before))
            frame("factory-seam")
            tap(1065,474,"catalog")
            tap(690,50,"catalog")
            frame("catalog-ores")
            tap(1100,50,"catalog")
            frame("catalog-systems")
            tap(310,50,"catalog")
            frame("catalog")
            tap(240,150,"factory")
            tap(548,128,"factory")
            check(game.world.kind[50]==13)
            val f=game.world
            f.alloy=100
            repeat(20) { f.explore() }
            check(f.open==12)
            tap(1170,425,"factory")
            tap(932,512,"factory")
            check(f.kind.last()==13)
            frame("factory-gold")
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
            val armed=Plan.sample(0)
            armed.add(Kind.Ракетница,0,0,28,12,8,6)
            game.city(armed,Plan.sample(1),false)
            frame("launcher")
            tap(1050,665,"city")
            frame("launcher-fired")
            tap(1010,315,"city")
            tap(1100,400,"city")
            tap(1100,400,"city")
            tap(1040,550,"city")
            frame("crater")
            repeat(15) { game.renderFrame(.05f) }
            frame("crater-settled")
            tap(65,32,"arena")
            game.city(armed,Plan.sample(1),false)
            game.render()
            val input=Gdx.input.inputProcessor
            input.touchDown(500,260,0,0)
            game.renderFrame(.05f)
            input.touchDragged(600,260,0)
            repeat(6) { game.renderFrame(.05f) }
            input.touchUp(600,260,0,0)
            tap(1100,400,"city")
            tap(1100,400,"city")
            frame("wall")
            tap(1040,550,"city")
            frame("flash")
            repeat(4) { game.renderFrame(.05f) }
            frame("chips")
            repeat(14) { game.renderFrame(.05f) }
            frame("breach")
            repeat(27) { game.renderFrame(.05f) }
            tap(1040,550,"city")
            repeat(18) { game.renderFrame(.05f) }
            frame("breach-two")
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
