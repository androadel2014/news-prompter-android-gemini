package com.andrewmetry.newspromptergemini.ui

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.andrewmetry.newspromptergemini.data.CameraLayout
import com.andrewmetry.newspromptergemini.data.PrompterSettings
import com.andrewmetry.newspromptergemini.ui.theme.StudioColors
import com.andrewmetry.newspromptergemini.util.TextDirectionUtils
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun PrompterScreen(
    viewModel: MainViewModel,
    isFullscreenControlsHidden: Boolean,
    onToggleControlsHidden: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val settings by viewModel.settings.collectAsState()
    val scripts by viewModel.scripts.collectAsState()
    val assignments by viewModel.assignments.collectAsState()
    val activeSource by viewModel.activeSource.collectAsState()

    var isPlaying by remember { mutableStateOf(false) }
    var isRecording by remember { mutableStateOf(false) }
    var recordingSeconds by remember { mutableLongStateOf(0L) }
    var activeOutputFile by remember { mutableStateOf<Pair<File, String>?>(null) }

    var showPickerDropdown by remember { mutableStateOf(false) }
    var permissionRequestedOnce by remember { mutableStateOf(false) }

    val cameraController = remember { CameraRecorderController() }
    val scrollState = rememberScrollState()
    val paragraphOffsets = remember { mutableStateMapOf<Int, Int>() }
    var currentParagraphIndex by remember { mutableIntStateOf(0) }

    // Track camera & mic permissions
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        permissionRequestedOnce = true
        hasCameraPermission = result[Manifest.permission.CAMERA] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        hasMicPermission = result[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    }

    fun requestCameraAndMicOrOpenSettings() {
        val camGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        val micGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        hasCameraPermission = camGranted
        hasMicPermission = micGranted
        if (camGranted && micGranted) return

        val shouldShowCam = activity != null &&
            ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.CAMERA)
        val shouldShowMic = activity != null &&
            ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.RECORD_AUDIO)

        if (permissionRequestedOnce && !shouldShowCam && !shouldShowMic) {
            // Permanently denied -> open app settings
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
            }
            context.startActivity(intent)
        } else {
            permissionLauncher.launch(
                arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
            )
        }
    }

    // Keep screen awake whenever toggle is ON, OR while playing, OR while recording
    DisposableEffect(settings.keepScreenAwake, isPlaying, isRecording) {
        val keepAwake = settings.keepScreenAwake || isPlaying || isRecording
        if (keepAwake) {
            activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    val paragraphs = remember(activeSource?.body) {
        TextDirectionUtils.splitParagraphs(activeSource?.body.orEmpty())
    }
    val isScriptRtl = remember(activeSource?.body) {
        TextDirectionUtils.isRtlText(activeSource?.body.orEmpty())
    }

    // Reset scroll when switching scripts
    LaunchedEffect(activeSource?.title, activeSource?.body) {
        isPlaying = false
        paragraphOffsets.clear()
        currentParagraphIndex = 0
        scrollState.scrollTo(0)
    }

    // Smooth frame-based auto-scroll loop
    LaunchedEffect(isPlaying, settings.scrollSpeed) {
        if (!isPlaying) return@LaunchedEffect
        var lastFrameNanos = 0L
        var pixelAccumulator = 0f
        while (isPlaying) {
            withFrameNanos { frameNanos ->
                if (lastFrameNanos != 0L) {
                    val dtSec = (frameNanos - lastFrameNanos) / 1_000_000_000f
                    val pxPerSec = settings.scrollSpeed * 2.15f * density.density
                    pixelAccumulator += pxPerSec * dtSec
                    val deltaPx = pixelAccumulator.toInt()
                    if (deltaPx > 0) {
                        pixelAccumulator -= deltaPx
                        val nextPos = (scrollState.value + deltaPx).coerceAtMost(scrollState.maxValue)
                        scrollState.dispatchRawDelta(deltaPx.toFloat())
                        if (nextPos >= scrollState.maxValue && scrollState.maxValue > 0) {
                            isPlaying = false
                        }
                    }
                }
                lastFrameNanos = frameNanos
            }
        }
    }

    fun jumpToParagraph(index: Int) {
        if (paragraphs.isEmpty()) return
        val clamped = index.coerceIn(0, paragraphs.lastIndex)
        currentParagraphIndex = clamped
        val targetY = paragraphOffsets[clamped] ?: 0
        scope.launch {
            scrollState.animateScrollTo(targetY.coerceIn(0, scrollState.maxValue))
        }
    }

    fun computeCurrentParagraphFromScroll(): Int {
        if (paragraphOffsets.isEmpty()) return 0
        val currentY = scrollState.value
        var bestIdx = 0
        var bestDist = Int.MAX_VALUE
        for ((idx, y) in paragraphOffsets) {
            val dist = kotlin.math.abs(y - currentY)
            if (dist < bestDist) {
                bestDist = dist
                bestIdx = idx
            }
        }
        return bestIdx
    }

    fun handleRecordButtonTap() {
        if (isRecording) {
            cameraController.stopRecording()
            isPlaying = false
            return
        }

        if (!hasCameraPermission || !hasMicPermission) {
            requestCameraAndMicOrOpenSettings()
            return
        }

        if (!settings.cameraEnabled) {
            viewModel.setCameraEnabled(true)
            viewModel.showStatusBanner("Camera turned ON. Tap START VIDEO RECORDING when ready.")
            return
        }

        val (outFile, fileName) = viewModel.prepareRecordingOutputFile()
        activeOutputFile = outFile to fileName
        recordingSeconds = 0L

        val started = cameraController.startRecording(
            context = context,
            outputFile = outFile,
            onStarted = {
                isRecording = true
                isPlaying = true
            },
            onDurationTick = { secs ->
                recordingSeconds = secs
            },
            onFinalized = { success, durationSecs, errMsg ->
                isRecording = false
                isPlaying = false
                if (success && outFile.exists() && outFile.length() > 0L) {
                    viewModel.onRecordingFinished(outFile, fileName, durationSecs)
                } else {
                    viewModel.showStatusBanner("Recording could not be saved: ${errMsg ?: "Try again"}")
                }
            }
        )
        if (!started) {
            viewModel.showStatusBanner("Camera is still initializing — please tap again in a second.")
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioColors.PureBlack)
    ) {
        // Top Bar: Script Picker Dropdown + Fullscreen Toggle + Settings
        if (!isFullscreenControlsHidden) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(StudioColors.SurfaceDark)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Grouped Script Picker Dropdown
                Box(modifier = Modifier.weight(1f)) {
                    Surface(
                        onClick = { showPickerDropdown = true },
                        shape = RoundedCornerShape(10.dp),
                        color = StudioColors.CardDark,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, StudioColors.BorderSubtle, RoundedCornerShape(10.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = activeSource?.title ?: "Select Script or Assignment",
                                color = StudioColors.TextPrimary,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "▼",
                                color = StudioColors.BroadcastGold,
                                fontSize = 12.sp
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = showPickerDropdown,
                        onDismissRequest = { showPickerDropdown = false },
                        modifier = Modifier
                            .background(StudioColors.CardDark)
                            .width(300.dp)
                    ) {
                        // GROUP 1: Assignments
                        Text(
                            text = "ASSIGNMENTS",
                            color = StudioColors.BroadcastGold,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                        if (assignments.isEmpty()) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        "No assignments yet",
                                        color = StudioColors.TextMuted,
                                        fontSize = 13.sp
                                    )
                                },
                                onClick = { showPickerDropdown = false }
                            )
                        } else {
                            assignments.forEach { assignment ->
                                DropdownMenuItem(
                                    text = {
                                        val prefix = if (assignment.isDone) "[DONE] " else "● "
                                        Text(
                                            text = "$prefix${assignment.headline}",
                                            color = if (assignment.isDone) StudioColors.TextMuted else StudioColors.TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    onClick = {
                                        showPickerDropdown = false
                                        viewModel.selectAssignment(assignment)
                                    }
                                )
                            }
                        }

                        HorizontalDivider(color = StudioColors.BorderSubtle)

                        // GROUP 2: Scripts
                        Text(
                            text = "SCRIPTS",
                            color = StudioColors.BroadcastGold,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                        if (scripts.isEmpty()) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        "No local scripts yet",
                                        color = StudioColors.TextMuted,
                                        fontSize = 13.sp
                                    )
                                },
                                onClick = { showPickerDropdown = false }
                            )
                        } else {
                            scripts.forEach { script ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = script.title,
                                            color = StudioColors.TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    onClick = {
                                        showPickerDropdown = false
                                        viewModel.selectLocalScript(script)
                                    }
                                )
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = onToggleControlsHidden,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Hide Bar", fontSize = 12.sp, color = StudioColors.TextPrimary)
                }

                OutlinedButton(
                    onClick = onOpenSettings,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Settings", fontSize = 12.sp, color = StudioColors.BroadcastGold)
                }
            }
        }

        // Main Split Area: Camera Pane (~28% height) + Teleprompter Script Pane
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            val totalHeight = maxHeight
            val cameraHeight = totalHeight * 0.28f

            Column(modifier = Modifier.fillMaxSize()) {
                val cameraBlock: @Composable () -> Unit = {
                    if (settings.cameraEnabled) {
                        CameraPane(
                            controller = cameraController,
                            useFrontCamera = settings.useFrontCamera,
                            isRecording = isRecording,
                            recordingSeconds = recordingSeconds,
                            hasCameraPermission = hasCameraPermission,
                            onRequestPermission = { requestCameraAndMicOrOpenSettings() },
                            onSwitchLens = { viewModel.toggleCameraLens() },
                            onTurnCameraOff = { viewModel.setCameraEnabled(false) },
                            modifier = Modifier.height(cameraHeight)
                        )
                    } else if (!isFullscreenControlsHidden) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(StudioColors.SurfaceDark)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Button(
                                onClick = { viewModel.setCameraEnabled(true) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = StudioColors.BroadcastGold,
                                    contentColor = Color.Black
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Text(
                                    text = "Turn camera ON — film video",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                            }
                        }
                    }
                }

                val prompterBlock: @Composable () -> Unit = {
                    BoxWithConstraints(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .background(StudioColors.PureBlack)
                    ) {
                        val viewportHeight = maxHeight
                        val guideTopOffset = viewportHeight * 0.38f
                        val bottomPadding = viewportHeight * 0.62f

                        if (paragraphs.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "No script selected — pick one from the dropdown above or create a new script in the Scripts tab.",
                                    color = StudioColors.TextSecondary,
                                    textAlign = TextAlign.Center,
                                    fontSize = 16.sp
                                )
                            }
                        } else {
                            val layoutDir = if (isScriptRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
                            CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalScroll(scrollState)
                                        .padding(horizontal = 20.dp)
                                ) {
                                    // Top spacer aligns paragraph 0 right at the 38% gold reading guide
                                    Spacer(Modifier.height(guideTopOffset))

                                    paragraphs.forEachIndexed { idx, para ->
                                        val paraRtl = TextDirectionUtils.isRtlText(para)
                                        Text(
                                            text = para,
                                            color = Color.White,
                                            fontSize = settings.fontSize.sp,
                                            lineHeight = (settings.fontSize * 1.42f).sp,
                                            fontWeight = FontWeight.Medium,
                                            textAlign = if (paraRtl) TextAlign.Right else TextAlign.Left,
                                            style = androidx.compose.ui.text.TextStyle(
                                                textDirection = if (paraRtl) TextDirection.Rtl else TextDirection.Ltr
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .onGloballyPositioned { coords ->
                                                    // Offset relative to guide line (subtract guideTopOffset in px)
                                                    val guidePx = with(density) { guideTopOffset.toPx() }.toInt()
                                                    paragraphOffsets[idx] =
                                                        (coords.positionInParent().y.toInt() - guidePx).coerceAtLeast(0)
                                                }
                                                .graphicsLayer {
                                                    scaleX = if (settings.mirrorMode) -1f else 1f
                                                }
                                                .clickable { jumpToParagraph(idx) }
                                                .padding(vertical = 14.dp)
                                        )
                                    }

                                    Spacer(Modifier.height(bottomPadding))
                                }
                            }
                        }

                        // GOLD READING GUIDE LINE AT EXACTLY 38% HEIGHT
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = guideTopOffset)
                                .height(2.5.dp)
                                .background(StudioColors.BroadcastGold)
                        )

                        // Floating "Show Controls" pill when control bar is hidden
                        if (isFullscreenControlsHidden) {
                            Button(
                                onClick = onToggleControlsHidden,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xCC1B212E),
                                    contentColor = StudioColors.BroadcastGold
                                ),
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(12.dp)
                            ) {
                                Text("Show Controls", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        }
                    }
                }

                if (settings.cameraLayout == CameraLayout.ABOVE) {
                    cameraBlock()
                    prompterBlock()
                } else {
                    prompterBlock()
                    cameraBlock()
                }
            }
        }

        // Control Deck (Hidden in fullscreen mode, except a compact Stop Recording bar if recording)
        if (isFullscreenControlsHidden) {
            if (isRecording) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(StudioColors.ObsidianBg)
                        .padding(10.dp)
                ) {
                    Button(
                        onClick = { handleRecordButtonTap() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StudioColors.LiveCrimson,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                    ) {
                        Text(
                            text = "STOP VIDEO RECORDING (${TextDirectionUtils.formatDuration(recordingSeconds)})",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp
                        )
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(StudioColors.SurfaceDark)
                    .border(1.dp, StudioColors.BorderSubtle)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Big Primary Record Button (NEVER icon-only, NEVER just "record")
                Button(
                    onClick = { handleRecordButtonTap() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isRecording) StudioColors.LiveCrimson else StudioColors.LiveCrimsonDark,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                ) {
                    Text(
                        text = if (isRecording) {
                            "STOP VIDEO RECORDING  •  ${TextDirectionUtils.formatDuration(recordingSeconds)}"
                        } else {
                            "START VIDEO RECORDING"
                        },
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp
                    )
                }

                // Playback & Paragraph Navigation Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Button(
                        onClick = { isPlaying = !isPlaying },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isPlaying) StudioColors.WarningAmber else StudioColors.BroadcastGold,
                            contentColor = Color.Black
                        ),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1.2f)
                            .height(46.dp)
                    ) {
                        Text(
                            text = if (isPlaying) "Pause" else "Play",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }

                    FilledTonalButton(
                        onClick = {
                            val idx = computeCurrentParagraphFromScroll()
                            jumpToParagraph(idx - 1)
                        },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                    ) {
                        Text("Prev Para", fontSize = 12.sp, maxLines = 1)
                    }

                    FilledTonalButton(
                        onClick = {
                            val idx = computeCurrentParagraphFromScroll()
                            jumpToParagraph(idx + 1)
                        },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                    ) {
                        Text("Next Para", fontSize = 12.sp, maxLines = 1)
                    }

                    FilledTonalButton(
                        onClick = {
                            isPlaying = false
                            jumpToParagraph(0)
                        },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                    ) {
                        Text("Restart", fontSize = 12.sp, maxLines = 1)
                    }
                }

                // Speed Control Row: EXACT ±1 stepper buttons + slider (5..220, default 38)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Speed ${settings.scrollSpeed}",
                        color = StudioColors.TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        modifier = Modifier.width(74.dp)
                    )
                    OutlinedButton(
                        onClick = { viewModel.stepScrollSpeed(-1) },
                        contentPadding = PaddingValues(0.dp),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .width(44.dp)
                            .height(40.dp)
                    ) {
                        Text("-1", fontWeight = FontWeight.Bold, color = StudioColors.BroadcastGold)
                    }
                    Slider(
                        value = settings.scrollSpeed.toFloat(),
                        onValueChange = { viewModel.setScrollSpeed(it.toInt()) },
                        valueRange = PrompterSettings.MIN_SPEED.toFloat()..PrompterSettings.MAX_SPEED.toFloat(),
                        colors = SliderDefaults.colors(
                            thumbColor = StudioColors.BroadcastGold,
                            activeTrackColor = StudioColors.BroadcastGold
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = { viewModel.stepScrollSpeed(+1) },
                        contentPadding = PaddingValues(0.dp),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .width(44.dp)
                            .height(40.dp)
                    ) {
                        Text("+1", fontWeight = FontWeight.Bold, color = StudioColors.BroadcastGold)
                    }
                }

                // Font Size Control Row: EXACT ±1 stepper buttons + slider (26..80, default 44)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Font ${settings.fontSize}",
                        color = StudioColors.TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        modifier = Modifier.width(74.dp)
                    )
                    OutlinedButton(
                        onClick = { viewModel.stepFontSize(-1) },
                        contentPadding = PaddingValues(0.dp),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .width(44.dp)
                            .height(40.dp)
                    ) {
                        Text("-1", fontWeight = FontWeight.Bold, color = StudioColors.BroadcastGold)
                    }
                    Slider(
                        value = settings.fontSize.toFloat(),
                        onValueChange = { viewModel.setFontSize(it.toInt()) },
                        valueRange = PrompterSettings.MIN_FONT_SIZE.toFloat()..PrompterSettings.MAX_FONT_SIZE.toFloat(),
                        colors = SliderDefaults.colors(
                            thumbColor = StudioColors.BroadcastGold,
                            activeTrackColor = StudioColors.BroadcastGold
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = { viewModel.stepFontSize(+1) },
                        contentPadding = PaddingValues(0.dp),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .width(44.dp)
                            .height(40.dp)
                    ) {
                        Text("+1", fontWeight = FontWeight.Bold, color = StudioColors.BroadcastGold)
                    }
                }

                // Quick Toggles Row: Layout toggle + Mirror + Awake
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = { viewModel.toggleCameraLayout() },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1.5f)
                    ) {
                        Text(
                            text = settings.cameraLayout.label,
                            fontSize = 11.sp,
                            color = StudioColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    OutlinedButton(
                        onClick = { viewModel.setMirrorMode(!settings.mirrorMode) },
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(0.9f)
                    ) {
                        Text(
                            text = if (settings.mirrorMode) "Mirror ON" else "Mirror OFF",
                            fontSize = 11.sp,
                            color = if (settings.mirrorMode) StudioColors.BroadcastGold else StudioColors.TextSecondary,
                            maxLines = 1
                        )
                    }

                    OutlinedButton(
                        onClick = { viewModel.setKeepScreenAwake(!settings.keepScreenAwake) },
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(0.9f)
                    ) {
                        Text(
                            text = if (settings.keepScreenAwake) "Awake ON" else "Awake OFF",
                            fontSize = 11.sp,
                            color = if (settings.keepScreenAwake) StudioColors.BroadcastGold else StudioColors.TextSecondary,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
