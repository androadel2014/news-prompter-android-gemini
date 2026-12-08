package com.andrewmetry.newspromptergemini.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.andrewmetry.newspromptergemini.ui.theme.StudioColors

@Composable
fun SettingsDialog(
    viewModel: MainViewModel,
    onRequestSignIn: () -> Unit,
    onDismiss: () -> Unit
) {
    val settings by viewModel.settings.collectAsState()
    val signedInEmail by viewModel.signedInEmail.collectAsState()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioColors.SurfaceDark,
        title = {
            Text("Studio Settings", color = StudioColors.TextPrimary, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Google Drive Account",
                    color = StudioColors.BroadcastGold,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
                if (signedInEmail != null) {
                    Text(
                        text = "Signed in as: $signedInEmail",
                        color = StudioColors.TextPrimary,
                        fontSize = 13.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { viewModel.syncFromDrive(silent = false) }) {
                            Text("Sync Drive", color = StudioColors.BroadcastGold)
                        }
                        OutlinedButton(onClick = { viewModel.signOut() }) {
                            Text("Sign Out", color = StudioColors.LiveCrimson)
                        }
                    }
                } else {
                    Text(
                        text = "Not signed in. Sign in to sync assignments and upload videos to Google Drive.",
                        color = StudioColors.TextSecondary,
                        fontSize = 13.sp
                    )
                    Button(
                        onClick = onRequestSignIn,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StudioColors.BroadcastGold,
                            contentColor = Color.Black
                        )
                    ) {
                        Text("Sign in with Google", fontWeight = FontWeight.Bold)
                    }
                }

                HorizontalDivider(color = StudioColors.BorderSubtle)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Mirror Mode", color = StudioColors.TextPrimary, fontWeight = FontWeight.SemiBold)
                        Text("Flip teleprompter text horizontally", color = StudioColors.TextSecondary, fontSize = 12.sp)
                    }
                    Switch(
                        checked = settings.mirrorMode,
                        onCheckedChange = { viewModel.setMirrorMode(it) }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Keep Screen Awake", color = StudioColors.TextPrimary, fontWeight = FontWeight.SemiBold)
                        Text("Always awake during Play or Recording", color = StudioColors.TextSecondary, fontSize = 12.sp)
                    }
                    Switch(
                        checked = settings.keepScreenAwake,
                        onCheckedChange = { viewModel.setKeepScreenAwake(it) }
                    )
                }

                OutlinedButton(
                    onClick = { viewModel.toggleCameraLayout() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(settings.cameraLayout.label, color = StudioColors.TextPrimary)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", color = StudioColors.BroadcastGold, fontWeight = FontWeight.Bold)
            }
        }
    )
}
