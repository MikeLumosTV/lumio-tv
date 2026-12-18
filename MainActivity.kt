package nl.lumio.tv

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import nl.lumio.tv.data.Repo
import nl.lumio.tv.ui.LumioApp
import nl.lumio.tv.ui.LumioTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Repo.init(applicationContext)
        setContent {
            LumioTheme {
                LumioApp()
            }
        }
    }

    override fun onStop() {
        super.onStop()
        Repo.persistMetaCache()
    }
}
