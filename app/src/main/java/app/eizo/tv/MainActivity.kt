package app.eizo.tv

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import app.eizo.tv.data.prefs.SettingsStore
import app.eizo.tv.ui.EizoRoot
import app.eizo.tv.ui.EizoViewModel
import app.eizo.tv.ui.theme.EizoTheme
import app.eizo.tv.util.LocaleHelper

class MainActivity : ComponentActivity() {
    private val viewModel: EizoViewModel by viewModels()

    override fun attachBaseContext(newBase: Context) {
        val prefs = newBase.getSharedPreferences(SettingsStore.PREFS_NAME, Context.MODE_PRIVATE)
        val uiLang = prefs.getString(SettingsStore.KEY_UI_LANGUAGE, "").orEmpty()
        super.attachBaseContext(LocaleHelper.wrapContext(newBase, uiLang))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        setContent {
            EizoTheme {
                EizoRoot(
                    viewModel = viewModel,
                    onRecreateActivity = { recreate() },
                )
            }
        }
    }

    override fun onPause() {
        super.onPause()
        viewModel.playerController.persistProgressNow(pingServer = true)
    }
}
