package com.example.aiassistantapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.aiassistantapp.viewmodel.AppMode
import com.example.aiassistantapp.viewmodel.AssistantViewModel

@Composable
fun HomeScreen(viewModel: AssistantViewModel) {
    // Use the Material Theme colors to match the rest of the app
    val backgroundColor = MaterialTheme.colorScheme.background
    val cardBackgroundColor = MaterialTheme.colorScheme.surfaceVariant
    val borderColor = MaterialTheme.colorScheme.outline
    val textColor = MaterialTheme.colorScheme.onBackground
    val secondaryTextColor = MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundColor)
            .padding(16.dp)
    ) {
        Spacer(modifier = Modifier.height(32.dp))

        // Header Section
        Text(
            text = "AUDIO\nMADE\nSMARTER",
            fontSize = 32.sp,
            fontWeight = FontWeight.Bold,
            color = textColor,
            lineHeight = 36.sp,
            modifier = Modifier.padding(bottom = 32.dp)
        )

        // Grid Section
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                HomeFeatureCard(
                    title = "GPT Text",
                    description = "Chat with AI using keyboard",
                    icon = Icons.Default.ChatBubbleOutline,
                    borderColor = borderColor,
                    backgroundColor = cardBackgroundColor,
                    textColor = textColor,
                    secondaryTextColor = secondaryTextColor,
                    onClick = { viewModel.switchMode(AppMode.TEXT) }
                )
            }
            item {
                HomeFeatureCard(
                    title = "GPT Voice",
                    description = "Voice assistant for anything you need",
                    icon = Icons.Default.MicNone,
                    borderColor = borderColor,
                    backgroundColor = cardBackgroundColor,
                    textColor = textColor,
                    secondaryTextColor = secondaryTextColor,
                    onClick = { viewModel.switchMode(AppMode.VOICE) }
                )
            }
            item {
                HomeFeatureCard(
                    title = "Translations",
                    description = "Real time voice translation over your audio device",
                    icon = Icons.Default.Translate,
                    borderColor = borderColor,
                    backgroundColor = cardBackgroundColor,
                    textColor = textColor,
                    secondaryTextColor = secondaryTextColor,
                    onClick = { /* Placeholder */ }
                )
            }
            item {
                HomeFeatureCard(
                    title = "Device Control",
                    description = "Voice commands for play, pause, volume and modes",
                    icon = Icons.Default.Settings,
                    borderColor = borderColor,
                    backgroundColor = cardBackgroundColor,
                    textColor = textColor,
                    secondaryTextColor = secondaryTextColor,
                    onClick = { /* Placeholder */ }
                )
            }
            item {
                HomeFeatureCard(
                    title = "Product Support",
                    description = "AI powered diagnostics and troubleshooting",
                    icon = Icons.Default.Build,
                    borderColor = borderColor,
                    backgroundColor = cardBackgroundColor,
                    textColor = textColor,
                    secondaryTextColor = secondaryTextColor,
                    onClick = { /* Placeholder */ }
                )
            }
            item {
                HomeFeatureCard(
                    title = "Google Apps",
                    description = "Manage calendar, emails and your daily productivity tasks",
                    icon = Icons.Default.Apps,
                    borderColor = borderColor,
                    backgroundColor = cardBackgroundColor,
                    textColor = textColor,
                    secondaryTextColor = secondaryTextColor,
                    onClick = { /* Placeholder */ }
                )
            }
        }
    }
}

@Composable
fun HomeFeatureCard(
    title: String,
    description: String,
    icon: ImageVector,
    borderColor: Color,
    backgroundColor: Color,
    backgroundBrush: Brush? = null,
    textColor: Color,
    secondaryTextColor: Color,
    onClick: () -> Unit
) {
    val modifier = Modifier
        .fillMaxWidth()
        .aspectRatio(0.9f) // Make them slightly taller than square
        .clip(RoundedCornerShape(16.dp))
        .border(1.dp, borderColor, RoundedCornerShape(16.dp))
        .clickable { onClick() }

    // Apply solid color or gradient brush
    val backgroundModifier = if (backgroundBrush != null) {
        modifier.background(backgroundBrush)
    } else {
        modifier.background(backgroundColor)
    }

    Box(
        modifier = backgroundModifier.padding(16.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Icon and Title Row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = textColor,
                    modifier = Modifier.size(24.dp)
                )
                Text(
                    text = title,
                    color = textColor,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    lineHeight = 16.sp
                )
            }
            
            // Description and chevron Room
            Column {
                Text(
                    text = description,
                    color = secondaryTextColor,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = "Go",
                        tint = textColor,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
