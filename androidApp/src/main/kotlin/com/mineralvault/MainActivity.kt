package com.mineralvault

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.mineralvault.data.DatabaseDriverFactory
import com.mineralvault.platform.LabelShareHelper

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val driverFactory = DatabaseDriverFactory(applicationContext)
        val labelShareHelper = LabelShareHelper(applicationContext)
        val seedDemo = intent?.getBooleanExtra("seed_demo", false) == true
        setContent {
            MineralVaultApp(
                driverFactory = driverFactory,
                labelShareHelper = labelShareHelper,
                seedDemoData = seedDemo
            )
        }
    }
}
