package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ads.VipNativeAdCard
import com.example.data.BuiltInThemes
import com.example.data.GeneratedThemeDraft
import com.example.data.SavedTheme
import com.example.data.SharedTheme
import com.example.data.UiState
import com.example.ui.components.DrawableBanner
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.ShareDialog
import com.example.ui.components.StatusPill
import com.example.ui.components.ThemePreviewMiniBoard
import com.example.ui.theme.EmeraldWin
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.parseHexColor
import com.example.viewmodel.AiStudioState

private val EXAMPLE_PROMPTS = listOf(
    "Futuristic neon cyberpunk black and purple gaming theme",
    "Royal golden palace with warm amber glow",
    "Deep galaxy universe with shimmering nebula stars",
    "Blue ice and snow arctic crystal theme",
    "Dark hacker terminal green matrix theme",
    "Premium saffron and gold sacred arena theme",
    "Emerald forest with glowing moss accents",
    "Futuristic frosted glassmorphism hologram theme"
)

private enum class StudioTab(val label: String) {
    AI_CREATE("AI Studio"),
    BUILT_IN("Built-In (15)"),
    MY_THEMES("Saved"),
    COMMUNITY("Community")
}

@Composable
fun ThemeStudioScreen(
    activeTheme: SavedTheme,
    savedThemesState: UiState<List<SavedTheme>>,
    communityThemesState: UiState<List<SharedTheme>>,
    studioState: AiStudioState,
    onGenerateTheme: (String, SavedTheme?) -> Unit,
    onDismissDraft: () -> Unit,
    onSaveDraft: (GeneratedThemeDraft, Boolean) -> Unit,
    onApplyBuiltInOrSaved: (SavedTheme) -> Unit,
    onRenameTheme: (String, String) -> Unit,
    onDuplicateTheme: (SavedTheme) -> Unit,
    onDeleteTheme: (String) -> Unit,
    onPublishTheme: (SavedTheme) -> Unit,
    onImportShared: (SharedTheme, Boolean) -> Unit,
    onLikeShared: (String) -> Unit,
    onResetDefault: () -> Unit,
    onToast: (String) -> Unit
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableStateOf(StudioTab.AI_CREATE) }
    var promptInput by remember { mutableStateOf("") }
    var editingBaseTheme by remember { mutableStateOf<SavedTheme?>(null) }
    var renameTarget by remember { mutableStateOf<SavedTheme?>(null) }
    var renameText by remember { mutableStateOf("") }
    var shareTarget by remember { mutableStateOf<SavedTheme?>(null) }

    val savedThemes = (savedThemesState as? UiState.Success)?.data.orEmpty()
    val communityThemes = (communityThemesState as? UiState.Success)?.data.orEmpty()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Studio Hero Banner
        item {
            DrawableBanner(
                resId = R.drawable.img_theme_studio,
                contentDescription = "AI Theme Studio banner",
                overlayAlpha = 0.58f,
                modifier = Modifier.fillMaxWidth().aspectRatio(16f / 7.5f)
            ) {
                Column(
                    modifier = Modifier.align(Alignment.BottomStart).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    StatusPill(text = "POWERED BY GEMINI AI", color = Color(0xFF00F5D4))
                    Text("AI Theme Studio", style = MaterialTheme.typography.headlineLarge, color = Color.White)
                    Text(
                        "Describe any world. Preview live, save, remix & share.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFDCE6FF)
                    )
                }
            }
        }

        // Active Theme + Reset
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                        ThemeSwatchDots(activeTheme)
                        Column {
                            Text("Active: ${activeTheme.name}", style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${activeTheme.config.symbolStyle} • ${activeTheme.config.boardStyle} • ${activeTheme.config.backgroundEffect}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    TextButton(onClick = onResetDefault, modifier = Modifier.testTag("reset_default_theme")) {
                        Icon(Icons.Default.RestartAlt, contentDescription = "Reset default", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Reset")
                    }
                }
            }
        }

        // Tabs
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(StudioTab.entries) { tab ->
                    FilterChip(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        label = { Text(tab.label) },
                        modifier = Modifier.testTag("studio_tab_${tab.name.lowercase()}")
                    )
                }
            }
        }

        when (selectedTab) {
            StudioTab.AI_CREATE -> {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (editingBaseTheme != null) {
                                Surface(
                                    color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Editing: ${editingBaseTheme?.name}", style = MaterialTheme.typography.labelLarge)
                                        TextButton(onClick = { editingBaseTheme = null }) { Text("Cancel") }
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = promptInput,
                                onValueChange = { promptInput = it.take(380) },
                                label = { Text(if (editingBaseTheme != null) "Describe your edits..." else "Describe your dream theme...") },
                                placeholder = { Text("e.g., Black and purple neon with glowing X/O and glass cards") },
                                minLines = 3,
                                maxLines = 4,
                                modifier = Modifier.fillMaxWidth().testTag("ai_theme_prompt_input")
                            )
                            Text("Example prompts:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(EXAMPLE_PROMPTS) { example ->
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clickable { promptInput = example }
                                    ) {
                                        Text(
                                            example.take(32) + if (example.length > 32) "…" else "",
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                        )
                                    }
                                }
                            }
                            Button(
                                onClick = { onGenerateTheme(promptInput, editingBaseTheme) },
                                enabled = studioState !is AiStudioState.Generating && promptInput.trim().length >= 4,
                                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("generate_theme_button")
                            ) {
                                if (studioState is AiStudioState.Generating) {
                                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                    Spacer(Modifier.width(8.dp))
                                    Text(if (studioState.charsReceived > 0) "Streaming (${studioState.charsReceived} chars)..." else "Designing with Gemini...")
                                } else {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = "Generate", modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(if (editingBaseTheme != null) "Refine Theme with Gemini" else "Generate Theme with Gemini")
                                }
                            }
                        }
                    }
                }

                // Error state
                if (studioState is AiStudioState.Error) {
                    item {
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            borderColor = MaterialTheme.colorScheme.error
                        ) {
                            Text("Generation failed", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.error)
                            Text(studioState.message, style = MaterialTheme.typography.bodySmall)
                            TextButton(onClick = onDismissDraft) { Text("Dismiss") }
                        }
                    }
                }

                // Live Preview Draft before applying
                if (studioState is AiStudioState.PreviewReady) {
                    item {
                        val draft = studioState.draft
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            borderColor = EmeraldWin
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                StatusPill(text = "LIVE PREVIEW • VALIDATED JSON", color = EmeraldWin)
                                Text(draft.name, style = MaterialTheme.typography.headlineMedium)
                                Text(draft.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                ThemePreviewMiniBoard(
                                    config = draft.config,
                                    modifier = Modifier.fillMaxWidth(0.7f).align(Alignment.CenterHorizontally)
                                )
                                Text(
                                    "Symbol: ${draft.config.symbolStyle} • Board: ${draft.config.boardStyle} • FX: ${draft.config.backgroundEffect}/${draft.config.winEffect} • Glow: ${draft.config.glowIntensity}% • Sound: ${draft.config.soundProfile}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { onSaveDraft(draft, true) },
                                        modifier = Modifier.weight(1f).testTag("apply_generated_theme")
                                    ) {
                                        Text("Save & Apply")
                                    }
                                    OutlinedButton(
                                        onClick = { onSaveDraft(draft, false) },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Save Only")
                                    }
                                }
                                TextButton(onClick = onDismissDraft, modifier = Modifier.align(Alignment.End)) {
                                    Text("Discard Preview")
                                }
                            }
                        }
                    }
                }

                item {
                    VipNativeAdCard()
                }
            }

            StudioTab.BUILT_IN -> {
                items(BuiltInThemes.all, key = { it.id }) { theme ->
                    ThemeListCard(
                        theme = theme,
                        isActive = theme.id == activeTheme.id,
                        isUserOwned = false,
                        onApply = { onApplyBuiltInOrSaved(theme) },
                        onEditWithAi = {
                            editingBaseTheme = theme
                            promptInput = ""
                            selectedTab = StudioTab.AI_CREATE
                        },
                        onDuplicate = { onDuplicateTheme(theme) },
                        onShare = { shareTarget = theme },
                        onRename = {},
                        onDelete = {}
                    )
                }

                item {
                    VipNativeAdCard()
                }
            }

            StudioTab.MY_THEMES -> {
                if (savedThemes.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Default.Palette,
                            title = "No saved themes yet",
                            subtitle = "Generate a custom theme with Gemini AI or duplicate any built-in theme to customize it.",
                            actionLabel = "Open AI Studio",
                            onAction = { selectedTab = StudioTab.AI_CREATE }
                        )
                    }
                } else {
                    items(savedThemes, key = { it.id }) { theme ->
                        ThemeListCard(
                            theme = theme,
                            isActive = theme.id == activeTheme.id,
                            isUserOwned = true,
                            onApply = { onApplyBuiltInOrSaved(theme) },
                            onEditWithAi = {
                                editingBaseTheme = theme
                                promptInput = ""
                                selectedTab = StudioTab.AI_CREATE
                            },
                            onDuplicate = { onDuplicateTheme(theme) },
                            onShare = {
                                onPublishTheme(theme)
                                shareTarget = theme
                            },
                            onRename = {
                                renameTarget = theme
                                renameText = theme.name
                            },
                            onDelete = { onDeleteTheme(theme.id) }
                        )
                    }
                }
            }

            StudioTab.COMMUNITY -> {
                if (communityThemes.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Default.Share,
                            title = "Community Gallery is fresh",
                            subtitle = "Save a Gemini-generated theme and tap Share to publish it for all players!"
                        )
                    }
                } else {
                    items(communityThemes, key = { it.id }) { shared ->
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ThemePreviewMiniBoard(
                                    config = shared.config,
                                    modifier = Modifier.size(84.dp)
                                )
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(shared.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("by ${shared.authorName} • ${shared.shareCode}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                                    Text(shared.description, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Button(onClick = { onImportShared(shared, true) }) {
                                            Text("Equip")
                                        }
                                        IconButton(onClick = { onLikeShared(shared.id) }) {
                                            Icon(Icons.Default.Favorite, contentDescription = "Like theme", tint = MaterialTheme.colorScheme.secondary)
                                        }
                                        Text("${shared.likesCount}", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename Theme") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it.take(50) },
                    label = { Text("Theme name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    onRenameTheme(target.id, renameText)
                    renameTarget = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Cancel") }
            }
        )
    }

    shareTarget?.let { t ->
        ShareDialog(
            title = "Share Theme: ${t.name}",
            message = "Check out my custom DG Tic Tac Toe Royale theme \"${t.name}\"!\nColors: X ${t.config.xHex} / O ${t.config.oHex}\nStyle: ${t.config.symbolStyle}, ${t.config.boardStyle}",
            context = context,
            onCopied = { onToast("Theme details copied!") },
            onDismiss = { shareTarget = null }
        )
    }
}

@Composable
private fun ThemeListCard(
    theme: SavedTheme,
    isActive: Boolean,
    isUserOwned: Boolean,
    onApply: () -> Unit,
    onEditWithAi: () -> Unit,
    onDuplicate: () -> Unit,
    onShare: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ThemePreviewMiniBoard(
                config = theme.config,
                modifier = Modifier.size(84.dp)
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(theme.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (isActive) StatusPill(text = "Active", color = RoyalGold)
                }
                Text(theme.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Button(onClick = onApply, modifier = Modifier.height(48.dp)) {
                        Text(if (isActive) "Applied" else "Apply")
                    }
                    IconButton(onClick = onEditWithAi) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = "Edit with AI prompt", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onDuplicate) {
                        Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate theme", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onShare) {
                        Icon(Icons.Default.Share, contentDescription = "Share theme", modifier = Modifier.size(18.dp))
                    }
                }
                if (isUserOwned) {
                    Row {
                        TextButton(onClick = onRename) {
                            Icon(Icons.Default.Edit, contentDescription = "Rename", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Rename")
                        }
                        TextButton(onClick = onDelete) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Delete", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemeSwatchDots(theme: SavedTheme) {
    Row(horizontalArrangement = Arrangement.spacedBy((-6).dp)) {
        listOf(theme.config.primaryHex, theme.config.xHex, theme.config.oHex).forEach { hex ->
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(parseHexColor(hex))
                    .border(1.5.dp, Color.White.copy(alpha = 0.7f), CircleShape)
            )
        }
    }
}
