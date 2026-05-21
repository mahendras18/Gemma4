package com.example.aiassistantapp.ui

import android.content.Context
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.aiassistantapp.viewmodel.AssistantViewModel
import com.example.aiassistantapp.viewmodel.VoiceStatus
import com.halilibo.richtext.markdown.Markdown
import com.halilibo.richtext.ui.material3.Material3RichText

@Composable
fun VoiceModeScreen(viewModel: AssistantViewModel, context: Context) {
    val status by viewModel.voiceStatus
    val recognized by viewModel.recognizedText
    val response by viewModel.voiceResponse
    val error by viewModel.voiceError

    val isListening = status == VoiceStatus.LISTENING
    val buttonColor by animateColorAsState(
        if (isListening) MaterialTheme.colorScheme.error
        else MaterialTheme.colorScheme.primary,
        label = "mic_color"
    )

    val scrollState = rememberScrollState()

    LaunchedEffect(viewModel.voiceMessages.size) {
        if (viewModel.voiceMessages.isNotEmpty()) {
            // Wait for layout to update and then scroll to bottom
            scrollState.animateScrollTo(Int.MAX_VALUE)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(40.dp))

        // Status text
        val statusText = when (status) {
            VoiceStatus.IDLE -> "Tap the mic to speak"
            VoiceStatus.LISTENING -> "Listening..."
            VoiceStatus.PROCESSING -> "Processing..."
            VoiceStatus.SPEAKING -> "Speaking..."
        }
        Text(
            text = statusText,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(32.dp))

        // Mic and Stop buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Main mic button
            FloatingActionButton(
                onClick = {
                    when (status) {
                        VoiceStatus.IDLE -> viewModel.startRecording(context)
                        VoiceStatus.LISTENING -> viewModel.stopRecordingAndProcess()
                        // If they press mic again while speaking/processing, we stop & start listening again
                        VoiceStatus.SPEAKING, VoiceStatus.PROCESSING -> viewModel.startRecording(context)
                    }
                },
                modifier = Modifier.size(96.dp),
                shape = CircleShape,
                containerColor = buttonColor,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                if (status == VoiceStatus.PROCESSING) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(40.dp)
                    )
                } else {
                    Icon(
                        imageVector = if (isListening) Icons.Default.Stop else Icons.Default.Mic,
                        contentDescription = "Microphone",
                        modifier = Modifier.size(40.dp)
                    )
                }
            }

            // Dedicated Stop button (only visible when AI is processing or speaking)
            if (status == VoiceStatus.PROCESSING || status == VoiceStatus.SPEAKING) {
                Spacer(modifier = Modifier.width(24.dp))
                FloatingActionButton(
                    onClick = {
                        viewModel.stopPlaybackAndProcessing()
                    },
                    modifier = Modifier.size(64.dp),
                    shape = CircleShape,
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                ) {
                    Icon(
                        imageVector = Icons.Default.Stop,
                        contentDescription = "Stop completely",
                        modifier = Modifier.size(32.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(40.dp))

        // Error
        error?.let {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = it,
                    modifier = Modifier.padding(16.dp),
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
        }

        // Recognized text and AI responses history
        viewModel.voiceMessages.forEach { message ->
            if (message.isUser) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("You said:", fontWeight = FontWeight.Bold, fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSecondaryContainer)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(message.content, color = MaterialTheme.colorScheme.onSecondaryContainer)
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            } else {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = if (!message.modelName.isNullOrBlank()) "AI Response (${message.modelName}):" else "AI Response:",
                            fontWeight = FontWeight.Bold, fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onTertiaryContainer)
                        Spacer(modifier = Modifier.height(4.dp))
                        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onTertiaryContainer) {
                            Material3RichText {
                                Markdown(content = message.content)
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

