package id.septianadi27.komikbox

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import id.septianadi27.komikbox.ui.navigation.RootNav
import id.septianadi27.komikbox.ui.theme.KomikBoxTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val settings by app.settings.flow.collectAsState(initial = id.septianadi27.komikbox.data.AppSettings())
            KomikBoxTheme(themeMode = settings.theme) {
                RootNav()
            }
        }
    }
}
