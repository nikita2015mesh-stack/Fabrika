package fabrika

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration

fun main() {
    Lwjgl3Application(FactoryGame(), Lwjgl3ApplicationConfiguration().apply {
        setOpenGLEmulation(com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration.GLEmulation.GL30,3,3)
        setTitle("Фабрика")
        setWindowedMode(1200, 720)
        setForegroundFPS(60)
    })
}
