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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.andrewmetry.newspromptergemini.data.LocalScript
import com.andrewmetry.newspromptergemini.ui.theme.StudioColors
import com.andrewmetry.newspromptergemini.util.TextDirectionUtils

@Composable
fun ScriptsScreen(viewModel: MainViewModel) {
    val scripts by viewModel.scripts.collectAsState()
    var editingScript by remember { mutableStateOf<LocalScript?>(null) }
    var isCreatingNew by remember { mutableStateOf(false) }
    var deletingScript by remember { mutableStateOf<LocalScript?>(null) }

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
            Column {
                Text(
                    text = "Script Library",
                    color = StudioColors.TextPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Saved locally on this phone (works offline)",
                    color = StudioColors.TextSecondary,
                    fontSize = 12.sp
                )
            }
            Button(
                onClick = { isCreatingNew = true },
                colors = ButtonDefaults.buttonColors(
                    containerColor = StudioColors.BroadcastGold,
                    contentColor = Color.Black
                ),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("New Script", fontWeight = FontWeight.Bold)
            }
        }

        Spacer(Modifier.height(14.dp))

        if (scripts.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "No saved scripts yet — tap \"New Script\" to write or paste a script in Arabic or English.",
                        color = StudioColors.TextSecondary,
                        textAlign = TextAlign.Center,
                        fontSize = 15.sp
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = { isCreatingNew = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StudioColors.BroadcastGold,
                            contentColor = Color.Black
                        )
                    ) {
                        Text("Create First Script", fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(scripts, key = { it.id }) { script ->
                    val isRtl = TextDirectionUtils.isRtlText(script.title + " " + script.body)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = StudioColors.CardDark,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, StudioColors.BorderSubtle, RoundedCornerShape(14.dp))
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = script.title,
                                color = StudioColors.TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                textAlign = if (isRtl) TextAlign.Right else TextAlign.Left,
                                style = androidx.compose.ui.text.TextStyle(
                                    textDirection = if (isRtl) TextDirection.Rtl else TextDirection.Ltr
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = script.body,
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
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { viewModel.selectLocalScript(script) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = StudioColors.BroadcastGold,
                                        contentColor = Color.Black
                                    ),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1.2f)
                                ) {
                                    Text("Load", fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = { editingScript = script },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Edit", color = StudioColors.TextPrimary)
                                }
                                OutlinedButton(
                                    onClick = { deletingScript = script },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Delete", color = StudioColors.LiveCrimson)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (isCreatingNew || editingScript != null) {
        val target = editingScript
        var title by remember(target) { mutableStateOf(target?.title.orEmpty()) }
        var body by remember(target) { mutableStateOf(target?.body.orEmpty()) }

        AlertDialog(
            onDismissRequest = {
                isCreatingNew = false
                editingScript = null
            },
            containerColor = StudioColors.SurfaceDark,
            title = {
                Text(
                    text = if (target == null) "New Script" else "Edit Script",
                    color = StudioColors.TextPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Script Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = body,
                        onValueChange = { body = it },
                        label = { Text("Script Body (separate paragraphs with blank lines)") },
                        minLines = 6,
                        maxLines = 12,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.saveScript(target?.id, title, body, openInPrompter = true)
                        isCreatingNew = false
                        editingScript = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StudioColors.BroadcastGold,
                        contentColor = Color.Black
                    )
                ) {
                    Text("Save & Open", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        isCreatingNew = false
                        editingScript = null
                    }
                ) {
                    Text("Cancel", color = StudioColors.TextSecondary)
                }
            }
        )
    }

    deletingScript?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingScript = null },
            containerColor = StudioColors.SurfaceDark,
            title = { Text("Delete Script?", color = StudioColors.TextPrimary) },
            text = {
                Text(
                    "Remove \"${target.title}\" permanently from this device?",
                    color = StudioColors.TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteScript(target.id)
                        deletingScript = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StudioColors.LiveCrimson)
                ) {
                    Text("Delete", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingScript = null }) {
                    Text("Cancel", color = StudioColors.TextSecondary)
                }
            }
        )
    }
}
