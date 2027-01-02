package fabrika.mobile

import android.os.Bundle
import com.badlogic.gdx.backends.android.AndroidApplication
import com.badlogic.gdx.backends.android.AndroidApplicationConfiguration
import fabrika.FactoryGame

class MainActivity : AndroidApplication() {
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val game = FactoryGame().apply {
            openChat = {
                runOnUiThread {
                    startActivity(android.content.Intent(this@MainActivity, ChatActivity::class.java))
                }
            }
        }
        initialize(game, AndroidApplicationConfiguration().apply {
            useGL30 = true
            useImmersiveMode = true
            useAccelerometer = false
            useCompass = false
        })
        // Bind before a configuration change can destroy the activity on first launch.
        keyboardHeightProvider.start()
    }
}
