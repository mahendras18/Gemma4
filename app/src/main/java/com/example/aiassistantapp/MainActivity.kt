package com.example.aiassistantapp

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.core.content.ContextCompat
import com.example.aiassistantapp.ui.MainScreen
import com.example.aiassistantapp.viewmodel.AssistantViewModel

class MainActivity : ComponentActivity() {
    private val assistantViewModel: AssistantViewModel by viewModels()

    private val requestPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* handled in UI */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermission.launch(Manifest.permission.RECORD_AUDIO)
        }

        setContent {
            MaterialTheme {
                Surface(color = MaterialTheme.colorScheme.background) {
                    assistantViewModel.initTts(this)
                    assistantViewModel.initCache(this)   // ← Room DB cache
                    MainScreen(viewModel = assistantViewModel, context = this)
                }
            }
        }
    }

    override fun onDestroy() {
        assistantViewModel.clearCacheOnExit()
        super.onDestroy()
    }
}

