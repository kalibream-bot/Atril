package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.auth.findActivity
import com.example.data.LiveSession
import com.example.data.LyricsParser
import com.example.data.Song
import com.example.data.UiState
import com.example.ui.theme.ChordSky
import com.example.ui.theme.IvoryText
import com.example.ui.theme.LiveEmerald
import com.example.ui.theme.LiveEmeraldDim
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.PewterText
import com.example.ui.theme.StageAmber
import com.example.ui.theme.StageAmberDim
import com.example.ui.theme.StageBlack
import com.example.ui.theme.StageCrimson
import com.example.ui.theme.StageCrimsonDim
import com.example.ui.theme.StageObsidian

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StageScreen(
    sessionCode: String,
    liveSessionState: UiState<LiveSession?>,
    currentUserId: String,
    hostQueue: List<Song>,
    onBackToHub: () -> Unit,
    onLeaveViewerSession: () -> Unit,
    onEndHostSession: () -> Unit,
    onSelectSection: (Int) -> Unit,
    onToggleBlackout: (currentBlackout: Boolean, currentSectionIndex: Int) -> Unit,
    onToggleHostChords: (showChords: Boolean, currentSectionIndex: Int) -> Unit,
    onChangeHostTranspose: (steps: Int, currentSectionIndex: Int) -> Unit,
    onSwitchSong: (Int) -> Unit,
    onRetry: () -> Unit
) {
    val context = LocalContext.current

    // Keep screen awake on music stands during live projection
    DisposableEffect(context) {
        val window = context.findActivity()?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    BackHandler(onBack = onBackToHub)

    var showOptionsSheet by remember { mutableStateOf(false) }
    var showEndConfirmDialog by remember { mutableStateOf(false) }

    // Local display preferences (each musician can customize without disrupting others)
    var fontSizeSp by remember { mutableFloatStateOf(26f) }
    var localShowChords by remember { mutableStateOf<Boolean?>(null) }
    var localTransposeOverride by remember { mutableIntStateOf(0) }
    var freeLookSectionIndex by remember { mutableStateOf<Int?>(null) }

    when (liveSessionState) {
        is UiState.Loading -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(StageObsidian),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator(color = StageAmber)
                    Text("Conectando a la sala $sessionCode…", color = PewterText)
                }
            }
            return
        }
        is UiState.Error -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(StageObsidian)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(liveSessionState.message, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedButton(onClick = onBackToHub) { Text(stringResource(R.string.action_back)) }
                        Button(onClick = onRetry) { Text(stringResource(R.string.action_retry)) }
                    }
                }
            }
            return
        }
        is UiState.Success -> {
            val session = liveSessionState.data
            if (session == null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(StageObsidian)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text("Conectando a la sala $sessionCode…", color = PewterText)
                        OutlinedButton(onClick = onBackToHub) { Text(stringResource(R.string.action_back)) }
                    }
                }
                return
            }

            val isHost = session.hostId == currentUserId
            val isEnded = session.status == "ended"
            val sections = remember(session.currentSongLyrics) { LyricsParser.parse(session.currentSongLyrics) }
            val hostSectionIdx = session.currentSectionIndex.coerceIn(0, (sections.size - 1).coerceAtLeast(0))

            // Reset viewer free-look when host switches songs
            LaunchedEffect(session.currentSongIndex, session.currentSongTitle) {
                freeLookSectionIndex = null
            }

            val displaySectionIdx = if (!isHost && freeLookSectionIndex != null) {
                freeLookSectionIndex!!.coerceIn(0, (sections.size - 1).coerceAtLeast(0))
            } else {
                hostSectionIdx
            }
            val currentSection = sections.getOrNull(displaySectionIdx)
            val nextSection = sections.getOrNull(displaySectionIdx + 1)

            val showChords = localShowChords ?: session.showChordsDefault
            val effectiveTranspose = if (isHost) session.transposeSteps else (session.transposeSteps + localTransposeOverride).coerceIn(-12, 12)
            val effectiveKey = remember(session.currentSongKey, effectiveTranspose) {
                LyricsParser.transposeKey(session.currentSongKey, effectiveTranspose)
            }
            val preferFlats = effectiveKey.contains('b') || effectiveKey in setOf("F", "Dm", "Gm", "Cm", "Fm")

            val stageBg = if (session.blackout && !isHost) StageBlack else StageObsidian

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(stageBg)
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .windowInsetsPadding(WindowInsets.navigationBars)
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // --- TOP STAGE BAR ---
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        IconButton(
                            onClick = onBackToHub,
                            modifier = Modifier.testTag("stage_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.action_back),
                                tint = IvoryText
                            )
                        }

                        // Live Status Badge
                        val inFreeLook = !isHost && freeLookSectionIndex != null && freeLookSectionIndex != hostSectionIdx
                        val badgeColor = when {
                            isEnded -> StageCrimsonDim
                            session.blackout -> StageCrimsonDim
                            inFreeLook -> StageAmberDim
                            isHost -> StageAmberDim
                            else -> LiveEmeraldDim
                        }
                        val badgeTextColor = when {
                            isEnded || session.blackout -> StageCrimson
                            inFreeLook || isHost -> StageAmber
                            else -> LiveEmerald
                        }
                        Surface(
                            shape = CircleShape,
                            color = badgeColor,
                            modifier = Modifier.weight(1f, fill = false)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(badgeTextColor)
                                )
                                Text(
                                    text = when {
                                        isEnded -> "FINALIZADA"
                                        session.blackout && isHost -> "EN NEGRO · Anfitrión"
                                        inFreeLook -> stringResource(R.string.stage_free_look)
                                        isHost -> stringResource(R.string.stage_live_host)
                                        else -> stringResource(R.string.stage_live_viewer)
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = badgeTextColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Spacer(modifier = Modifier.weight(1f))

                        // Room Code Pill (tap to copy)
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .clickable {
                                    copyRoomCode(context, sessionCode)
                                }
                                .testTag("stage_room_code_pill")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = sessionCode,
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                                    color = StageAmber,
                                    fontWeight = FontWeight.Bold
                                )
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = stringResource(R.string.stage_share_code),
                                    tint = PewterText,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }

                        IconButton(onClick = { shareRoomCode(context, sessionCode, session.title) }) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = stringResource(R.string.stage_share_code),
                                tint = IvoryText
                            )
                        }

                        IconButton(
                            onClick = { showOptionsSheet = true },
                            modifier = Modifier.testTag("stage_options_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = "Ajustes de proyección",
                                tint = IvoryText
                            )
                        }
                    }

                    // --- SONG METADATA BAR ---
                    if (!session.blackout || isHost) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 6.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = session.currentSongTitle,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = IvoryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val meta = buildString {
                                    if (session.currentSongArtist.isNotBlank()) append(session.currentSongArtist).append(" · ")
                                    if (session.totalSongs > 1) append("Canción ${session.currentSongIndex + 1}/${session.totalSongs}")
                                    else append(session.hostName)
                                }
                                Text(
                                    text = meta,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = PewterText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (effectiveKey.isNotBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = StageAmberDim
                                    ) {
                                        Text(
                                            text = effectiveKey,
                                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                                            color = StageAmber,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                if (session.currentSongBpm > 0) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant
                                    ) {
                                        Text(
                                            text = "${session.currentSongBpm} BPM",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = PewterText,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // --- ENDED BANNER ---
                    AnimatedVisibility(visible = isEnded) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = StageCrimsonDim,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(stringResource(R.string.stage_ended_title), style = MaterialTheme.typography.titleSmall, color = StageCrimson)
                                    Text(stringResource(R.string.stage_ended_desc), style = MaterialTheme.typography.bodySmall, color = IvoryText)
                                }
                                TextButton(onClick = onLeaveViewerSession) {
                                    Text(stringResource(R.string.stage_leave_session), color = IvoryText)
                                }
                            }
                        }
                    }

                    // --- MAIN LYRIC STAGE ---
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (session.blackout && !isHost) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.VisibilityOff,
                                    contentDescription = null,
                                    tint = PewterText.copy(alpha = 0.45f),
                                    modifier = Modifier.size(36.dp)
                                )
                                Text(
                                    text = stringResource(R.string.stage_blackout_message),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = PewterText.copy(alpha = 0.55f)
                                )
                            }
                        } else {
                            AnimatedContent(
                                targetState = Triple(session.currentSongTitle, displaySectionIdx, currentSection),
                                transitionSpec = {
                                    (fadeIn() + slideInVertically { it / 12 }) togetherWith (fadeOut() + slideOutVertically { -it / 12 })
                                },
                                label = "stage_slide_transition",
                                modifier = Modifier.fillMaxSize()
                            ) { (_, _, section) ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalScroll(rememberScrollState())
                                        .widthIn(max = 820.dp)
                                        .padding(vertical = 18.dp),
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    if (section == null) {
                                        Text(
                                            text = "Esperando letra…",
                                            style = MaterialTheme.typography.headlineMedium,
                                            color = PewterText
                                        )
                                    } else {
                                        // Section Header Pill
                                        Surface(
                                            shape = CircleShape,
                                            color = if (session.blackout) StageCrimsonDim else StageAmberDim.copy(alpha = 0.85f)
                                        ) {
                                            Text(
                                                text = section.label.uppercase(),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (session.blackout) StageCrimson else StageAmber,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                            )
                                        }

                                        Spacer(modifier = Modifier.height(22.dp))

                                        // Lyric + Optional Chord Lines
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(if (showChords) 16.dp else 14.dp)
                                        ) {
                                            section.lines.forEach { line ->
                                                Column(
                                                    horizontalAlignment = Alignment.Start
                                                ) {
                                                    if (showChords && line.hasChords) {
                                                        val chordText = remember(line, effectiveTranspose, preferFlats) {
                                                            LyricsParser.formatChordLine(line, effectiveTranspose, preferFlats)
                                                        }
                                                        Text(
                                                            text = chordText,
                                                            fontFamily = MonoFontFamily,
                                                            fontSize = (fontSizeSp * 0.62f).sp,
                                                            lineHeight = (fontSizeSp * 0.78f).sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = ChordSky
                                                        )
                                                    }
                                                    Text(
                                                        text = line.plainText(),
                                                        fontFamily = if (showChords && line.hasChords) MonoFontFamily else MaterialTheme.typography.displaySmall.fontFamily,
                                                        fontSize = fontSizeSp.sp,
                                                        lineHeight = (fontSizeSp * 1.32f).sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = if (session.blackout) IvoryText.copy(alpha = 0.35f) else IvoryText,
                                                        textAlign = if (showChords && line.hasChords) TextAlign.Start else TextAlign.Center
                                                    )
                                                }
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(28.dp))

                                        // Next-section confidence monitor preview
                                        if (nextSection != null) {
                                            Text(
                                                text = "${stringResource(R.string.stage_next_prefix)} [${nextSection.label}] ${nextSection.plainPreview()}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = PewterText.copy(alpha = 0.65f),
                                                textAlign = TextAlign.Center,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(horizontal = 12.dp)
                                            )
                                        } else if (session.nextSongTitle.isNotBlank()) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.MusicNote,
                                                    contentDescription = null,
                                                    tint = StageAmber.copy(alpha = 0.7f),
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Text(
                                                    text = "Siguiente canción: ${session.nextSongTitle}",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = StageAmber.copy(alpha = 0.8f)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // --- SNAP BACK TO HOST PILL (FOR VIEWERS) ---
                    AnimatedVisibility(visible = !isHost && freeLookSectionIndex != null && freeLookSectionIndex != hostSectionIdx) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Button(
                                onClick = { freeLookSectionIndex = null },
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = LiveEmerald,
                                    contentColor = MaterialTheme.colorScheme.onSecondary
                                ),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.stage_follow_host), fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    // --- BOTTOM CONTROL DOCK ---
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // Section Jump Strip
                            if (sections.isNotEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    sections.forEachIndexed { index, section ->
                                        val isCurrentDisplay = index == displaySectionIdx
                                        val isHostCurrent = index == hostSectionIdx
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = when {
                                                isCurrentDisplay && isHost -> StageAmber
                                                isCurrentDisplay -> LiveEmerald
                                                else -> MaterialTheme.colorScheme.surfaceVariant
                                            },
                                            modifier = Modifier
                                                .height(48.dp)
                                                .then(
                                                    if (!isHost && isHostCurrent && !isCurrentDisplay) {
                                                        Modifier.border(1.5.dp, LiveEmerald, RoundedCornerShape(12.dp))
                                                    } else Modifier
                                                )
                                                .clickable(enabled = !isEnded) {
                                                    if (isHost) onSelectSection(index)
                                                    else freeLookSectionIndex = if (index == hostSectionIdx) null else index
                                                }
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                modifier = Modifier.padding(horizontal = 14.dp)
                                            ) {
                                                Text(
                                                    text = section.shortLabel,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isCurrentDisplay) StageObsidian else IvoryText
                                                )
                                                Text(
                                                    text = section.label,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = if (isCurrentDisplay) StageObsidian.copy(alpha = 0.8f) else PewterText,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            if (isHost) {
                                // Host Slide & Blackout Controls
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Button(
                                        onClick = { onSelectSection((hostSectionIdx - 1).coerceAtLeast(0)) },
                                        enabled = !isEnded && hostSectionIdx > 0,
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                            contentColor = IvoryText
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(54.dp)
                                            .testTag("host_prev_section_button")
                                    ) {
                                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(stringResource(R.string.stage_prev_section))
                                    }

                                    Button(
                                        onClick = { onToggleBlackout(session.blackout, hostSectionIdx) },
                                        enabled = !isEnded,
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (session.blackout) StageCrimson else MaterialTheme.colorScheme.surfaceVariant,
                                            contentColor = IvoryText
                                        ),
                                        modifier = Modifier
                                            .height(54.dp)
                                            .testTag("host_blackout_button")
                                    ) {
                                        Icon(
                                            imageVector = if (session.blackout) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                            contentDescription = stringResource(R.string.stage_blackout_label)
                                        )
                                    }

                                    Button(
                                        onClick = { onSelectSection((hostSectionIdx + 1).coerceAtMost((sections.size - 1).coerceAtLeast(0))) },
                                        enabled = !isEnded && hostSectionIdx < sections.lastIndex,
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = StageAmber,
                                            contentColor = MaterialTheme.colorScheme.onPrimary
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(54.dp)
                                            .testTag("host_next_section_button")
                                    ) {
                                        Text(stringResource(R.string.stage_next_section), fontWeight = FontWeight.Bold)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null)
                                    }
                                }

                                // Host Setlist Prev/Next Song Row
                                if (hostQueue.size > 1) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        TextButton(
                                            enabled = !isEnded && session.currentSongIndex > 0,
                                            onClick = { onSwitchSong(session.currentSongIndex - 1) }
                                        ) {
                                            Icon(Icons.Rounded.SkipPrevious, contentDescription = null)
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Canción ant.")
                                        }
                                        Text(
                                            text = "${session.currentSongIndex + 1} / ${hostQueue.size}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = PewterText
                                        )
                                        TextButton(
                                            enabled = !isEnded && session.currentSongIndex < hostQueue.lastIndex,
                                            onClick = { onSwitchSong(session.currentSongIndex + 1) }
                                        ) {
                                            Text("Sig. canción")
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Icon(Icons.Rounded.SkipNext, contentDescription = null)
                                        }
                                    }
                                }
                            } else {
                                // Viewer Quick Local Controls
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedButton(
                                        onClick = { localShowChords = !showChords },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Text(
                                            text = if (showChords) "Ocultar acordes" else "Ver acordes",
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(onClick = { fontSizeSp = (fontSizeSp - 2f).coerceAtLeast(18f) }) {
                                            Icon(Icons.Rounded.Remove, contentDescription = "Reducir letra", tint = IvoryText)
                                        }
                                        Text(
                                            text = "${fontSizeSp.toInt()}pt",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = PewterText
                                        )
                                        IconButton(onClick = { fontSizeSp = (fontSizeSp + 2f).coerceAtMost(44f) }) {
                                            Icon(Icons.Rounded.Add, contentDescription = "Aumentar letra", tint = IvoryText)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (showOptionsSheet) {
                val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
                ModalBottomSheet(
                    onDismissRequest = { showOptionsSheet = false },
                    sheetState = sheetState,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .padding(bottom = 32.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text("Opciones de atril", style = MaterialTheme.typography.headlineSmall)

                        // Chords toggle
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(stringResource(R.string.stage_chords_label), style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = if (isHost) "Preferencia predeterminada para todos" else "Solo en tu dispositivo",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = PewterText
                                )
                            }
                            Switch(
                                checked = showChords,
                                onCheckedChange = { checked ->
                                    if (isHost) {
                                        localShowChords = checked
                                        onToggleHostChords(checked, hostSectionIdx)
                                    } else {
                                        localShowChords = checked
                                    }
                                }
                            )
                        }

                        // Font size stepper
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Tamaño de letra", style = MaterialTheme.typography.titleMedium)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { fontSizeSp = (fontSizeSp - 2f).coerceAtLeast(18f) }) {
                                    Text("A-")
                                }
                                Text("${fontSizeSp.toInt()}", style = MaterialTheme.typography.titleMedium)
                                OutlinedButton(onClick = { fontSizeSp = (fontSizeSp + 2f).coerceAtMost(44f) }) {
                                    Text("A+")
                                }
                            }
                        }

                        // Transpose stepper
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Transponer tono", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "Tono actual: $effectiveKey (${if (effectiveTranspose >= 0) "+$effectiveTranspose" else "$effectiveTranspose"})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = StageAmber
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                IconButton(
                                    onClick = {
                                        if (isHost) onChangeHostTranspose(session.transposeSteps - 1, hostSectionIdx)
                                        else localTransposeOverride = (localTransposeOverride - 1).coerceIn(-12, 12)
                                    }
                                ) {
                                    Icon(Icons.Rounded.Remove, contentDescription = "Bajar semitono")
                                }
                                IconButton(
                                    onClick = {
                                        if (isHost) onChangeHostTranspose(session.transposeSteps + 1, hostSectionIdx)
                                        else localTransposeOverride = (localTransposeOverride + 1).coerceIn(-12, 12)
                                    }
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = "Subir semitono")
                                }
                            }
                        }

                        // Setlist songs quick picker for Host
                        if (isHost && hostQueue.size > 1) {
                            Text("Canciones en la lista", style = MaterialTheme.typography.labelLarge, color = StageAmber)
                            hostQueue.forEachIndexed { idx, song ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (idx == session.currentSongIndex) StageAmberDim else MaterialTheme.colorScheme.surface,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            showOptionsSheet = false
                                            onSwitchSong(idx)
                                        }
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.padding(14.dp)
                                    ) {
                                        Text("${idx + 1}.", style = MaterialTheme.typography.labelMedium, color = StageAmber)
                                        Text(
                                            text = song.title,
                                            style = MaterialTheme.typography.bodyLarge,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(song.musicalKey, style = MaterialTheme.typography.labelMedium, color = PewterText)
                                    }
                                }
                            }
                        }

                        // End or leave session button
                        if (isHost) {
                            Button(
                                onClick = {
                                    showOptionsSheet = false
                                    showEndConfirmDialog = true
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = StageCrimsonDim,
                                    contentColor = StageCrimson
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("end_session_button")
                            ) {
                                Icon(Icons.Rounded.StopCircle, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.stage_end_session), fontWeight = FontWeight.Bold)
                            }
                        } else {
                            OutlinedButton(
                                onClick = {
                                    showOptionsSheet = false
                                    onLeaveViewerSession()
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().height(52.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.ExitToApp, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.stage_leave_session))
                            }
                        }
                    }
                }
            }

            if (showEndConfirmDialog) {
                AlertDialog(
                    onDismissRequest = { showEndConfirmDialog = false },
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    title = { Text(stringResource(R.string.stage_end_confirm_title)) },
                    text = { Text(stringResource(R.string.stage_end_confirm_body)) },
                    dismissButton = {
                        TextButton(onClick = { showEndConfirmDialog = false }) {
                            Text(stringResource(R.string.action_cancel))
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                showEndConfirmDialog = false
                                onEndHostSession()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = StageCrimson,
                                contentColor = IvoryText
                            )
                        ) {
                            Text(stringResource(R.string.stage_end_session))
                        }
                    }
                )
            }
        }
    }
}

private fun copyRoomCode(context: Context, code: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText("Código Atril", code))
    Toast.makeText(context, context.getString(R.string.stage_code_copied), Toast.LENGTH_SHORT).show()
}

private fun shareRoomCode(context: Context, code: String, title: String) {
    val text = "Únete a la proyección en vivo \"$title\" en Atril.\nCódigo de sala: $code"
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, context.getString(R.string.stage_share_code)))
}
