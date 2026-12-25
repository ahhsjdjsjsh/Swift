package com.example.ui

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.BuildConfig
import com.example.ai.SpeedMode
import com.example.ui.components.InputCommandDock
import com.example.ui.components.ListeningOverlayCard
import com.example.ui.components.QaExchangeCard
import com.example.voice.VoiceState
import kotlinx.coroutines.launch

@Composable
fun SwiftAskScreen(
    viewModel: SwiftAskViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val copiedMessage = stringResource(R.string.copied_snackbar)
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    var settingsOpen by remember { mutableStateOf(false) }
    var exchangeToDelete by remember { mutableStateOf<String?>(null) }
    var conversationToDelete by remember { mutableStateOf<String?>(null) }
    var confirmDeleteActive by remember { mutableStateOf(false) }
    var phoneDebugToken by remember { mutableStateOf("") }
    var debugTokenMessage by remember { mutableStateOf("Tap Find token to read the Firebase debug-provider log.") }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onMicPermissionResult(granted)
    }

    val handleMicTap: () -> Unit = {
        keyboardController?.hide()
        if (uiState.voiceState is VoiceState.Listening) {
            viewModel.stopVoiceAndAsk()
        } else {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                viewModel.startVoiceCapture()
            } else {
                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    // Keep latest answer scrolled into view while streaming
    val latestTextLength = uiState.exchanges.lastOrNull()?.answerText?.length ?: 0
    LaunchedEffect(uiState.exchanges.size, latestTextLength) {
        if (uiState.exchanges.isNotEmpty()) {
            listState.animateScrollToItem(uiState.exchanges.lastIndex)
        }
    }

    val bgColor = MaterialTheme.colorScheme.background
    val primaryGlow = MaterialTheme.colorScheme.primary
    val secondaryGlow = MaterialTheme.colorScheme.secondary

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet {
                Text("SwiftAsk", style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp))
                NavigationDrawerItem(
                    label = { Text("New chat") }, selected = false,
                    icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    onClick = { viewModel.newConversation(); scope.launch { drawerState.close() } },
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
                NavigationDrawerItem(
                    label = { Text("Police Department") }, selected = uiState.activeTopicId == "police_department",
                    icon = { Icon(Icons.Filled.Chat, contentDescription = null) },
                    onClick = { viewModel.openPoliceDepartment(); scope.launch { drawerState.close() } },
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
                NavigationDrawerItem(
                    label = { Text("Hospital") }, selected = uiState.activeTopicId == "hospital",
                    icon = { Icon(Icons.Filled.Chat, contentDescription = null) },
                    onClick = { viewModel.openHospital(); scope.launch { drawerState.close() } },
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
                NavigationDrawerItem(
                    label = { Text("News Network") }, selected = uiState.activeTopicId == "news_network",
                    icon = { Icon(Icons.Filled.Chat, contentDescription = null) },
                    onClick = { viewModel.openNewsNetwork(); scope.launch { drawerState.close() } },
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
                NavigationDrawerItem(
                    label = { Text("Government") }, selected = uiState.activeTopicId == "government",
                    icon = { Icon(Icons.Filled.Chat, contentDescription = null) },
                    onClick = { viewModel.openGovernment(); scope.launch { drawerState.close() } },
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
                NavigationDrawerItem(
                    label = { Text("SIS") }, selected = uiState.activeTopicId == "sis",
                    icon = { Icon(Icons.Filled.Chat, contentDescription = null) },
                    onClick = { viewModel.openSIS(); scope.launch { drawerState.close() } },
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
                NavigationDrawerItem(
                    label = { Text("Military Unit") }, selected = uiState.activeTopicId == "military_unit",
                    icon = { Icon(Icons.Filled.Chat, contentDescription = null) },
                    onClick = { viewModel.openMilitaryUnit(); scope.launch { drawerState.close() } },
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
                NavigationDrawerItem(
                    label = { Text("Admin") }, selected = uiState.activeTopicId == "admin",
                    icon = { Icon(Icons.Filled.Chat, contentDescription = null) },
                    onClick = { viewModel.openAdmin(); scope.launch { drawerState.close() } },
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
                Text("Recent", style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
                if (uiState.savedConversations.isEmpty()) {
                    Text("Your chats will appear here", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
                } else {
                    uiState.savedConversations.forEach { conversation ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(end = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            NavigationDrawerItem(
                                label = { Text(conversation.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                selected = false,
                                icon = { Icon(Icons.Filled.Chat, contentDescription = null) },
                                onClick = { viewModel.openConversation(conversation.id); scope.launch { drawerState.close() } },
                                modifier = Modifier.weight(1f).padding(start = 12.dp)
                            )
                            IconButton(onClick = { conversationToDelete = conversation.id }) {
                                Icon(Icons.Filled.Close, contentDescription = "Delete conversation")
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                HorizontalDivider()
                NavigationDrawerItem(
                    label = { Text("Settings") }, selected = false,
                    icon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                    onClick = { settingsOpen = true; scope.launch { drawerState.close() } },
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
    ) {
    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(color = bgColor)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(primaryGlow.copy(alpha = 0.10f), Color.Transparent),
                        center = Offset(size.width * 0.85f, size.height * 0.08f),
                        radius = size.width * 0.85f
                    ),
                    radius = size.width * 0.85f,
                    center = Offset(size.width * 0.85f, size.height * 0.08f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(secondaryGlow.copy(alpha = 0.06f), Color.Transparent),
                        center = Offset(size.width * 0.1f, size.height * 0.78f),
                        radius = size.width * 0.7f
                    ),
                    radius = size.width * 0.7f,
                    center = Offset(size.width * 0.1f, size.height * 0.78f)
                )
            },
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            SwiftAskTopBar(
                speedMode = uiState.speedMode,
                autoSpeakEnabled = uiState.autoSpeakEnabled,
                averageSeconds = uiState.averageResponseSeconds,
                hasExchanges = uiState.exchanges.isNotEmpty(),
                isGenerating = uiState.isGenerating,
                onStopGeneration = viewModel::stopGeneration,
                onToggleSpeedMode = viewModel::toggleSpeedMode,
                onToggleAutoSpeak = viewModel::toggleAutoSpeak,
                onClearSession = { confirmDeleteActive = true },
                onOpenHistory = { scope.launch { drawerState.open() } },
                onNewConversation = viewModel::newConversation
            )
        },
        bottomBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
                ListeningOverlayCard(
                    voiceState = uiState.voiceState,
                    onStopAndAsk = viewModel::stopVoiceAndAsk,
                    onCancel = viewModel::cancelVoiceCapture
                )
                InputCommandDock(
                    draftText = uiState.draftText,
                    isListening = uiState.voiceState is VoiceState.Listening,
                    isSpeechAvailable = uiState.isSpeechAvailable,
                    onDraftTextChanged = viewModel::onDraftTextChanged,
                    onSendTyped = {
                        keyboardController?.hide()
                        viewModel.submitTypedQuestion()
                    },
                    onMicClick = handleMicTap
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
            ) {
                // Status / Permission / Voice Error Banner
                StatusBannerSection(
                    voiceState = uiState.voiceState,
                    micPermissionDenied = uiState.micPermissionDenied,
                    isSpeechAvailable = uiState.isSpeechAvailable,
                    onRequestPermission = {
                        audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    },
                    onDismiss = viewModel::dismissVoiceError
                )

                if (uiState.exchanges.isEmpty()) {
                    WelcomeSonicStage(
                        onQuickPromptSelected = { prompt ->
                            keyboardController?.hide()
                            viewModel.submitQuickPrompt(prompt)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    )
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .testTag("qa_exchange_list"),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 12.dp,
                            bottom = 24.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        items(
                            items = uiState.exchanges,
                            key = { it.id }
                        ) { exchange ->
                            QaExchangeCard(
                                exchange = exchange,
                                isSpeaking = uiState.speakingItemId == exchange.id,
                                onToggleSpeak = { viewModel.toggleSpeakExchange(exchange) },
                                onCopyAnswer = {
                                    copyToClipboard(context, exchange.answerText)
                                    scope.launch {
                                        snackbarHostState.showSnackbar(copiedMessage)
                                    }
                                },
                                onRetry = { viewModel.retryExchange(exchange) },
                                onDelete = { exchangeToDelete = exchange.id }
                            )
                        }
                    }
                }
            }
        }
    }
    }
    if (exchangeToDelete != null) {
        AlertDialog(
            onDismissRequest = { exchangeToDelete = null },
            title = { Text("Delete message?") },
            text = { Text("This will delete your question and the AI reply paired with it. The deleted messages will also be removed from this conversation's saved AI context.") },
            confirmButton = {
                TextButton(onClick = {
                    exchangeToDelete?.let(viewModel::deleteExchange)
                    exchangeToDelete = null
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { exchangeToDelete = null }) { Text("Cancel") } }
        )
    }
    if (conversationToDelete != null) {
        AlertDialog(
            onDismissRequest = { conversationToDelete = null },
            title = { Text("Delete conversation?") },
            text = { Text("This conversation and all its messages will be permanently deleted from this device.") },
            confirmButton = {
                TextButton(onClick = {
                    conversationToDelete?.let(viewModel::deleteConversation)
                    conversationToDelete = null
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { conversationToDelete = null }) { Text("Cancel") } }
        )
    }
    if (confirmDeleteActive) {
        AlertDialog(
            onDismissRequest = { confirmDeleteActive = false },
            title = { Text("Delete conversation?") },
            text = { Text("All messages in the current conversation will be deleted.") },
            confirmButton = {
                TextButton(onClick = { viewModel.clearSession(); confirmDeleteActive = false }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDeleteActive = false }) { Text("Cancel") } }
        )
    }
    if (settingsOpen) {
        AlertDialog(
            onDismissRequest = { settingsOpen = false },
            title = { Text("Settings") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Response mode: " + uiState.speedMode)
                    TextButton(onClick = viewModel::toggleSpeedMode) { Text("Change response mode") }
                    Text("Voice answers: " + if (uiState.autoSpeakEnabled) "On" else "Off")
                    TextButton(onClick = viewModel::toggleAutoSpeak) { Text("Toggle voice answers") }
                    Text("Your conversation history is saved on this device.")
                    if (BuildConfig.DEBUG) {
                        HorizontalDivider()
                        Text("Phone Debug Token", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Find the Firebase App Check debug secret generated on this phone. Register it in Firebase Console > App Check > Manage debug tokens.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = phoneDebugToken,
                            onValueChange = { phoneDebugToken = it },
                            modifier = Modifier.fillMaxWidth().testTag("phone_debug_token_field"),
                            label = { Text("Firebase debug token") },
                            placeholder = { Text("Token will appear here") },
                            singleLine = true,
                            readOnly = true
                        )
                        Text(debugTokenMessage, style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = {
                                val output = runCatching {
                                    val process = ProcessBuilder(
                                        "logcat", "-d", "-t", "500", "-s", "DebugAppCheckProvider:D"
                                    ).redirectErrorStream(true).start()
                                    val logs = process.inputStream.bufferedReader().use { it.readText() }
                                    process.waitFor()
                                    logs
                                }.getOrElse { "" }
                                val found = Regex("(?i)(?:debug secret|debug token)[^\\n]*?([0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12})")
                                    .find(output)?.groupValues?.get(1)
                                if (found != null) {
                                    phoneDebugToken = found
                                    debugTokenMessage = "Token found on this phone."
                                } else {
                                    debugTokenMessage = "Token not found in readable logs. This Android version may block app access to Logcat; use Android Studio Logcat or paste a token created in Firebase Console."
                                }
                            }, modifier = Modifier.weight(1f)) { Text("Find token") }
                            Button(
                                onClick = {
                                    if (phoneDebugToken.isNotBlank()) {
                                        copyToClipboard(context, phoneDebugToken)
                                        debugTokenMessage = "Debug token copied."
                                    }
                                },
                                enabled = phoneDebugToken.isNotBlank(),
                                modifier = Modifier.weight(1f)
                            ) { Text("Copy token") }
                        }
                    } else {
                        Text("Phone Debug Token is available only in debug builds.",
                            style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { settingsOpen = false }) { Text("Done") } }
        )
    }
}

@Composable
private fun SwiftAskTopBar(
    speedMode: SpeedMode,
    autoSpeakEnabled: Boolean,
    averageSeconds: Float?,
    hasExchanges: Boolean,
    isGenerating: Boolean,
    onStopGeneration: () -> Unit,
    onToggleSpeedMode: () -> Unit,
    onToggleAutoSpeak: () -> Unit,
    onClearSession: () -> Unit,
    onOpenHistory: () -> Unit,
    onNewConversation: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Brand Wordmark + Average Speed Pill
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                        RoundedCornerShape(12.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.GraphicEq,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }

            Column {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = if (averageSeconds != null) {
                        stringResource(R.string.avg_speed_label, averageSeconds)
                    } else {
                        stringResource(R.string.timer_target_label)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        // Right Action Cluster
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            IconButton(onClick = onOpenHistory, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Filled.Menu, contentDescription = "Open navigation menu")
            }
            IconButton(onClick = onNewConversation, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Filled.Add, contentDescription = "New conversation")
            }
            if (isGenerating) {
                IconButton(
                    onClick = onStopGeneration,
                    modifier = Modifier.size(40.dp).testTag("stop_generation_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.StopCircle,
                        contentDescription = "Stop generating answer",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
            val isTurbo = speedMode == SpeedMode.TURBO_3S
            Surface(
                onClick = onToggleSpeedMode,
                shape = RoundedCornerShape(50),
                color = if (isTurbo) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.tertiaryContainer
                },
                modifier = Modifier
                    .height(40.dp)
                    .border(
                        width = 1.dp,
                        color = if (isTurbo) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                        } else {
                            MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f)
                        },
                        shape = RoundedCornerShape(50)
                    )
                    .testTag("speed_mode_toggle")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (isTurbo) Icons.Filled.Bolt else Icons.Filled.AutoAwesome,
                        contentDescription = stringResource(R.string.mode_switch_cd),
                        tint = if (isTurbo) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.tertiary
                        },
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(
                            if (isTurbo) R.string.mode_turbo_label else R.string.mode_deep_label
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isTurbo) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onTertiaryContainer
                        }
                    )
                }
            }

            IconButton(
                onClick = onToggleAutoSpeak,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("auto_speak_toggle")
            ) {
                Icon(
                    imageVector = if (autoSpeakEnabled) {
                        Icons.AutoMirrored.Filled.VolumeUp
                    } else {
                        Icons.AutoMirrored.Filled.VolumeOff
                    },
                    contentDescription = stringResource(
                        if (autoSpeakEnabled) R.string.auto_speak_on_cd else R.string.auto_speak_off_cd
                    ),
                    tint = if (autoSpeakEnabled) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }

            if (hasExchanges) {
                IconButton(
                    onClick = onClearSession,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("clear_session_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteSweep,
                        contentDescription = stringResource(R.string.clear_session_cd),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusBannerSection(
    voiceState: VoiceState,
    micPermissionDenied: Boolean,
    isSpeechAvailable: Boolean,
    onRequestPermission: () -> Unit,
    onDismiss: () -> Unit
) {
    val bannerText = when {
        micPermissionDenied -> stringResource(R.string.permission_denied_notice)
        !isSpeechAvailable -> stringResource(R.string.speech_unavailable_notice)
        voiceState is VoiceState.Error -> voiceState.message
        else -> null
    }

    if (bannerText != null) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .border(
                    1.dp,
                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f),
                    MaterialTheme.shapes.small
                ),
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.MicOff,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = bannerText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.weight(1f)
                )
                if (micPermissionDenied) {
                    TextButton(
                        onClick = onRequestPermission,
                        modifier = Modifier.testTag("allow_mic_button")
                    ) {
                        Text(
                            text = stringResource(R.string.permission_grant_action),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                } else if (voiceState is VoiceState.Error) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.cancel_action),
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WelcomeSonicStage(
    onQuickPromptSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val quickPrompts = listOf(
        stringResource(R.string.quick_prompt_1),
        stringResource(R.string.quick_prompt_2),
        stringResource(R.string.quick_prompt_3),
        stringResource(R.string.quick_prompt_4)
    )

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            // Hero Acoustic Art Banner with seamless dark gradient mask
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
                    .clip(MaterialTheme.shapes.large)
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant,
                        MaterialTheme.shapes.large
                    )
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_sonic_stage_1797335330147),
                    contentDescription = stringResource(R.string.hero_art_cd),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    MaterialTheme.colorScheme.background.copy(alpha = 0.82f)
                                )
                            )
                        )
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                    Text(
                        text = stringResource(R.string.timer_target_label).uppercase(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.tagline_headline),
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = stringResource(R.string.tagline_subhead),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            Text(
                text = stringResource(R.string.quick_prompts_heading).uppercase(),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp)
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                quickPrompts.chunked(2).forEachIndexed { rowIndex, rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowItems.forEachIndexed { colIndex, prompt ->
                            val promptIndex = rowIndex * 2 + colIndex
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(MaterialTheme.shapes.medium)
                                    .border(
                                        1.dp,
                                        MaterialTheme.colorScheme.outlineVariant,
                                        MaterialTheme.shapes.medium
                                    )
                                    .clickable { onQuickPromptSelected(prompt) }
                                    .testTag("quick_prompt_$promptIndex"),
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surface,
                                tonalElevation = 2.dp
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Bolt,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier
                                            .padding(top = 2.dp)
                                            .size(16.dp)
                                    )
                                    Text(
                                        text = prompt,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun copyToClipboard(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText("SwiftAsk Answer", text))
}
