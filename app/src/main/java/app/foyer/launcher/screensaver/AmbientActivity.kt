package app.foyer.launcher.screensaver

import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import app.foyer.launcher.FoyerApp
import app.foyer.launcher.ui.FroyerTheme

/** The screensaver started from Quick settings or Settings. Any button closes it. */
class AmbientActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val app = application as FoyerApp
        setContent { FroyerTheme { AmbientScreen(app) } }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean = true

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        finish()
        return true
    }
}
