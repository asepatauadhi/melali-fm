package com.music.bitchord.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.bitchord.R
import com.music.bitchord.data.model.PlaylistPrivacy
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.spotify.SpotifyImportTrack
import com.music.bitchord.data.spotify.SpotifyImporter
import com.music.bitchord.sharedui.resources.Res as SharedRes
import com.music.bitchord.sharedui.resources.spotify_logo
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource

private val SPOTIFY_GREEN = Color(0xFF1ED760)
private val SPOTIFY_WELL_SHAPE = RoundedCornerShape(20.dp).continuous()
private val SPOTIFY_BADGE_SHAPE = RoundedCornerShape(14.dp).continuous()

private val IMPORT_LANGUAGES = listOf(
    "No Preference",
    "English",
    "Multilingual",
    "Hindi",
    "Tamil",
    "Telugu",
    "Kannada",
    "Malayalam",
    "Manual / Other",
)

private enum class SpotifyImportPhase { Form, Matching, Unmatched }

/**
 * Detached Apple iOS 26 Liquid Glass sheet to import a Spotify playlist link
 * and match its tracks on YouTube Music.
 */
@Composable
fun SpotifyImportAlert(
    visible: Boolean,
    hazeState: HazeState,
    signedIn: Boolean,
    onImported: (title: String, privacy: PlaylistPrivacy, songs: List<Song>) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var link by remember { mutableStateOf("") }
    var privacy by remember { mutableStateOf(PlaylistPrivacy.PRIVATE) }
    var selectedLanguage by remember { mutableStateOf("No Preference") }
    var customLanguageInput by remember { mutableStateOf("") }
    var working by remember { mutableStateOf(false) }
    var doneCount by remember { mutableIntStateOf(0) }
    var totalCount by remember { mutableIntStateOf(0) }
    var status by remember { mutableStateOf<String?>(null) }
    var failed by remember { mutableStateOf(false) }
    var unmatched by remember { mutableStateOf<List<SpotifyImportTrack>?>(null) }

    LaunchedEffect(visible) {
        if (!visible) {
            delay(260)
            if (!working) {
                unmatched = null
                failed = false
                status = null
            }
        }
    }

    val validPlaylistId = remember(link) { SpotifyImporter.extractPlaylistId(link) }

    fun start() {
        val id = SpotifyImporter.extractPlaylistId(link)
        if (id == null) {
            status = context.getString(R.string.spotify_import_invalid)
            failed = true
            return
        }
        val effectiveLanguage = if (selectedLanguage == "Manual / Other") {
            customLanguageInput.trim().ifBlank { null }
        } else {
            selectedLanguage
        }
        working = true
        failed = false
        doneCount = 0
        totalCount = 0
        status = context.getString(R.string.spotify_import_fetching)
        scope.launch {
            try {
                val (name, tracks) = SpotifyImporter.fetchPlaylistTracks(id)
                totalCount = tracks.size
                val (songs, missed) = SpotifyImporter.resolveToSongs(tracks, effectiveLanguage) { done, total ->
                    doneCount = done
                    totalCount = total
                    status = context.getString(R.string.spotify_import_matching, done, total)
                }
                if (songs.isEmpty()) error(context.getString(R.string.spotify_import_none))
                onImported(name, privacy, songs)
                link = ""
                if (missed.isEmpty()) onDismiss() else unmatched = missed
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                status = context.getString(R.string.spotify_import_failed, e.message.orEmpty())
                failed = true
            }
            working = false
        }
    }

    val phase = when {
        unmatched != null -> SpotifyImportPhase.Unmatched
        working -> SpotifyImportPhase.Matching
        else -> SpotifyImportPhase.Form
    }

    LiquidGlassSheetHost(
        visible = visible,
        hazeState = hazeState,
        accentGlow = SPOTIFY_GREEN,
        dismissEnabled = !working,
        onDismiss = onDismiss,
    ) { dragModifier ->
        val isLight = MaterialTheme.colorScheme.surface.luminance() > 0.5f

        GlassSheetHeader(
            title = stringResource(R.string.spotify_import_title),
            subtitle = stringResource(
                if (signedIn) R.string.spotify_import_description
                else R.string.spotify_import_description_local,
            ),
            dismissEnabled = !working,
            onDismiss = onDismiss,
            dragModifier = dragModifier,
            leadingBadge = {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(SPOTIFY_BADGE_SHAPE)
                        .background(
                            Brush.linearGradient(
                                if (isLight) listOf(Color(0xFF16241C), Color(0xFF0E1812))
                                else listOf(SPOTIFY_GREEN.copy(alpha = 0.20f), SPOTIFY_GREEN.copy(alpha = 0.07f)),
                            ),
                        )
                        .border(0.75.dp, SPOTIFY_GREEN.copy(alpha = 0.34f), SPOTIFY_BADGE_SHAPE),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(SharedRes.drawable.spotify_logo),
                        contentDescription = null,
                        tint = SPOTIFY_GREEN,
                        modifier = Modifier.size(23.dp),
                    )
                }
            },
        )

        Spacer(Modifier.height(16.dp))

        AnimatedContent(
            targetState = phase,
            transitionSpec = {
                (fadeIn(tween(240)) + expandVertically(spring(dampingRatio = 0.88f, stiffness = 360f))) togetherWith
                    (fadeOut(tween(150)) + shrinkVertically(tween(180)))
            },
            label = "spotifySheetPhase",
        ) { currentPhase ->
            when (currentPhase) {
                SpotifyImportPhase.Unmatched -> {
                    val missed = unmatched.orEmpty()
                    Column(modifier = Modifier.fillMaxWidth()) {
                        GlassUnmatchedSection(
                            headerText = stringResource(R.string.spotify_import_unmatched, missed.size),
                            tracks = missed,
                        )
                        Spacer(Modifier.height(16.dp))
                        GlassPrimaryPillButton(
                            label = stringResource(R.string.done),
                            enabled = true,
                            onClick = onDismiss,
                        )
                    }
                }

                SpotifyImportPhase.Matching -> {
                    GlassMatchingProgressView(
                        statusText = status ?: stringResource(R.string.spotify_import_fetching),
                        doneCount = doneCount,
                        totalCount = totalCount,
                        accentColor = SPOTIFY_GREEN,
                    )
                }

                SpotifyImportPhase.Form -> {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        AnimatedVisibility(
                            visible = failed && !status.isNullOrBlank(),
                            enter = fadeIn(tween(180)) + expandVertically(spring(stiffness = Spring.StiffnessMediumLow)),
                            exit = fadeOut(tween(140)) + shrinkVertically(tween(160)),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 12.dp)
                                    .clip(RoundedCornerShape(14.dp).continuous())
                                    .background(MaterialTheme.colorScheme.error.copy(alpha = 0.14f))
                                    .border(
                                        0.7.dp,
                                        MaterialTheme.colorScheme.error.copy(alpha = 0.35f),
                                        RoundedCornerShape(14.dp).continuous(),
                                    )
                                    .padding(horizontal = 13.dp, vertical = 10.dp),
                            ) {
                                Text(
                                    text = status.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }

                        // Sleek unified glass URL bar with animated validation icon + 1-tap paste
                        val inputBorder by animateColorAsState(
                            targetValue = when {
                                validPlaylistId != null -> SPOTIFY_GREEN.copy(alpha = 0.55f)
                                failed -> MaterialTheme.colorScheme.error.copy(alpha = 0.50f)
                                else -> glassWellStroke()
                            },
                            animationSpec = tween(220),
                            label = "spotifyUrlBorder",
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(SPOTIFY_WELL_SHAPE)
                                .background(glassWellFill())
                                .border(0.8.dp, inputBorder, SPOTIFY_WELL_SHAPE)
                                .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AnimatedContent(
                                targetState = validPlaylistId != null,
                                transitionSpec = {
                                    (fadeIn(tween(180)) + scaleIn(initialScale = 0.75f)) togetherWith
                                        (fadeOut(tween(120)) + scaleOut(targetScale = 0.75f))
                                },
                                label = "linkIcon",
                            ) { isValid ->
                                Icon(
                                    imageVector = if (isValid) Icons.Rounded.CheckCircle else Icons.Rounded.Link,
                                    contentDescription = null,
                                    tint = if (isValid) SPOTIFY_GREEN else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.50f),
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Box(modifier = Modifier.weight(1f)) {
                                if (link.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.spotify_import_hint),
                                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp),
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.42f),
                                        maxLines = 1,
                                    )
                                }
                                BasicTextField(
                                    value = link,
                                    onValueChange = {
                                        link = it
                                        if (failed) {
                                            status = null
                                            failed = false
                                        }
                                    },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = 13.5.sp,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    ),
                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.onSurface),
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Uri,
                                        imeAction = ImeAction.Done,
                                    ),
                                    keyboardActions = KeyboardActions(onDone = { if (link.isNotBlank()) start() }),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            if (link.isNotEmpty()) {
                                Spacer(Modifier.width(4.dp))
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f))
                                        .clickable { link = "" },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                                        modifier = Modifier.size(13.dp),
                                    )
                                }
                            }
                            Spacer(Modifier.width(6.dp))
                            GlassPillChip(
                                label = stringResource(R.string.ai_import_paste),
                                icon = Icons.Rounded.ContentPaste,
                                onClick = {
                                    val clip = clipboard.getText()?.text
                                    if (!clip.isNullOrBlank()) {
                                        link = clip.trim()
                                        if (failed) {
                                            status = null
                                            failed = false
                                        }
                                    }
                                },
                            )
                        }

                        Spacer(Modifier.height(15.dp))

                        Text(
                            text = stringResource(R.string.spotify_import_language_preference),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Medium,
                                fontSize = 12.sp,
                            ),
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.58f),
                            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
                        )

                        // Clean single-row horizontal scrollable glass language pills
                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            items(
                                items = IMPORT_LANGUAGES,
                                key = { it },
                                contentType = { "lang_pill" },
                            ) { lang ->
                                GlassPillChip(
                                    label = lang,
                                    selected = lang == selectedLanguage,
                                    onClick = { selectedLanguage = lang },
                                )
                            }
                        }

                        AnimatedVisibility(
                            visible = selectedLanguage == "Manual / Other",
                            enter = fadeIn(tween(180)) + expandVertically(spring(dampingRatio = 0.86f, stiffness = 380f)),
                            exit = fadeOut(tween(140)) + shrinkVertically(tween(160)),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 10.dp)
                                    .clip(SPOTIFY_WELL_SHAPE)
                                    .background(glassWellFill())
                                    .border(0.75.dp, glassWellStroke(), SPOTIFY_WELL_SHAPE)
                                    .padding(horizontal = 15.dp, vertical = 12.dp),
                            ) {
                                if (customLanguageInput.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.spotify_import_language_hint),
                                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp),
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.42f),
                                    )
                                }
                                BasicTextField(
                                    value = customLanguageInput,
                                    onValueChange = { customLanguageInput = it },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = 13.5.sp,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    ),
                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.onSurface),
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Text,
                                        imeAction = ImeAction.Done,
                                    ),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }

                        if (signedIn) {
                            Spacer(Modifier.height(14.dp))
                            GlassSlidingPrivacyControl(
                                selectedPrivacy = privacy,
                                enabled = true,
                                label = stringResource(R.string.who_can_see_it),
                                onSelect = { privacy = it },
                            )
                        }

                        Spacer(Modifier.height(16.dp))

                        GlassPrimaryPillButton(
                            label = stringResource(R.string.spotify_import_button),
                            enabled = link.isNotBlank(),
                            onClick = ::start,
                        )
                    }
                }
            }
        }
    }
}
