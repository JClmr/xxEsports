package jclm.sjz.xx.merchant

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import jclm.sjz.xx.core.data.XxCore
import jclm.sjz.xx.core.ui.MerchantApp
import jclm.sjz.xx.core.ui.XxTheme

class MerchantActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        XxCore.init(applicationContext, BuildConfig.API_BASE_URL, BuildConfig.WS_BASE_URL, "merchant", "XX电竞工作台", BuildConfig.DEMO_MODE)
        setContent {
            XxTheme(workbench = true) {
                MerchantApp()
            }
        }
    }
}
