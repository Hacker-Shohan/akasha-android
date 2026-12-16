package app.akasha

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import app.akasha.data.Repo
import app.akasha.ui.AkashaApp
import app.akasha.ui.AkashaTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repo = Repo(applicationContext)
        setContent {
            AkashaTheme {
                AkashaApp(repo)
            }
        }
    }
}
