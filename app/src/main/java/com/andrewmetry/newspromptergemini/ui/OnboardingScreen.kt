package com.andrewmetry.newspromptergemini.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.andrewmetry.newspromptergemini.ui.theme.StudioColors

@Composable
fun OnboardingScreen(
    viewModel: MainViewModel,
    onRequestSignIn: () -> Unit
) {
    var step by remember { mutableIntStateOf(0) }
    val signedInEmail by viewModel.signedInEmail.collectAsState()
    var permissionsGrantedNotice by remember { mutableStateOf(false) }

    val permissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        permissionsGrantedNotice = true
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioColors.ObsidianBg)
            .padding(24.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Step indicator
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "NEWS PROMPTER GEMINI",
                color = StudioColors.BroadcastGold,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 13.sp,
                letterSpacing = 1.sp
            )
            Text(
                text = "Step ${step + 1} of 3",
                color = StudioColors.TextSecondary,
                fontSize = 13.sp
            )
        }

        // Main card
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = StudioColors.SurfaceDark,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, StudioColors.BorderSubtle, RoundedCornerShape(20.dp))
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                when (step) {
                    0 -> {
                        Text(
                            text = "Film Breaking News Faster",
                            color = StudioColors.TextPrimary,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Read Arabic or English scripts scrolling right beside your front camera, record crisp 16:9 video in-app, and automatically upload to Google Drive for your editor.",
                            color = StudioColors.TextSecondary,
                            fontSize = 15.sp,
                            textAlign = TextAlign.Center,
                            lineHeight = 22.sp
                        )
                    }
                    1 -> {
                        Text(
                            text = "Connect Google Drive",
                            color = StudioColors.TextPrimary,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Sign in to automatically create \"News Prompter/Assignments\" and \"News Prompter/Recordings\" in your Drive. You can also skip and use the prompter offline.",
                            color = StudioColors.TextSecondary,
                            fontSize = 15.sp,
                            textAlign = TextAlign.Center,
                            lineHeight = 22.sp
                        )
                        if (signedInEmail != null) {
                            Text(
                                text = "Connected: $signedInEmail",
                                color = StudioColors.SyncedEmerald,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        } else {
                            Button(
                                onClick = onRequestSignIn,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = StudioColors.BroadcastGold,
                                    contentColor = Color.Black
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                            ) {
                                Text("Sign in with Google", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            }
                        }
                    }
                    else -> {
                        Text(
                            text = "Camera, Mic & Alerts",
                            color = StudioColors.TextPrimary,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Allow Camera and Microphone so you can record video inside the prompter, and allow Notifications so breaking filming assignments pop up right away.",
                            color = StudioColors.TextSecondary,
                            fontSize = 15.sp,
                            textAlign = TextAlign.Center,
                            lineHeight = 22.sp
                        )
                        Button(
                            onClick = {
                                val perms = buildList {
                                    add(Manifest.permission.CAMERA)
                                    add(Manifest.permission.RECORD_AUDIO)
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        add(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                }.toTypedArray()
                                permissionsLauncher.launch(perms)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = StudioColors.BroadcastGold,
                                contentColor = Color.Black
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                        ) {
                            Text("Grant Camera, Mic & Alerts", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        }
                        if (permissionsGrantedNotice) {
                            Text(
                                text = "Permissions updated — you're ready to roll!",
                                color = StudioColors.SyncedEmerald,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }
        }

        // Bottom navigation
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (step > 0) {
                OutlinedButton(
                    onClick = { step -= 1 },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                ) {
                    Text("Back", color = StudioColors.TextPrimary)
                }
            }
            Button(
                onClick = {
                    if (step < 2) step += 1 else viewModel.completeOnboarding()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = StudioColors.BroadcastGold,
                    contentColor = Color.Black
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1.5f)
                    .height(52.dp)
            ) {
                Text(
                    text = if (step < 2) "Continue" else "Open Teleprompter",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            }
        }
    }
}
