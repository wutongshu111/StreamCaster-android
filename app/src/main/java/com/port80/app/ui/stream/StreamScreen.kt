package com.port80.app.ui.stream

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Podcasts
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.app.Activity
import android.view.WindowManager
import androidx.hilt.navigation.compose.hiltViewModel
import com.port80.app.data.model.CameraInfo
import com.port80.app.data.model.EndpointProfile
import com.port80.app.data.model.StopReason
import com.port80.app.data.model.StreamState
import com.port80.app.ui.components.CameraPreview
import com.port80.app.ui.components.CameraPreviewPlaceholder
import com.port80.app.ui.components.MinimalStreamingOverlay
import com.port80.app.ui.components.PermissionHandler
import com.port80.app.ui.components.PreviewPermissionGate
import com.port80.app.ui.components.StreamHud
import com.port80.app.util.OrientationHelper
import kotlinx.coroutines.flow.collectLatest

/**
 * Main streaming screen — the primary UI the user interacts with.
 *
 * Layout (landscape-first design):
 * ┌──────────────────────────────────┐
 * │ [HUD - bitrate, fps, duration]  │
 * │                                  │
 * │       Camera Preview             │ [Start/Stop]
 * │                                  │ [Mute]
 * │                                  │ [Switch Camera]
 * │ [Connection state]              │ [Settings]
 * └──────────────────────────────────┘
 *
 * Controls are at the right edge for easy thumb reach in landscape.
 */
@Composable
fun StreamScreen(
    viewModel: StreamViewModel = hiltViewModel(),
    onNavigateToSettings: () -> Unit = {},
    onNavigateToEndpoints: () -> Unit = {}
) {
    val streamState by viewModel.streamState.collectAsState()
    val streamStats by viewModel.streamStats.collectAsState()
    val lastFailureDetail by viewModel.lastFailureDetail.collectAsState()

    // Keep screen on while streaming (when enabled in settings)
    val keepScreenOn by viewModel.keepScreenOnSetting.collectAsState()
    val activity = LocalContext.current as? Activity

    val isActiveStream = streamState is StreamState.Connecting ||
        streamState is StreamState.Live ||
        streamState is StreamState.Reconnecting

    val isMinimalMode by viewModel.isMinimalMode.collectAsState()
    val endpointProfiles by viewModel.endpointProfiles.collectAsState()
    val selectedProfileId by viewModel.selectedProfileId.collectAsState()
    val activeEndpointName = endpointProfiles.firstOrNull { it.id == selectedProfileId }?.name
        ?: endpointProfiles.firstOrNull()?.name

    // Use Activity window flag so it survives in-app navigation
    DisposableEffect(isActiveStream, keepScreenOn) {
        if (isActiveStream && keepScreenOn) {
            activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // Lock orientation while streaming to prevent rotation-induced preview disruption.
    // Restore user preference when stream ends.
    DisposableEffect(isActiveStream) {
        if (isActiveStream && activity != null) {
            OrientationHelper.lockToCurrentOrientation(activity)
        } else if (!isActiveStream && activity != null) {
            // Restore user's orientation preference
            viewModel.restoreOrientationPreference(activity)
        }
        onDispose {}
    }

    val snackbarHostState = remember { SnackbarHostState() }

    // Show error snackbar when stream stops with an error
    LaunchedEffect(streamState) {
        val state = streamState
        if (state is StreamState.Stopped && state.reason != StopReason.USER_REQUEST) {
            val message = stoppedMessage(state.reason, lastFailureDetail)
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.uiEvents.collectLatest { event ->
            when (event) {
                StreamViewModel.UiEvent.ServiceDied -> {
                    snackbarHostState.showSnackbar("推流服务意外停止")
                }

                StreamViewModel.UiEvent.NoProfilesConfigured -> {
                    snackbarHostState.showSnackbar("尚未配置推流端点")
                }
            }
        }
    }

    // Track whether to show the plain-RTMP warning dialog
    var showRtmpWarning by remember { mutableStateOf(false) }
    var pendingProfileId by remember { mutableStateOf<String?>(null) }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = Color.Black
    ) { contentPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding)
        ) {
            // Camera preview is ALWAYS in the composition tree to keep the
            // SurfaceHolder alive. Removing it would trigger surfaceDestroyed()
            // which stops the RootEncoder camera capture and kills the stream.
            val showMinimal = isMinimalMode && isActiveStream
            PreviewPermissionGate(
                onGranted = {
                    CameraPreview(
                        modifier = if (showMinimal) Modifier.size(1.dp) else Modifier.fillMaxSize(),
                        onSurfaceReady = { openGlView -> viewModel.onSurfaceReady(openGlView) },
                        onSurfaceDestroyed = { viewModel.onSurfaceDestroyed() },
                        onSurfaceSizeChanged = { w, h -> viewModel.onSurfaceSizeChanged(w, h) }
                    )
                },
                onDenied = {
                    if (!showMinimal) {
                        CameraPreviewPlaceholder(
                            message = "预览画面需要相机权限。\n请点击开始以请求权限。"
                        )
                    }
                }
            )

            if (showMinimal) {
                MinimalStreamingOverlay(
                    stats = streamStats,
                    isMuted = (streamState as? StreamState.Live)?.isMuted == true,
                    onStopStream = { viewModel.stopStream() },
                    onToggleMute = { viewModel.toggleMute() },
                    onExitMinimalMode = { viewModel.exitMinimalMode() }
                )
            } else {
                // Layer 2: HUD overlay at the top (only visible when live or reconnecting)
                if (streamState is StreamState.Live || streamState is StreamState.Reconnecting) {
                    StreamHud(
                        stats = streamStats,
                        endpointName = activeEndpointName,
                        reconnectState = streamState as? StreamState.Reconnecting,
                        modifier = Modifier.align(Alignment.TopCenter)
                    )
                }

                // Layer 3: Connection state indicator at bottom-start
                ConnectionStateLabel(
                    state = streamState,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(16.dp)
                )

                // Layer 4: Control buttons on the right edge
                ControlPanel(
                    streamState = streamState,
                    viewModel = viewModel,
                    onSettingsClick = onNavigateToSettings,
                    onMinimalModeClick = { viewModel.toggleMinimalMode() },
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 16.dp)
                )
            }
        }
    }
}

/**
 * Vertical column of control buttons on the right edge of the screen.
 */
@Composable
private fun ControlPanel(
    streamState: StreamState,
    viewModel: StreamViewModel,
    onSettingsClick: () -> Unit,
    onMinimalModeClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isStreaming = streamState is StreamState.Live ||
        streamState is StreamState.Connecting ||
        streamState is StreamState.Reconnecting

    val isPreviewing = streamState is StreamState.Previewing
    val showCameraControls = isStreaming || isPreviewing

    val isMuted = (streamState as? StreamState.Live)?.isMuted == true

    val endpointProfiles by viewModel.endpointProfiles.collectAsState()
    val selectedProfileId by viewModel.selectedProfileId.collectAsState()

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Endpoint quick-switch (shown when not streaming and profiles exist)
        if (!isStreaming && endpointProfiles.isNotEmpty()) {
            EndpointSwitchButton(
                profiles = endpointProfiles,
                selectedProfileId = selectedProfileId,
                onSelect = { profileId -> viewModel.selectEndpoint(profileId) }
            )
        }

        // Start/Stop button — large FAB
        // When previewing: requests RECORD_AUDIO + POST_NOTIFICATIONS to go live
        // When idle: requests all permissions
        PermissionHandler(
            onResult = { result ->
                if (result.canStreamVideoAndAudio) {
                    if (isStreaming) {
                        viewModel.stopStream()
                    } else {
                        viewModel.startStreamWithDefaultProfile()
                    }
                }
            }
        ) { requestPermissions ->
            FloatingActionButton(
                onClick = {
                    if (isStreaming) {
                        viewModel.stopStream()
                    } else {
                        requestPermissions()
                    }
                },
                containerColor = if (isStreaming) {
                    MaterialTheme.colorScheme.error
                } else if (isPreviewing) {
                    Color(0xFF4CAF50) // Green for "Go Live"
                } else {
                    MaterialTheme.colorScheme.primary
                },
                modifier = Modifier.size(64.dp),
                shape = CircleShape
            ) {
                Icon(
                    imageVector = if (isStreaming) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                    contentDescription = when {
                        isStreaming -> "停止推流"
                        isPreviewing -> "开始直播"
                        else -> "开始推流"
                    },
                    modifier = Modifier.size(28.dp)
                )
            }
        }

        // Mute/Unmute button (only shown when streaming)
        if (isStreaming) {
            ControlButton(
                icon = if (isMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                contentDescription = if (isMuted) "取消静音" else "静音",
                onClick = { viewModel.toggleMute() }
            )
        }

        // Switch camera button (shown when streaming OR previewing)
        if (showCameraControls) {
            CameraSwitchButton(
                hasMultipleRearCameras = viewModel.hasMultipleRearCameras,
                availableCameras = viewModel.availableCameras,
                onCycle = { viewModel.switchCamera() },
                onSelectCamera = { cameraId -> viewModel.switchCamera(cameraId) }
            )
        }

        // Minimal mode button (only shown when streaming)
        if (isStreaming) {
            ControlButton(
                icon = Icons.Filled.DarkMode,
                contentDescription = "极简模式",
                onClick = onMinimalModeClick
            )
        }

        // Settings button (shown when idle, stopped, or previewing)
        if (!isStreaming) {
            ControlButton(
                icon = Icons.Filled.Settings,
                contentDescription = "设置",
                onClick = onSettingsClick
            )
        }
    }
}

/**
 * Small FAB used for secondary controls (mute, switch camera, settings).
 */
@Composable
private fun ControlButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    SmallFloatingActionButton(
        onClick = onClick,
        containerColor = Color.Black.copy(alpha = 0.6f),
        contentColor = Color.White,
        shape = CircleShape
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription
        )
    }
}

/**
 * Camera switch button with multi-camera support.
 *
 * - **Short tap:** cycles to the next camera (existing front/back behavior,
 *   extended to cycle through multiple rear cameras).
 * - **Long press:** opens a dropdown picker showing all available cameras
 *   (only on devices with >1 rear camera).
 * - **Single rear camera devices:** behaves identically to the original button.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CameraSwitchButton(
    hasMultipleRearCameras: Boolean,
    availableCameras: List<CameraInfo>,
    onCycle: () -> Unit,
    onSelectCamera: (String) -> Unit
) {
    var showPicker by remember { mutableStateOf(false) }

    Box {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(40.dp)
                .background(
                    color = Color.Black.copy(alpha = 0.6f),
                    shape = CircleShape
                )
                .clip(CircleShape)
                .combinedClickable(
                    onClick = onCycle,
                    onLongClick = if (hasMultipleRearCameras) {
                        { showPicker = true }
                    } else {
                        null
                    }
                )
        ) {
            Icon(
                imageVector = Icons.Filled.Cameraswitch,
                contentDescription = "切换相机",
                tint = Color.White,
                modifier = Modifier.size(24.dp)
            )
        }

        // Camera picker dropdown — shown on long press for multi-camera devices
        if (showPicker) {
            DropdownMenu(
                expanded = true,
                onDismissRequest = { showPicker = false }
            ) {
                availableCameras.forEach { cam ->
                    DropdownMenuItem(
                        text = { Text(cam.label) },
                        onClick = {
                            onSelectCamera(cam.id)
                            showPicker = false
                        }
                    )
                }
            }
        }
    }
}

/**
 * Endpoint quick-switch button.
 *
 * - **Tap:** opens a dropdown showing all configured streaming endpoints.
 * - Selected profile is indicated with a checkmark.
 * - Shows the active profile name below the button.
 */
@Composable
private fun EndpointSwitchButton(
    profiles: List<EndpointProfile>,
    selectedProfileId: String?,
    onSelect: (String) -> Unit
) {
    var showPicker by remember { mutableStateOf(false) }
    val selectedName = profiles.firstOrNull { it.id == selectedProfileId }?.name
        ?: profiles.firstOrNull()?.name ?: ""

    Column(
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .background(
                        color = Color.Black.copy(alpha = 0.6f),
                        shape = CircleShape
                    )
                    .clip(CircleShape)
                    .clickable { showPicker = true }
            ) {
                Icon(
                    imageVector = Icons.Filled.Podcasts,
                    contentDescription = "选择推流端点",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }

            if (showPicker) {
                DropdownMenu(
                    expanded = true,
                    onDismissRequest = { showPicker = false }
                ) {
                    profiles.forEach { profile ->
                        DropdownMenuItem(
                            text = { Text(profile.name) },
                            onClick = {
                                onSelect(profile.id)
                                showPicker = false
                            },
                            leadingIcon = if (profile.id == selectedProfileId) {
                                {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = "已选择",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            } else {
                                null
                            }
                        )
                    }
                }
            }
        }

        // Active profile name label
        if (selectedName.isNotEmpty()) {
            Text(
                text = selectedName,
                color = Color.White.copy(alpha = 0.8f),
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .width(64.dp)
            )
        }
    }
}

/**
 * Connection state label shown at the bottom-left of the screen.
 */
@Composable
private fun ConnectionStateLabel(
    state: StreamState,
    modifier: Modifier = Modifier
) {
    val (text, color) = when (state) {
        is StreamState.Idle -> "" to Color.Transparent
        is StreamState.Previewing -> "预览" to Color.White
        is StreamState.Connecting -> "正在连接…" to Color.Yellow
        is StreamState.Live -> "● 直播中" to Color.Red
        is StreamState.Reconnecting -> "正在重新连接 ${state.attempt + 1}/${state.maxAttempts}" to Color(0xFFFF8800)
        is StreamState.Stopping -> "正在停止…" to Color.Yellow
        is StreamState.Stopped -> stoppedLabel(state.reason)
    }

    if (text.isNotEmpty()) {
        Text(
            text = text,
            color = color,
            fontSize = 14.sp,
            modifier = modifier
                .background(Color.Black.copy(alpha = 0.6f), MaterialTheme.shapes.small)
                .padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

private fun stoppedLabel(reason: StopReason): Pair<String, Color> = when (reason) {
    StopReason.USER_REQUEST -> "已停止" to Color.White
    StopReason.ERROR_PROFILE -> "配置不存在" to Color.Red
    StopReason.ERROR_AUTH -> "认证失败" to Color.Red
    StopReason.ERROR_ENCODER -> "编码器错误" to Color.Red
    StopReason.ERROR_CAMERA -> "相机错误" to Color.Red
    StopReason.ERROR_AUDIO -> "音频错误" to Color.Red
    StopReason.THERMAL_CRITICAL -> "设备过热" to Color.Red
    StopReason.BATTERY_CRITICAL -> "电量过低" to Color.Red
}

private fun stoppedMessage(reason: StopReason, detail: String?): String {
    val base = when (reason) {
        StopReason.ERROR_PROFILE ->
            "未找到推流端点配置。请在“设置 > 推流端点”中进行配置。"

        StopReason.ERROR_AUTH ->
            "服务器拒绝了认证，请检查推流密钥、用户名和密码。"

        StopReason.ERROR_CAMERA ->
            "准备推流时发生相机错误，请检查相机权限并关闭占用相机的其他应用。"

        StopReason.ERROR_AUDIO ->
            "准备推流时发生麦克风或音频错误，请检查麦克风权限并关闭占用麦克风的其他应用。"

        StopReason.ERROR_ENCODER ->
            "无法连接推流端点，请检查地址、网络和接收服务器状态。"

        StopReason.THERMAL_CRITICAL ->
            "推流已停止：设备过热，请让设备冷却后再试。"

        StopReason.BATTERY_CRITICAL ->
            "推流已停止：电量过低，请充电后再试。"

        StopReason.USER_REQUEST -> "推流已停止"
    }

    return if (detail.isNullOrBlank()) base else "$base\n$detail"
}

