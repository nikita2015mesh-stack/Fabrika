package fabrika

import com.badlogic.gdx.*
import com.badlogic.gdx.graphics.*
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.utils.ScreenUtils
import com.badlogic.gdx.utils.viewport.FitViewport

class FactoryGame(private val preferencesName:String="factory-kotlin-v1") : ktx.app.KtxApplicationAdapter {
    var openChat: (() -> Unit)? = null
    internal val displayPrefs get() = Gdx.app.getPreferences("$preferencesName-display")
    var world = Factory()
    private val lab by lazy { VoxelLab() }
    private val view = FitViewport(1200f,720f)
    lateinit var batch: SpriteBatch
    private lateinit var atlas: Texture
    private lateinit var font: Texture
    private lateinit var shopFont:ShopFont
    private val workshopScreens=setOf("garage","assembly","design","production","bench","quote","samples","plans","hull","turret","sketch","templates","estimate","release","test","issues","parts","confirm","fields","add")
    private val rim=Color.valueOf("476473")
    private val dark=Color.valueOf("091725")
    private lateinit var art:MachineArt
    private lateinit var belts:Belts
    private lateinit var white: Texture
    private val panel = Color.valueOf("203447")
    private val gold = Color.valueOf("ffcc63")
    private val teal = Color.valueOf("285d63")
    private val hint = Color.valueOf("a6c5d6")
    private var catalogPage = 0
    private var phase = 0f
    var shop = Workshop()
    val samples = List(5) { Plan.sample(it) }
    var screen = "frontier"
    val frontier=Frontier()
    lateinit var stations:Factory
        private set
    val quarry=Quarry(frontier)
    private lateinit var field:FrontierScreen
    private val combat = CombatScreen()
    private val streets = CityScreen()
    private val studio = Studio(this)
    private data class Hit(val x:Int,val y:Int,val w:Int,val h:Int,val action:()->Unit)
    private val hits = mutableListOf<Hit>()
    val fingers = mutableMapOf<Int,Vector2>()
    fun clearButtons() = hits.clear()
    fun hit(x:Int,y:Int,w:Int,h:Int,action:()->Unit) { hits.add(Hit(x,y,w,h,action)) }
    fun btn(x:Int,y:Int,w:Int,h:Int,label:String,action:()->Unit) {
        if(screen in workshopScreens) {
            box(x+4,y,w-12,h-4,dark)
            box(x,y+4,w-4,h-12,dark)
            box(x+4,y+4,w-12,h-14,panel)
            box(x+8,y+4,w-20,3,rim)
            box(x+8,y+h-12,w-20,4,teal)
            for(left in listOf(x+8,x+w-16)) box(left,y+9,4,4,rim)
        } else {
            box(x,y,w-3,h-3,panel)
            box(x,y+h-5,w-3,2,teal)
        }
        if (label.isNotEmpty()) text(label,x+w/2,y+h/2,((w-10)/label.length).coerceIn(6,16))
        hit(x,y,w,h,action)
    }
    fun garage() { screen = "garage" }
    fun arena() { screen = "arena"; combat.reset() }
    fun city(a:Plan,b:Plan,network:Boolean) {
        screen = "city"
        streets.start(a,b,network)
    }

    override fun create() {
        batch = SpriteBatch()
        atlas = Texture("atlas.png")
        belts = Belts()
        art = MachineArt()
        font = Texture("font.png")
        shopFont=ShopFont()
        val pixel = Pixmap(1,1,Pixmap.Format.RGBA8888)
        pixel.setColor(Color.WHITE)
        pixel.fill()
        white = Texture(com.badlogic.gdx.graphics.glutils.PixmapTextureData(pixel,pixel.format,false,false,true))
        field=FrontierScreen(frontier)
        restore()
        stations=world.onMap(frontier)
        stations.restoreStations(Gdx.app.getPreferences(preferencesName).getString("stations",""))
        frontier.restore(Gdx.app.getPreferences(preferencesName).getString("frontier",""))
        quarry.restore(Gdx.app.getPreferences(preferencesName).getString("quarry",""))
        Gdx.input.inputProcessor = object : InputAdapter() {
            override fun touchDown(x: Int, y: Int, pointer: Int, button: Int): Boolean {
                val p = view.unproject(Vector2(x.toFloat(),y.toFloat()))
                if (p.x !in 0f..1200f || p.y !in 0f..720f) return false
                p.y = 720-p.y
                fingers[pointer] = p
                if (fingers.size > 1 && screen != "city" && screen != "voxels") { field.cancel(); studio.cancelDrag(); return true }
                val buttonHit = hits.lastOrNull { p.x >= it.x && p.x < it.x+it.w && p.y >= it.y && p.y < it.y+it.h }
                if (buttonHit != null) {
                    hits.clear()
                    buttonHit.action()
                }
                else if(screen=="frontier") field.down(p)
                else studio.down(p,button)
                return true
            }
            override fun touchDragged(x:Int,y:Int,pointer:Int):Boolean {
                val old = fingers[pointer] ?: return false
                val p = view.unproject(Vector2(x.toFloat(),y.toFloat()))
                p.y = 720-p.y
                val other = fingers.entries.firstOrNull { it.key != pointer }?.value
                if(screen=="frontier") field.drag(old,p,other)
                else if(other!=null && (screen=="garage" || screen=="assembly")) {
                    studio.hall.zoom(p.dst(other)/old.dst(other).coerceAtLeast(1f),
                        p.cpy().sub(old).scl(.5f),old.cpy().lerp(other,.5f))
                }
                else if (other != null) studio.zoom(p.dst(other)/old.dst(other).coerceAtLeast(1f),p.cpy().sub(old).scl(.5f))
                else studio.drag(p)
                fingers[pointer] = p
                return true
            }
            override fun scrolled(amountX:Float,amountY:Float):Boolean {
                if(screen=="frontier") { field.zoom(if(amountY>0) .84f else 1.2f); return true }
                studio.zoom(if (amountY>0) .84f else 1.2f,Vector2())
                return true
            }
            override fun keyDown(keycode:Int) = studio.key(keycode)
            override fun touchCancelled(x:Int,y:Int,pointer:Int,button:Int):Boolean {
                fingers.remove(pointer)
                field.cancel()
                studio.cancelDrag()
                return true
            }
            override fun touchUp(x:Int,y:Int,pointer:Int,button:Int):Boolean {
                fingers.remove(pointer)
                val p = view.unproject(Vector2(x.toFloat(),y.toFloat()))
                if(screen=="frontier") field.up(p.set(p.x,720-p.y),this@FactoryGame)
                else studio.up(p.set(p.x,720-p.y))
                return true
            }
        }
    }

    private fun formula(r:Recipe) = goods[r.left]+(if (r.right==0) "" else " + "+goods[r.right])+" > "+goods[r.output]

    private fun choose(k:Int) {
        field.select(k)
        screen="frontier"
    }

    private fun catalog() {
        val starts=listOf(1,13,23,33,42,51,Factory.names.size)
        listOf("ОСНОВНОЕ","ОБРАБОТКА","СБОРКА","СЫРЬЕ","ДЕТАЛИ","СИСТЕМЫ").forEachIndexed { index,name ->
            btn(20+index*193,20,193,68,name) { catalogPage=index }
            if(index==catalogPage) box(20+index*193,83,190,4,gold)
        }
        for(k in starts[catalogPage] until starts[catalogPage+1]) {
            val j=k-starts[catalogPage]
            val x=20+j%3*387
            val y=101+j/3*130
            btn(x,y,385,126,"") { choose(k) }
            machine(k,x+54,y+61,85)
            text(Factory.names[k],x+237,y+28,16)
            val ok=world.plates>=Factory.costs[k] && world.engines>=Factory.motors[k]
            text("${Factory.costs[k]} СЛ.  ${Factory.motors[k]} М.",x+237,y+62,14,if(ok) gold else Color.SALMON)
            Factory.process[k]?.let {
                val label=formula(it)
                text(label,x+237,y+95,minOf(12,265/label.length),hint)
            }
        }
        btn(20,630,360,70,"< КАРТА") { screen="frontier" }
        btn(400,630,360,70,"СНОС") { choose(0) }
        text("${world.plates} СЛ.  ${world.engines} М.",970,665,14,gold)
    }

    private val goods = Factory.goods
    fun segment(a:Vec,b:Vec,c:Color,width:Int) {
        batch.color = c
        batch.draw(white,a.x,720-a.y-width/2f,0f,width/2f,(b-a).length(),width.toFloat(),
            1f,1f,-com.badlogic.gdx.math.MathUtils.atan2Deg(b.y-a.y,b.x-a.x),0,0,1,1,false,false)
    }
    fun shard(x:Float,y:Float,w:Float,h:Float,angle:Float,color:Color) {
        batch.color=color
        batch.draw(white,x-w/2,720-y-h/2,w/2,h/2,w,h,1f,1f,angle,0,0,white.width,white.height,false,false)
    }

    fun box(x:Int,y:Int,w:Int,h:Int,c:Color) {
        batch.color = c
        batch.draw(white,x.toFloat(),720f-y-h,w.toFloat(),h.toFloat())
    }

    fun text(s:String,cx:Int,y:Int,size:Int=14,c:Color=Color.WHITE) {
        batch.color = c
        if(screen in workshopScreens && shopFont.draw(batch,s,cx,y,size,c)) return
        var x = cx - (s.length+1)*size/2
        for (ch in s) {
            val n = when(ch) {
                in 'А'..'я' -> ch.code-1040+96
                in ' '..'~' -> ch.code-32
                'ё','Ё' -> 101
                else -> 31
            }
            batch.draw(font,x.toFloat(),720f-y-size,size*2f,size*2f,n%16*48,n/16*40,48,40,false,false)
            x += size
        }
    }

    private fun tile(n:Int,x:Int,y:Int,size:Int,d:Int=0,c:Color=Color.WHITE) {
        batch.color = c
        val r = size/2f
        batch.draw(atlas,x-r,720f-y-r,r,r,size.toFloat(),size.toFloat(),1f,1f,-90f*d,
            n%4*313+4,n/4*313+4,305,305,false,false)
    }

    internal fun materialColor(m:Int)=belts.color(m)
    private fun Factory.animationFrame(i:Int,k:Int,enabled:Boolean):Int {
        val running=enabled && when(k) {
            1,8 -> cargo[i]==0
            2,4,5 -> cargo[i]>0 && !waiting[i]
            3,9,12 -> cargo[i]>0
            6 -> plates>=4
            7 -> precision>0 || gears>=2 && plates>=2
            else -> Factory.process[k]?.let { cargo[i]==0 && a[i]>0 && (it.right==0 || b[i]>0) } ?: false
        }
        return if(running) (phase*4).toInt() else 0
    }

    internal fun station(i:Int,x:Int,y:Int,size:Int) = with(stations) {
        val k=kind[i]
        val enabled=k !in 6..7 || branch[i]==0
        val frame=animationFrame(i,k,enabled)
        if(k==2) {
            val bend=curve(i)
            belts.draw(batch,x,y,dir[i],bend,size)
            if(bend==0) art.show(batch,k,x,y,size,dir[i],frame)
        } else machine(k,x,y,size,dir[i],frame,enabled)
        if(cargo[i]>0 && Factory.rotary(k)) belts.load(batch,this,i,x,720-y,size,phase)
    }

    internal fun machine(k:Int,x:Int,y:Int,size:Int,d:Int=0,frame:Int=0,enabled:Boolean=true) {
        val color=if(enabled) Color.WHITE else Color.GRAY
        if(k<10) tile(if(k==0) 15 else k-1,x,y,size,d,color)
        batch.color=color
        if(k>0) art.show(batch,k,x,y,size,d,frame)
    }

    internal fun restoreViewport() = view.apply()

    override fun resize(width:Int,height:Int) = view.update(width,height,true)

    override fun render() = renderFrame(Gdx.graphics.deltaTime.coerceAtMost(0.25f))

    fun renderFrame(dt:Float) {
        phase += dt*1.6f; frontier.step(dt); quarry.step(dt,world)
        if (phase >= 1f) {
            phase--
            world.steps++
            stations.tick()
            if (world.steps % 16 == 0) save()
        }
        ScreenUtils.clear(0.04f,0.08f,0.13f,1f)
        batch.projectionMatrix = view.camera.combined
        batch.begin()
        hits.clear()
        when (screen) {
            "frontier" -> field.draw(this,dt)
            "fieldCatalog" -> catalog()
            "voxels" -> lab.draw(this,dt)
            "arena" -> combat.draw(this,dt)
            "city" -> streets.draw(this,dt)
            else -> studio.draw(dt)
        }
        batch.end()
    }

    private val buffers get() = with(world) { listOf(deposit,kind,dir,cargo,material,branch,a,b) }

    fun save() {
        val prefs = Gdx.app.getPreferences(preferencesName)
        with(world) {
            prefs.putString("stats",listOf(plates,gears,engines,precision,alloy,steps,open,surveyed).joinToString(","))
            buffers.forEachIndexed { i, values -> prefs.putString("cells$i",values.joinToString(",")) }
        }
        if(::stations.isInitialized) prefs.putString("stations",stations.encodeStations())
        prefs.putString("frontier",frontier.encode())
        prefs.putString("quarry",quarry.encode())
        prefs.putString("workshop",shop.encode())
        prefs.flush()
    }

    private fun restore() {
        val prefs = Gdx.app.getPreferences(preferencesName)
        if (prefs.contains("workshop")) shop = Workshop.decode(prefs.getString("workshop"))
        if (!prefs.contains("stats")) {
            val file = Gdx.files.local("fabrika-v2.bin")
            if (preferencesName=="factory-kotlin-v1" && file.exists() && file.length() in 1..16_777_216L) {
                runCatching { loadLegacy(file.readBytes()) }.onSuccess {
                    world = it.first
                    shop = it.second
                    save()
                }.onFailure { Gdx.app.error("Fabrika","Import failed",it) }
            }
            return
        }
        val stats = prefs.getString("stats").split(",").map { it.toInt() }
        with(world) {
            plates = stats[0]; gears = stats[1]; engines = stats[2]; precision = stats[3]
            alloy = stats[4]; steps = stats[5]; open = stats[6]; surveyed = stats[7]
            buffers.forEachIndexed { i, values ->
                prefs.getString("cells$i").split(",").map { it.toInt() }.toIntArray().copyInto(values)
            }
        }
    }

    override fun pause() { fingers.clear(); field.cancel(); studio.cancelDrag(); streets.dropTexture(); lab.dropTexture(); disposeTanks(); save() }
    override fun dispose() {
        save()
        streets.dispose()
        lab.dispose()
        disposeTanks()
        field.dispose()
        studio.hall.dispose()
        shopFont.dispose()
        batch.dispose()
        atlas.dispose()
        art.dispose()
        belts.dispose()
        font.dispose()
        (white.textureData as com.badlogic.gdx.graphics.glutils.PixmapTextureData).consumePixmap().dispose()
        white.dispose()
    }
}
