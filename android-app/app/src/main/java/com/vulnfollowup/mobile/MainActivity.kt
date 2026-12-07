package com.vulnfollowup.mobile

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.vulnfollowup.mobile.ui.navigation.VulnNavGraph
import com.vulnfollowup.mobile.ui.theme.VulnFollowUpTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as VulnFollowUpApp

        setContent {
            VulnFollowUpTheme {
                VulnNavGraph(
                    sessionManager = app.sessionManager,
                    repository = app.repository
                )
            }
        }
    }
}
