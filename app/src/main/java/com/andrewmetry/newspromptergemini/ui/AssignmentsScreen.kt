package com.andrewmetry.newspromptergemini.ui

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.andrewmetry.newspromptergemini.ui.theme.StudioColors
import com.andrewmetry.newspromptergemini.util.TextDirectionUtils

@Composable
fun AssignmentsScreen(
    viewModel: MainViewModel,
    onRequestSignIn: () -> Unit
) {
    val assignments by viewModel.assignments.collectAsState()
    val signedInEmail by viewModel.signedInEmail.collectAsState()
    val isSyncing by viewModel.isSyncingDrive.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioColors.ObsidianBg)
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Assignments Inbox",
                    color = StudioColors.TextPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (signedInEmail != null) {
                        "Synced with Google Drive ($signedInEmail)"
                    } else {
                        "Sign in with Google Drive to receive stories"
                    },
                    color = StudioColors.TextSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (signedInEmail == null) {
                Button(
                    onClick = onRequestSignIn,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StudioColors.BroadcastGold,
                        contentColor = Color.Black
                    )
                ) {
                    Text("Sign In", fontWeight = FontWeight.Bold)
                }
            } else {
                OutlinedButton(
                    onClick = { viewModel.syncFromDrive(silent = false) },
                    enabled = !isSyncing
                ) {
                    if (isSyncing) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = StudioColors.BroadcastGold,
                            modifier = Modifier.height(16.dp)
                        )
                    } else {
                        Text("Refresh Drive", color = StudioColors.BroadcastGold)
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        if (assignments.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "No assignments yet — when your assistant sends you a story, it appears here.",
                        color = StudioColors.TextSecondary,
                        textAlign = TextAlign.Center,
                        fontSize = 15.sp
                    )
                    Spacer(Modifier.height(12.dp))
                    if (signedInEmail == null) {
                        Button(
                            onClick = onRequestSignIn,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = StudioColors.BroadcastGold,
                                contentColor = Color.Black
                            )
                        ) {
                            Text("Sign in with Google Drive", fontWeight = FontWeight.Bold)
                        }
                    } else {
                        OutlinedButton(onClick = { viewModel.syncFromDrive(silent = false) }) {
                            Text("Check Google Drive Now", color = StudioColors.BroadcastGold)
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(assignments, key = { it.id + "_" + it.driveFileId }) { item ->
                    val isRtl = TextDirectionUtils.isRtlText(item.headline + " " + item.script)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = StudioColors.CardDark,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                width = 1.dp,
                                color = if (item.isDone) StudioColors.BorderSubtle else StudioColors.BroadcastGold,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable { viewModel.selectAssignment(item) }
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (item.isDone) "FILMED & UPLOADED" else "READY TO FILM",
                                    color = if (item.isDone) StudioColors.SyncedEmerald else StudioColors.BroadcastGold,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                )
                                Text(
                                    text = TextDirectionUtils.formatReadableDate(item.modifiedTimeMillis),
                                    color = StudioColors.TextMuted,
                                    fontSize = 11.sp
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = item.headline,
                                color = StudioColors.TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp,
                                textAlign = if (isRtl) TextAlign.Right else TextAlign.Left,
                                style = androidx.compose.ui.text.TextStyle(
                                    textDirection = if (isRtl) TextDirection.Rtl else TextDirection.Ltr
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (item.script.isNotBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = item.script,
                                    color = StudioColors.TextSecondary,
                                    fontSize = 13.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = if (isRtl) TextAlign.Right else TextAlign.Left,
                                    style = androidx.compose.ui.text.TextStyle(
                                        textDirection = if (isRtl) TextDirection.Rtl else TextDirection.Ltr
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Button(
                                onClick = { viewModel.selectAssignment(item) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = StudioColors.BroadcastGold,
                                    contentColor = Color.Black
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Open in Teleprompter", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}
