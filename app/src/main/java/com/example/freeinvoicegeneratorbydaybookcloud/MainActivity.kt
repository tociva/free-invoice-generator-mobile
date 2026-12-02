package com.example.freeinvoicegeneratorbydaybookcloud

import android.os.Bundle
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.freeinvoicegeneratorbydaybookcloud.di.AppContainer
import com.example.freeinvoicegeneratorbydaybookcloud.platform.initializePlatform
import com.example.freeinvoicegeneratorbydaybookcloud.shared.SharedApp

class MainActivity : ComponentActivity() {

    private val appContainer by lazy {
        initializePlatform(applicationContext)
        AppContainer()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val preference = getSharedPreferences("daybook_settings", Context.MODE_PRIVATE)
            .getString("theme_mode", "SYSTEM")
        when (preference) {
            "DARK" -> setTheme(R.style.Theme_FreeInvoiceGeneratorDark)
            "LIGHT" -> setTheme(R.style.Theme_FreeInvoiceGeneratorLight)
        }
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SharedApp(appContainer)
        }
    }
}
