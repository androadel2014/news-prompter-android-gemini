package com.andrewmetry.newspromptergemini

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.andrewmetry.newspromptergemini.data.GoogleAuthHelper
import com.andrewmetry.newspromptergemini.fcm.NewsPrompterMessagingService
import com.andrewmetry.newspromptergemini.ui.AppTab
import com.andrewmetry.newspromptergemini.ui.AssignmentsScreen
import com.andrewmetry.newspromptergemini.ui.MainViewModel
import com.andrewmetry.newspromptergemini.ui.OnboardingScreen
import com.andrewmetry.newspromptergemini.ui.PrompterScreen
import com.andrewmetry.newspromptergemini.ui.RecordingsScreen
import com.andrewmetry.newspromptergemini.ui.ScriptsScreen
import com.andrewmetry.newspromptergemini.ui.SettingsDialog
import com.andrewmetry.newspromptergemini.ui.theme.NewsPrompterTheme
import com.andrewmetry.newspromptergemini.ui.theme.StudioColors

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handlePushIntent(intent)

        setContent {
            NewsPrompterTheme {
                NewsPrompterRoot(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handlePushIntent(intent)
    }

    private fun handlePushIntent(intent: Intent?) {
        val safeIntent = intent ?: return
        val assignmentId = safeIntent.getStringExtra(NewsPrompterMessagingService.EXTRA_ASSIGNMENT_ID)
            ?: safeIntent.getStringExtra("assignment_id")
            ?: return
        val headline = safeIntent.getStringExtra(NewsPrompterMessagingService.EXTRA_HEADLINE)
            ?: safeIntent.getStringExtra("headline")
            ?: "Breaking Assignment"
        val script = safeIntent.getStringExtra(NewsPrompterMessagingService.EXTRA_SCRIPT)
            ?: safeIntent.getStringExtra("script")
            ?: ""
        viewModel.openAssignmentFromPush(assignmentId, headline, script)
    }
}

@Composable
private fun NewsPrompterRoot(viewModel: MainViewModel) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsState()
    val selectedTab by viewModel.selectedTab.collectAsState()
    val statusBanner by viewModel.statusBanner.collectAsState()

    var isFullscreenControlsHidden by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }

    val signInLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        viewModel.handleGoogleSignInResult(result.data)
    }

    fun launchGoogleSignIn() {
        signInLauncher.launch(GoogleAuthHelper.createSignInIntent(context))
    }

    if (!settings.onboardingComplete) {
        OnboardingScreen(
            viewModel = viewModel,
            onRequestSignIn = { launchGoogleSignIn() }
        )
        return
    }

    Scaffold(
        containerColor = StudioColors.ObsidianBg,
        bottomBar = {
            if (!(selectedTab == AppTab.PROMPTER && isFullscreenControlsHidden)) {
                NavigationBar(
                    containerColor = StudioColors.SurfaceDark,
                    contentColor = StudioColors.TextPrimary
                ) {
                    AppTab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = selectedTab == tab,
                            onClick = { viewModel.selectTab(tab) },
                            icon = {
                                Text(
                                    text = when (tab) {
                                        AppTab.PROMPTER -> "REC"
                                        AppTab.ASSIGNMENTS -> "INBOX"
                                        AppTab.SCRIPTS -> "TEXT"
                                        AppTab.RECORDINGS -> "VIDEO"
                                    },
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (selectedTab == tab) StudioColors.BroadcastGold else StudioColors.TextMuted
                                )
                            },
                            label = {
                                Text(
                                    text = tab.label,
                                    fontSize = 11.sp,
                                    fontWeight = if (selectedTab == tab) FontWeight.Bold else FontWeight.Normal,
                                    maxLines = 1
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedTextColor = StudioColors.BroadcastGold,
                                unselectedTextColor = StudioColors.TextSecondary,
                                indicatorColor = StudioColors.BroadcastGoldMuted
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (!statusBanner.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF1F2736))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = statusBanner ?: "",
                        color = StudioColors.TextPrimary,
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { viewModel.clearStatusBanner() }) {
                        Text("Dismiss", color = StudioColors.BroadcastGold, fontSize = 12.sp)
                    }
                }
            }

            Box(modifier = Modifier.weight(1f)) {
                when (selectedTab) {
                    AppTab.PROMPTER -> PrompterScreen(
                        viewModel = viewModel,
                        isFullscreenControlsHidden = isFullscreenControlsHidden,
                        onToggleControlsHidden = { isFullscreenControlsHidden = !isFullscreenControlsHidden },
                        onOpenSettings = { showSettingsDialog = true }
                    )
                    AppTab.ASSIGNMENTS -> AssignmentsScreen(
                        viewModel = viewModel,
                        onRequestSignIn = { launchGoogleSignIn() }
                    )
                    AppTab.SCRIPTS -> ScriptsScreen(viewModel = viewModel)
                    AppTab.RECORDINGS -> RecordingsScreen(viewModel = viewModel)
                }
            }
        }
    }

    if (showSettingsDialog) {
        SettingsDialog(
            viewModel = viewModel,
            onRequestSignIn = { launchGoogleSignIn() },
            onDismiss = { showSettingsDialog = false }
        )
    }
}
