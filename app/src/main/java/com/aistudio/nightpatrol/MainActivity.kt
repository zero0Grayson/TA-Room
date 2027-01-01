package com.aistudio.nightpatrol

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.aistudio.occollection.core.jelly.OcCollectionTheme
import com.aistudio.occollection.ui.navigation.CollectionNavHost
import com.aistudio.occollection.viewmodel.CollectionViewModel

class MainActivity : ComponentActivity() {
    private val viewModel: CollectionViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            OcCollectionTheme {
                CollectionNavHost(viewModel = viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.onForegroundChanged(foreground = true)
    }

    override fun onPause() {
        super.onPause()
        viewModel.onForegroundChanged(foreground = false)
    }
}
