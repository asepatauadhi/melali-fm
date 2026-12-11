package com.music.bitchord.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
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
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private val SPOTIFY_ACCENT = Color(0xFF1DB954)
private val SPOTIFY_ACCENT_GRADIENT = listOf(Color(0xFF1DB954), Color(0xFF10B981))
private val SPOTIFY_WELL_SHAPE = RoundedCornerShape(16.dp)

private val IMPORT_LANGUAGES = listOf(
    "Tamil",
    "Telugu",
    "Kannada",
    "Malayalam",
    "Hindi",
    "English",
    "Multilingual",
    "No Preference",
    "Manual / Other",
)

private enum class SpotifyImportPhase { Form, Matching, Unmatched }

/**
 * Liquid Glass modal to paste a Spotify playlist link, match its songs on
 * YouTube Music with live animated progress, and save the playlist.
 */
@Composable
fun SpotifyImportAlert(
    hazeState: HazeState,
    signedIn: Boolean,
    /** Called once the songs are matched; [privacy] is meaningful only when signed in. */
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

    LiquidGlassModalScaffold(
        hazeState = hazeState,
        accentColor = SPOTIFY_ACCENT,
        dismissEnabled = !working,
        onDismiss = onDismiss,
    ) {
        GlassModalHeader(
            title = stringResource(R.string.spotify_import_title),
            subtitle = stringResource(
                if (signedIn) R.string.spotify_import_description
                else R.string.spotify_import_description_local,
            ),
            badgeGradient = SPOTIFY_ACCENT_GRADIENT,
        ) {
            Icon(
                imageVector = Icons.Rounded.QueueMusic,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(24.dp),
            )
        }

        Spacer(Modifier.height(16.dp))

        AnimatedContent(
            targetState = phase,
            transitionSpec = {
                (fadeIn(tween(220)) + expandVertically(tween(240))) togetherWith
                    (fadeOut(tween(150)) + shrinkVertically(tween(180)))
            },
            label = "spotifyImportPhase",
        ) { currentPhase ->
            when (currentPhase) {
                SpotifyImportPhase.Unmatched -> {
                    val missed = unmatched.orEmpty()
                    Column(modifier = Modifier.fillMaxWidth()) {
                        GlassUnmatchedList(
                            headerText = stringResource(R.string.spotify_import_unmatched, missed.size),
                            tracks = missed,
                        )
                        Spacer(Modifier.height(16.dp))
                        GlassPrimaryButton(
                            label = stringResource(R.string.done),
                            accentGradient = SPOTIFY_ACCENT_GRADIENT,
                            enabled = true,
                            onClick = onDismiss,
                        )
                    }
                }

                SpotifyImportPhase.Matching -> {
                    GlassMatchingProgressCard(
                        statusText = status ?: stringResource(R.string.spotify_import_fetching),
                        doneCount = doneCount,
                        totalCount = totalCount,
                        accentColor = SPOTIFY_ACCENT,
                    )
                }

                SpotifyImportPhase.Form -> {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        AnimatedVisibility(
                            visible = failed && !status.isNullOrBlank(),
                            enter = fadeIn(tween(180)) + expandVertically(tween(200)),
                            exit = fadeOut(tween(140)) + shrinkVertically(tween(160)),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 10.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.error.copy(alpha = 0.14f))
                                    .border(
                                        width = 0.8.dp,
                                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.4f),
                                        shape = RoundedCornerShape(12.dp),
                                    )
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                            ) {
                                Text(
                                    text = status.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }

                        // URL glass input well + 1-tap Paste chip
                        val wellBg = glassWellBackground()
                        val wellBorder = glassWellBorder()
                        val inputBorder by animateColorAsState(
                            targetValue = when {
                                validPlaylistId != null -> SPOTIFY_ACCENT.copy(alpha = 0.6f)
                                failed -> MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
                                else -> wellBorder
                            },
                            animationSpec = tween(200),
                            label = "spotifyInputBorder",
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(SPOTIFY_WELL_SHAPE)
                                .background(wellBg)
                                .border(0.9.dp, inputBorder, SPOTIFY_WELL_SHAPE)
                                .padding(start = 13.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = if (validPlaylistId != null) Icons.Rounded.CheckCircle else Icons.Rounded.Link,
                                contentDescription = null,
                                tint = if (validPlaylistId != null) SPOTIFY_ACCENT else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(9.dp))
                            Box(modifier = Modifier.weight(1f)) {
                                if (link.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.spotify_import_hint),
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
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
                                    textStyle = MaterialTheme.typography.bodySmall.copy(
                                        fontSize = 13.sp,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    ),
                                    cursorBrush = SolidColor(SPOTIFY_ACCENT),
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Uri,
                                        imeAction = ImeAction.Done,
                                    ),
                                    keyboardActions = KeyboardActions(onDone = { if (link.isNotBlank()) start() }),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            Spacer(Modifier.width(6.dp))
                            GlassActionChip(
                                label = stringResource(R.string.ai_import_paste),
                                icon = Icons.Rounded.ContentPaste,
                                accentColor = SPOTIFY_ACCENT,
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

                        Spacer(Modifier.height(14.dp))

                        Text(
                            text = stringResource(R.string.spotify_import_language_preference),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 8.dp),
                        )

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            IMPORT_LANGUAGES.forEach { lang ->
                                GlassActionChip(
                                    label = lang,
                                    highlighted = lang == selectedLanguage,
                                    accentColor = SPOTIFY_ACCENT,
                                    onClick = { selectedLanguage = lang },
                                )
                            }
                        }

                        AnimatedVisibility(
                            visible = selectedLanguage == "Manual / Other",
                            enter = fadeIn(tween(180)) + expandVertically(tween(200)),
                            exit = fadeOut(tween(140)) + shrinkVertically(tween(160)),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 10.dp)
                                    .clip(SPOTIFY_WELL_SHAPE)
                                    .background(wellBg)
                                    .border(0.8.dp, wellBorder, SPOTIFY_WELL_SHAPE)
                                    .padding(horizontal = 14.dp, vertical = 11.dp),
                            ) {
                                if (customLanguageInput.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.spotify_import_language_hint),
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                    )
                                }
                                BasicTextField(
                                    value = customLanguageInput,
                                    onValueChange = { customLanguageInput = it },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodySmall.copy(
                                        fontSize = 13.sp,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    ),
                                    cursorBrush = SolidColor(SPOTIFY_ACCENT),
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
                            GlassPrivacySelector(
                                selectedPrivacy = privacy,
                                accentColor = SPOTIFY_ACCENT,
                                enabled = true,
                                label = stringResource(R.string.who_can_see_it),
                                onSelect = { privacy = it },
                            )
                        }

                        Spacer(Modifier.height(16.dp))

                        GlassPrimaryButton(
                            label = stringResource(R.string.spotify_import_button),
                            accentGradient = SPOTIFY_ACCENT_GRADIENT,
                            enabled = link.isNotBlank(),
                            onClick = ::start,
                        )
                    }
                }
            }
        }
    }
}
