package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.core.designsystem.GrahaAdminTheme

class MainActivity : ComponentActivity() {
    private val viewModel: GrahaAdminViewModel by viewModels {
        GrahaAdminViewModel.Factory((application as GrahaAdminApp).container)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GrahaAdminTheme {
                OnlineGate { GrahaAdminRoot(viewModel = viewModel) }
            }
        }
    }
}
