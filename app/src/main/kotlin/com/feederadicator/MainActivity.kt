package com.feederadicator

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.feederadicator.navigation.AppNavGraph
import com.feederadicator.ui.theme.FeedEradicatorTheme
import dagger.hilt.android.AndroidEntryPoint

/**
 * Single Activity host for the Compose navigation graph.
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FeedEradicatorTheme {
                AppNavGraph()
            }
        }
    }
}
