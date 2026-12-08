package com.andrewmetry.newspromptergemini.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.andrewmetry.newspromptergemini.data.UploadStatus
import com.andrewmetry.newspromptergemini.ui.theme.StudioColors
import com.andrewmetry.newspromptergemini.util.TextDirectionUtils

@Composable
fun RecordingsScreen(viewModel: MainViewModel) {
    val recordings by viewModel.recordings.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioColors.ObsidianBg)
            .padding(16.dp)
    ) {
        Text(
            text = "My Recordings",
            color = StudioColors.TextPrimary,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Videos upload automatically to News Prompter/Recordings in Google Drive",
            color = StudioColors.TextSecondary,
            fontSize = 12.sp
        )

        Spacer(Modifier.height(14.dp))

        if (recordings.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No recordings yet — film a video in the Prompter tab and it will appear here while uploading to Google Drive.",
                    color = StudioColors.TextSecondary,
                    textAlign = TextAlign.Center,
                    fontSize = 15.sp
                )
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(recordings, key = { it.id }) { rec ->
                    val statusColor = when (rec.uploadStatus) {
                        UploadStatus.UPLOADED -> StudioColors.SyncedEmerald
                        UploadStatus.UPLOADING -> StudioColors.BroadcastGold
                        UploadStatus.WAITING -> StudioColors.WarningAmber
                        UploadStatus.FAILED -> StudioColors.LiveCrimson
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = StudioColors.CardDark,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, StudioColors.BorderSubtle, RoundedCornerShape(14.dp))
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = rec.plainStatusLabel(),
                                    color = statusColor,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                                Text(
                                    text = TextDirectionUtils.formatDuration(rec.durationSeconds),
                                    color = StudioColors.TextPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp
                                )
                            }

                            Spacer(Modifier.height(6.dp))

                            Text(
                                text = rec.scriptTitle,
                                color = StudioColors.TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                            Text(
                                text = "${TextDirectionUtils.formatReadableDate(rec.createdAtMillis)} · ${rec.fileName}",
                                color = StudioColors.TextMuted,
                                fontSize = 11.sp
                            )

                            if (rec.uploadStatus == UploadStatus.UPLOADING) {
                                Spacer(Modifier.height(8.dp))
                                LinearProgressIndicator(
                                    progress = { (rec.uploadProgressPercent / 100f).coerceIn(0.05f, 1f) },
                                    color = StudioColors.BroadcastGold,
                                    trackColor = StudioColors.BorderSubtle,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            if (!rec.errorMessage.isNullOrBlank() && rec.uploadStatus != UploadStatus.UPLOADED) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = rec.errorMessage,
                                    color = StudioColors.WarningAmber,
                                    fontSize = 11.sp
                                )
                            }

                            Spacer(Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (rec.uploadStatus != UploadStatus.UPLOADED) {
                                    Button(
                                        onClick = { viewModel.retryUpload(rec.id) },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = StudioColors.BroadcastGold,
                                            contentColor = Color.Black
                                        ),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Upload Now", fontWeight = FontWeight.Bold)
                                    }
                                }
                                OutlinedButton(
                                    onClick = { viewModel.deleteRecording(rec.id) },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Delete Local", color = StudioColors.LiveCrimson)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
