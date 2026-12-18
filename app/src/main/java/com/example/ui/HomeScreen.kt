package com.example.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.SavedProjectSummary
import com.example.model.BitDepth
import com.example.model.ColorMode
import com.example.ui.theme.LocalStudioTokens
import com.example.ui.theme.StudioThemeMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class DocumentPresetItem(
    val title: String,
    val subtitle: String,
    val width: Int,
    val height: Int
)

private val QUICK_PRESETS = listOf(
    DocumentPresetItem("Square 1:1", "1080 × 1080 px", 1080, 1080),
    DocumentPresetItem("HD Canvas", "1920 × 1080 px", 1920, 1080),
    DocumentPresetItem("Editorial 3:4", "1200 × 1600 px", 1200, 1600),
    DocumentPresetItem("Photo 4:3", "1600 × 1200 px", 1600, 1200)
)

@Composable
fun HomeScreen(
    themeMode: StudioThemeMode,
    savedProjects: List<SavedProjectSummary>,
    onToggleTheme: () -> Unit,
    onOpenSampleWave: () -> Unit,
    onOpenSampleAlpine: () -> Unit,
    onOpenNewDocumentDialog: () -> Unit,
    onQuickPreset: (String, Int, Int) -> Unit,
    onPickPhoto: () -> Unit,
    onOpenSavedProject: (String) -> Unit,
    onDeleteSavedProject: (String) -> Unit
) {
    val tokens = LocalStudioTokens.current

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = tokens.canvasBackdrop
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 880.dp),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = tokens.accentBlue.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, tokens.accentBlue.copy(alpha = 0.4f)),
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Layers,
                                        contentDescription = "PhotoCraft logo",
                                        tint = tokens.accentCyan,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = "PhotoCraft",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = tokens.textPrimary
                                )
                                Text(
                                    text = "Layered image studio • RGB / CMYK / Curves",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textSecondary
                                )
                            }
                        }
                        IconButton(
                            onClick = onToggleTheme,
                            modifier = Modifier.testTag("home_theme_toggle")
                        ) {
                            Icon(
                                imageVector = if (themeMode == StudioThemeMode.DarkPro) Icons.Default.LightMode else Icons.Default.DarkMode,
                                contentDescription = "Switch studio theme",
                                tint = tokens.textSecondary
                            )
                        }
                    }
                }

                // Primary Actions Row
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(
                            onClick = onOpenNewDocumentDialog,
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("new_document_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = tokens.accentBlue)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("New Canvas", fontWeight = FontWeight.SemiBold)
                        }
                        OutlinedButton(
                            onClick = onPickPhoto,
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("open_photo_button"),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, tokens.hairlineBorder)
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = tokens.textPrimary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Open Photo", color = tokens.textPrimary, fontWeight = FontWeight.Medium)
                        }
                    }
                }

                // Starter Studios Showcase
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "STARTER STUDIOS",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.textSecondary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            StarterStudioCard(
                                title = "Great Wave Studio",
                                subtitle = "4 layers • Curves, Shape, Type",
                                drawableRes = R.drawable.img_sample_botanical_1797601512144,
                                onClick = onOpenSampleWave,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("sample_wave_card")
                            )
                            StarterStudioCard(
                                title = "Alpine Dawn",
                                subtitle = "4 layers • Vibrance, Gradient",
                                drawableRes = R.drawable.img_sample_alpine_1797601511058,
                                onClick = onOpenSampleAlpine,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("sample_alpine_card")
                            )
                        }
                    }
                }

                // Quick Presets
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "QUICK DOCUMENT PRESETS",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.textSecondary
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(QUICK_PRESETS) { preset ->
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            onQuickPreset("${preset.title}.pcraft", preset.width, preset.height)
                                        }
                                        .testTag("preset_${preset.width}x${preset.height}"),
                                    color = tokens.panelSurface,
                                    border = BorderStroke(1.dp, tokens.hairlineBorder),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = preset.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = tokens.textPrimary
                                        )
                                        Text(
                                            text = preset.subtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = tokens.textSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Saved Local Projects
                item {
                    Text(
                        text = "RECENT PROJECTS",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.textSecondary
                    )
                }

                if (savedProjects.isEmpty()) {
                    item {
                        Surface(
                            color = tokens.panelSurface,
                            border = BorderStroke(1.dp, tokens.hairlineBorder),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(18.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Brush,
                                    contentDescription = null,
                                    tint = tokens.accentCyan
                                )
                                Column {
                                    Text(
                                        text = "No saved projects yet",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = tokens.textPrimary
                                    )
                                    Text(
                                        text = "Open a Starter Studio or create a canvas, then tap Save to keep your layers locally.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = tokens.textSecondary
                                    )
                                }
                            }
                        }
                    }
                } else {
                    items(savedProjects, key = { it.id }) { proj ->
                        SavedProjectRow(
                            project = proj,
                            onOpen = { onOpenSavedProject(proj.id) },
                            onDelete = { onDeleteSavedProject(proj.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StarterStudioCard(
    title: String,
    subtitle: String,
    drawableRes: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalStudioTokens.current
    Card(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = tokens.panelSurface),
        border = BorderStroke(1.dp, tokens.hairlineBorder)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.15f)
        ) {
            Image(
                painter = painterResource(id = drawableRes),
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.35f to Color.Transparent,
                            1.0f to Color(0xDD111216)
                        )
                    )
            )
            Surface(
                color = tokens.accentBlue.copy(alpha = 0.9f),
                shape = CircleShape,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                    Text("PSD Stack", style = MaterialTheme.typography.bodySmall, color = Color.White)
                }
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(12.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFD4D4D8),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun SavedProjectRow(
    project: SavedProjectSummary,
    onOpen: () -> Unit,
    onDelete: () -> Unit
) {
    val tokens = LocalStudioTokens.current
    val thumbBitmap = remember(project.thumbnailPath) {
        project.thumbnailPath?.let { BitmapFactory.decodeFile(it) }?.asImageBitmap()
    }
    val formattedDate = remember(project.updatedAtMs) {
        SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(project.updatedAtMs))
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onOpen),
        shape = RoundedCornerShape(12.dp),
        color = tokens.panelSurface,
        border = BorderStroke(1.dp, tokens.hairlineBorder)
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(tokens.panelElevated),
                contentAlignment = Alignment.Center
            ) {
                if (thumbBitmap != null) {
                    Image(
                        bitmap = thumbBitmap,
                        contentDescription = project.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(Icons.Default.Layers, contentDescription = null, tint = tokens.textSecondary)
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = project.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = tokens.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${project.width}×${project.height} • ${project.layerCount} layers • $formattedDate",
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.textSecondary
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = "Delete project",
                    tint = tokens.textSecondary
                )
            }
        }
    }
}
