package org.refirio.lastdone

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import org.refirio.lastdone.app.LastDoneApplication
import org.refirio.lastdone.ui.navigation.LastDoneNavHost
import org.refirio.lastdone.ui.theme.LastDoneTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as LastDoneApplication
        setContent {
            LastDoneTheme {
                LastDoneNavHost(
                    loadRepository = app::loadRepository,
                    recentIcons = app.recentIcons,
                    dateChanges = app.dateChanges,
                    maintenanceFailed = app.maintenanceFailed,
                    retryMaintenance = app::purgeExpiredItems,
                )
            }
        }
    }
}
