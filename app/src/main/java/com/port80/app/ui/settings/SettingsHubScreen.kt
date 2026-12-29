package com.port80.app.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.port80.app.BuildConfig

/**
 * Settings hub — shows a list of settings categories the user can tap into.
 * This acts as a menu for all the different settings screens.
 *
 * Categories:
 * - Streaming Endpoints (manage RTMP profiles)
 * - Video Settings (resolution, fps, bitrate)
 * - Audio Settings (bitrate, sample rate, stereo)
 * - General Settings (ABR, camera, orientation, battery)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsHubScreen(
    onNavigateToVideo: () -> Unit = {},
    onNavigateToAudio: () -> Unit = {},
    onNavigateToGeneral: () -> Unit = {},
    onNavigateToEndpoints: () -> Unit = {},
    onNavigateBack: () -> Unit = {}
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("设置") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "返回"
                        )
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
        ) {
            SettingsCategory(
                icon = Icons.Filled.Call,
                title = "推流端点",
                description = "管理 RTMP 服务器配置和推流密钥",
                onClick = onNavigateToEndpoints
            )
            SettingsCategory(
                icon = Icons.Filled.Create,
                title = "视频",
                description = "分辨率、帧率、码率、关键帧间隔",
                onClick = onNavigateToVideo
            )
            SettingsCategory(
                icon = Icons.Filled.Refresh,
                title = "音频",
                description = "码率、采样率、立体声/单声道",
                onClick = onNavigateToAudio
            )
            SettingsCategory(
                icon = Icons.Filled.Settings,
                title = "通用",
                description = "自适应码率、相机、方向、电量阈值",
                onClick = onNavigateToGeneral
            )

            Spacer(modifier = Modifier.weight(1f))

            Text(
                text = "v${BuildConfig.VERSION_NAME} (${BuildConfig.GIT_COMMIT_SHORT})",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(bottom = 16.dp)
            )
        }
    }
}

@Composable
private fun SettingsCategory(
    icon: ImageVector,
    title: String,
    description: String,
    onClick: () -> Unit
) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = {
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall
            )
        },
        leadingContent = {
            Icon(
                imageVector = icon,
                contentDescription = null
            )
        },
        modifier = Modifier.clickable(onClick = onClick)
    )
}
