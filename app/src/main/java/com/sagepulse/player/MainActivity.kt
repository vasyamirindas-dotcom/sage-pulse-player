package com.sagepulse.player

import android.Manifest
import android.content.ComponentName
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.sin

private val SageBgDark = Color(0xFF121513)
private val SageSurface = Color(0xFF1A201C)
private val SageSurfaceSoft = Color(0xFF232B25)
private val SageAccent = Color(0xFF8CB399)
private val SageEmerald = Color(0xFF5FA37D)
private val SageCream = Color(0xFFECEFE9)
private val SageMuted = Color(0xFF9AA59E)

private val SageColorScheme = darkColorScheme(
    primary = SageAccent,
    secondary = SageEmerald,
    background = SageBgDark,
    surface = SageSurface,
    onPrimary = Color(0xFF0E1611),
    onBackground = SageCream,
    onSurface = SageCream
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = SageColorScheme) {
                SagePlayerApp()
            }
        }
    }
}

@Composable
fun SagePlayerApp() {
    val context = LocalContext.current

    val audioPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED
        )
    }

    val notificationPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.POST_NOTIFICATIONS
    } else null

    var allTracks by remember { mutableStateOf<List<AudioTrack>>(emptyList()) }
    var selectedFolder by remember { mutableStateOf("Усі треки") }
    var skipShortAudio by remember { mutableStateOf(true) }

    var currentIndex by remember { mutableIntStateOf(-1) }
    var isPlaying by remember { mutableStateOf(false) }
    var shuffleEnabled by remember { mutableStateOf(false) }
    var repeatModeState by remember { mutableIntStateOf(Player.REPEAT_MODE_OFF) }
    var currentPosMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var sliderDragPos by remember { mutableStateOf<Float?>(null) }
    var showLibrarySheet by remember { mutableStateOf(false) }
    var coverBitmap by remember { mutableStateOf<Bitmap?>(null) }

    var mediaController by remember { mutableStateOf<MediaController?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = result[audioPermission] == true
        hasAudioPermission = granted
    }

    LaunchedEffect(Unit) {
        val toRequest = buildList {
            if (!hasAudioPermission) add(audioPermission)
            if (notificationPermission != null &&
                ContextCompat.checkSelfPermission(context, notificationPermission) != PackageManager.PERMISSION_GRANTED
            ) {
                add(notificationPermission)
            }
        }
        if (toRequest.isNotEmpty()) {
            permissionLauncher.launch(toRequest.toTypedArray())
        }
    }

    val visibleTracks = remember(allTracks, selectedFolder) {
        if (selectedFolder == "Усі треки") allTracks
        else allTracks.filter { it.folder == selectedFolder }
    }

    val folders = remember(allTracks) {
        listOf("Усі треки") + allTracks.map { it.folder }.distinct().sorted()
    }

    LaunchedEffect(hasAudioPermission, skipShortAudio) {
        if (hasAudioPermission) {
            allTracks = withContext(Dispatchers.IO) {
                MusicScanner.scanDeviceMusic(context, skipShortAudio = skipShortAudio)
            }
        }
    }

    DisposableEffect(context) {
        val sessionToken = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val controllerFuture = MediaController.Builder(context, sessionToken).buildAsync()
        var listener: Player.Listener? = null

        controllerFuture.addListener({
            val controller = controllerFuture.get()
            mediaController = controller
            isPlaying = controller.isPlaying
            shuffleEnabled = controller.shuffleModeEnabled
            repeatModeState = controller.repeatMode

            val newListener = object : Player.Listener {
                override fun onIsPlayingChanged(playing: Boolean) {
                    isPlaying = playing
                }

                override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                    val idx = controller.currentMediaItemIndex
                    if (idx >= 0) {
                        currentIndex = idx
                        durationMs = controller.duration.coerceAtLeast(0L)
                    }
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    durationMs = controller.duration.coerceAtLeast(0L)
                }

                override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                    shuffleEnabled = shuffleModeEnabled
                }

                override fun onRepeatModeChanged(repeatMode: Int) {
                    repeatModeState = repeatMode
                }
            }
            listener = newListener
            controller.addListener(newListener)
        }, ContextCompat.getMainExecutor(context))

        onDispose {
            listener?.let { mediaController?.removeListener(it) }
            MediaController.releaseFuture(controllerFuture)
        }
    }

    LaunchedEffect(mediaController, isPlaying) {
        while (true) {
            val ctrl = mediaController
            if (ctrl != null && sliderDragPos == null) {
                currentPosMs = ctrl.currentPosition.coerceAtLeast(0L)
                val dur = ctrl.duration
                if (dur > 0L) durationMs = dur
            }
            delay(300L)
        }
    }

    val activeTrack = visibleTracks.getOrNull(currentIndex) ?: allTracks.firstOrNull()

    LaunchedEffect(activeTrack?.uri) {
        val track = activeTrack ?: run {
            coverBitmap = null
            return@LaunchedEffect
        }
        coverBitmap = withContext(Dispatchers.IO) {
            MusicScanner.extractEmbeddedCover(context, track.uri)
        }
    }

    fun playTrackAt(index: Int, list: List<AudioTrack> = visibleTracks) {
        val ctrl = mediaController ?: return
        if (list.isEmpty() || index !in list.indices) return

        val mediaItems = list.map { track ->
            MediaItem.Builder()
                .setUri(track.uri)
                .setMediaId(track.id.toString())
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(track.title)
                        .setArtist(track.artist)
                        .setAlbumTitle(track.album)
                        .build()
                )
                .build()
        }
        ctrl.setMediaItems(mediaItems, index, 0L)
        ctrl.prepare()
        ctrl.play()
        currentIndex = index
        durationMs = list[index].durationMs
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF161C18),
                        SageBgDark,
                        Color(0xFF0E110F)
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        if (!hasAudioPermission) {
            PermissionPromptCard(
                onGrantClick = { permissionLauncher.launch(arrayOf(audioPermission)) }
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 22.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "SAGE PULSE",
                            style = MaterialTheme.typography.labelSmall,
                            color = SageAccent,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${allTracks.size} треків знайдено",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SageMuted
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(onClick = {
                            hasAudioPermission = ContextCompat.checkSelfPermission(
                                context, audioPermission
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasAudioPermission) {
                                allTracks = MusicScanner.scanDeviceMusic(context, skipShortAudio = skipShortAudio)
                            }
                        }) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Оновити треки",
                                tint = SageCream
                            )
                        }

                        IconButton(onClick = { showLibrarySheet = !showLibrarySheet }) {
                            Icon(
                                imageVector = Icons.Rounded.LibraryMusic,
                                contentDescription = "Список треків",
                                tint = if (showLibrarySheet) SageAccent else SageCream
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                AnimatedVisibility(
                    visible = showLibrarySheet,
                    enter = expandVertically(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
                    exit = shrinkVertically(animationSpec = tween(220)) + fadeOut(animationSpec = tween(180)),
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(270.dp),
                        shape = RoundedCornerShape(22.dp),
                        color = SageSurface,
                        tonalElevation = 2.dp
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                items(folders.size) { idx ->
                                    val folder = folders[idx]
                                    val active = folder == selectedFolder
                                    FilterChip(
                                        selected = active,
                                        onClick = { selectedFolder = folder },
                                        label = {
                                            Text(
                                                text = folder,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = SageEmerald.copy(alpha = 0.28f),
                                            selectedLabelColor = SageCream,
                                            containerColor = SageSurfaceSoft,
                                            labelColor = SageMuted
                                        )
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            if (visibleTracks.isEmpty()) {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Аудіофайлів у цій категорії не знайдено",
                                        color = SageMuted,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            } else {
                                LazyColumn(
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                    contentPadding = PaddingValues(bottom = 6.dp)
                                ) {
                                    itemsIndexed(visibleTracks) { index, track ->
                                        val isCurrent = index == currentIndex
                                        val rowBg by animateColorAsState(
                                            targetValue = if (isCurrent) SageEmerald.copy(alpha = 0.22f) else Color.Transparent,
                                            animationSpec = tween(220),
                                            label = "rowBg"
                                        )
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(rowBg)
                                                .clickable {
                                                    playTrackAt(index, visibleTracks)
                                                    showLibrarySheet = false
                                                }
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                           
