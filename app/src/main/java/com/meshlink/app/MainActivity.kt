package com.meshlink.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.meshlink.app.ui.MeshLinkApp
import com.meshlink.app.ui.MeshViewModel
import com.meshlink.app.ui.theme.MeshLinkTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val repository = (application as MeshLinkApplication).container.meshRepository

        setContent {
            MeshLinkTheme {
                val vm: MeshViewModel = viewModel(
                    factory = MeshViewModel.Factory(repository)
                )
                MeshLinkApp(viewModel = vm)
            }
        }
    }
}
