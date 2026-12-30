package jclm.sjz.xx.client

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import jclm.sjz.xx.core.data.XxCore
import jclm.sjz.xx.core.ui.ClientApp
import jclm.sjz.xx.core.ui.XxTheme

class ClientActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        XxCore.init(applicationContext, BuildConfig.API_BASE_URL, BuildConfig.WS_BASE_URL, "client", "XX电竞", BuildConfig.DEMO_MODE)
        setContent {
            XxTheme(workbench = false) {
                ClientApp()
            }
        }
    }
}
