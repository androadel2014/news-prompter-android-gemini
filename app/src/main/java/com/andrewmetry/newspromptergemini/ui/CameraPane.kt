package com.andrewmetry.newspromptergemini.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.view.ViewGroup
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.core.UseCaseGroup
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.core.AspectRatio
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.andrewmetry.newspromptergemini.ui.theme.StudioColors
import com.andrewmetry.newspromptergemini.util.TextDirectionUtils
import java.io.File

class CameraRecorderController {
    internal var videoCapture: VideoCapture<Recorder>? = null
    internal var activeRecording: Recording? = null

    fun startRecording(
        context: Context,
        outputFile: File,
        onStarted: () -> Unit,
        onDurationTick: (Long) -> Unit,
        onFinalized: (Boolean, Long, String?) -> Unit
    ): Boolean {
        val vc = videoCapture ?: return false
        val hasAudio = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        val outputOptions = FileOutputOptions.Builder(outputFile).build()
        val pending = vc.output.prepareRecording(context, outputOptions).apply {
            if (hasAudio) withAudioEnabled()
        }

        var lastSeconds = 0L
        activeRecording = pending.start(ContextCompat.getMainExecutor(context)) { event ->
            when (event) {
                is VideoRecordEvent.Start -> onStarted()
                is VideoRecordEvent.Status -> {
                    val secs = event.recordingStats.recordedDurationNanos / 1_000_000_000L
                    lastSeconds = secs
                    onDurationTick(secs)
                }
                is VideoRecordEvent.Finalize -> {
                    activeRecording = null
                    val hasError = event.hasError()
                    val errorMsg = if (hasError) "Camera error code ${event.error}" else null
                    onFinalized(!hasError, lastSeconds, errorMsg)
                }
            }
        }
        return true
    }

    fun stopRecording() {
        activeRecording?.stop()
        activeRecording = null
    }
}

@Composable
fun CameraPane(
    controller: CameraRecorderController,
    useFrontCamera: Boolean,
    isRecording: Boolean,
    recordingSeconds: Long,
    hasCameraPermission: Boolean,
    onRequestPermission: () -> Unit,
    onSwitchLens: () -> Unit,
    onTurnCameraOff: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var cameraError by remember { mutableStateOf<String?>(null) }

    val previewView = remember {
        PreviewView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }

    LaunchedEffect(hasCameraPermission, useFrontCamera) {
        if (!hasCameraPermission) return@LaunchedEffect
        cameraError = null
        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener({
            runCatching {
                val cameraProvider = providerFuture.get()
                val selector = if (useFrontCamera) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }

                // Same 16:9 stream feeds both preview and video recorder, cropped to portrait 9:16 pane
                val resolutionSelector = ResolutionSelector.Builder()
                    .setAspectRatioStrategy(AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY)
                    .build()

                val preview = Preview.Builder()
                    .setResolutionSelector(resolutionSelector)
                    .build()
                    .also { it.surfaceProvider = previewView.surfaceProvider }

                val qualitySelector = QualitySelector.fromOrderedList(
                    listOf(Quality.FHD, Quality.HD),
                    FallbackStrategy.higherQualityOrLowerThan(Quality.HD)
                )

                val recorder = Recorder.Builder()
                    .setAspectRatio(AspectRatio.RATIO_16_9)
                    .setQualitySelector(qualitySelector)
                    .build()

                val videoCapture = VideoCapture.withOutput(recorder)
                controller.videoCapture = videoCapture

                val useCaseGroupBuilder = UseCaseGroup.Builder()
                    .addUseCase(preview)
                    .addUseCase(videoCapture)

                previewView.viewPort?.let { useCaseGroupBuilder.setViewPort(it) }

                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    selector,
                    useCaseGroupBuilder.build()
                )
            }.onFailure { err ->
                cameraError = err.message ?: "Unable to start camera"
            }
        }, ContextCompat.getMainExecutor(context))
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                ProcessCameraProvider.getInstance(context).get().unbindAll()
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(StudioColors.ObsidianBg)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        if (!hasCameraPermission) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(14.dp))
                    .background(StudioColors.SurfaceDark)
                    .border(1.dp, StudioColors.BorderSubtle, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Button(
                    onClick = onRequestPermission,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StudioColors.BroadcastGold,
                        contentColor = Color.Black
                    )
                ) {
                    Text("Allow Camera & Microphone", fontWeight = FontWeight.Bold)
                }
            }
        } else {
            // 9:16 portrait preview pane centered inside the camera strip
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .aspectRatio(9f / 16f)
                    .clip(RoundedCornerShape(12.dp))
                    .border(
                        width = if (isRecording) 2.5.dp else 1.dp,
                        color = if (isRecording) StudioColors.LiveCrimson else StudioColors.BorderSubtle,
                        shape = RoundedCornerShape(12.dp)
                    )
            ) {
                AndroidView(
                    factory = { previewView },
                    modifier = Modifier.fillMaxSize()
                )

                if (cameraError != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xCC000000)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = cameraError ?: "",
                            color = StudioColors.WarningAmber,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }
            }

            // Left overlay: REC indicator & timer while recording, or lens badge
            Row(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isRecording) {
                    val pulse by rememberInfiniteTransition(label = "rec_pulse").animateFloat(
                        initialValue = 1f,
                        targetValue = 0.25f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(600),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "rec_alpha"
                    )
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(StudioColors.LiveCrimson)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .alpha(pulse)
                                .clip(CircleShape)
                                .background(Color.White)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "REC ${TextDirectionUtils.formatDuration(recordingSeconds)}",
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp
                        )
                    }
                } else {
                    OutlinedButton(
                        onClick = onSwitchLens,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = if (useFrontCamera) "Front Cam" else "Back Cam",
                            fontSize = 12.sp,
                            color = StudioColors.TextPrimary
                        )
                    }
                }
            }

            // Right overlay: Turn camera off button (disabled while recording)
            if (!isRecording) {
                OutlinedButton(
                    onClick = onTurnCameraOff,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 4.dp)
                ) {
                    Text(
                        text = "Camera Off",
                        fontSize = 12.sp,
                        color = StudioColors.TextSecondary
                    )
                }
            }
        }
    }
}
