package com.port80.app.ui.settings

import android.content.pm.ActivityInfo
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.port80.app.data.model.CameraInfo
import com.port80.app.data.model.StabilizationMode
import kotlin.math.roundToInt

/**
 * Settings screen for general app configuration.
 *
 * Includes adaptive bitrate toggle, default camera, orientation,
 * battery thresholds, and local recording. This is the "everything
 * else" screen for settings that aren't video or audio encoding.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GeneralSettingsScreen(
    viewModel: SettingsViewModel = hiltViewModel(),
    onNavigateBack: () -> Unit = {}
) {
    val abrEnabled by viewModel.abrEnabled.collectAsState()
    val defaultCameraId by viewModel.defaultCameraId.collectAsState()
    val orientationLocked by viewModel.orientationLocked.collectAsState()
    val preferredOrientation by viewModel.preferredOrientation.collectAsState()
    val lowBattery by viewModel.lowBatteryThreshold.collectAsState()
    val criticalBattery by viewModel.criticalBatteryThreshold.collectAsState()
    val recordingEnabled by viewModel.localRecordingEnabled.collectAsState()
    val keepScreenOn by viewModel.keepScreenOn.collectAsState()
    val stabilizationMode by viewModel.stabilizationMode.collectAsState()

    val hasFront = viewModel.hasFrontCamera
    val hasBack = viewModel.hasBackCamera
    val availableCameras = viewModel.availableCameras

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("通用设置") },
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
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            // ── Streaming ───────────────────────────────────────────

            SectionHeader("推流")

            ToggleItem(
                title = "自适应码率",
                description = "根据网络状况自动调整码率",
                checked = abrEnabled,
                onCheckedChange = { viewModel.setAbrEnabled(it) }
            )

            ToggleItem(
                title = "保持屏幕常亮",
                description = "推流时防止屏幕关闭或变暗",
                checked = keepScreenOn,
                onCheckedChange = { viewModel.setKeepScreenOn(it) }
            )

            // ── Camera ──────────────────────────────────────────────

            SectionHeader("相机")

            CameraPicker(
                selectedId = defaultCameraId,
                availableCameras = availableCameras,
                onSelected = { viewModel.setDefaultCameraId(it) }
            )

            StabilizationPicker(
                selectedMode = stabilizationMode,
                supportedModes = viewModel.getSupportedStabilizationModes(defaultCameraId),
                onSelected = { viewModel.setStabilizationMode(it) }
            )

            // ── Orientation ─────────────────────────────────────────

            SectionHeader("屏幕方向")

            OrientationPicker(
                selected = preferredOrientation,
                onSelected = { orientation ->
                    viewModel.setPreferredOrientation(orientation)
                    // Derive lock state: anything other than Auto means locked
                    viewModel.setOrientationLocked(
                        orientation != ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                    )
                }
            )

            // ── Battery ─────────────────────────────────────────────

            SectionHeader("电量")

            BatteryThresholdSlider(
                label = "低电量警告",
                description = "电量低于此水平时显示警告",
                currentPercent = lowBattery,
                minPercent = 3,
                maxPercent = 30,
                onChanged = { viewModel.setLowBatteryThreshold(it) }
            )

            BatteryThresholdSlider(
                label = "临界电量停止",
                description = "电量低于此水平时自动停止推流",
                currentPercent = criticalBattery,
                minPercent = 1,
                maxPercent = 15,
                onChanged = { viewModel.setCriticalBatteryThreshold(it) }
            )

            // ── Recording ───────────────────────────────────────────

            SectionHeader("录像")

            ToggleItem(
                title = "本地录像",
                description = "在设备存储中保存推流录像副本",
                checked = recordingEnabled,
                onCheckedChange = { viewModel.setLocalRecordingEnabled(it) }
            )
        }
    }
}

// ── Private composables ─────────────────────────────────────────────

/**
 * A standard toggle row using Material3 [ListItem].
 *
 * [ListItem] is a pre-built layout that handles headline text,
 * supporting text, and trailing content with correct padding and
 * typography. We reuse it for every boolean setting.
 */
@Composable
private fun ToggleItem(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(description) },
        trailingContent = {
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    )
}

/** Dropdown for selecting the default camera from all available cameras. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CameraPicker(
    selectedId: String,
    availableCameras: List<CameraInfo>,
    onSelected: (String) -> Unit
) {
    val options = availableCameras.map { cam ->
        cam.id to cam.label
    }

    // If only one camera exists, show it as a non-interactive label.
    if (options.size <= 1) {
        ListItem(
            headlineContent = { Text("默认相机") },
            supportingContent = {
                Text(options.firstOrNull()?.second ?: "没有可用相机")
            }
        )
        return
    }

    var expanded by remember { mutableStateOf(false) }
    val selectedLabel = options.firstOrNull { it.first == selectedId }?.second
        ?: options.firstOrNull()?.second ?: "后置"

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it }
    ) {
        OutlinedTextField(
            value = selectedLabel,
            onValueChange = {},
            readOnly = true,
            label = { Text("默认相机") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth()
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            options.forEach { (id, label) ->
                DropdownMenuItem(
                    text = { Text(label) },
                    onClick = {
                        onSelected(id)
                        expanded = false
                    }
                )
            }
        }
    }
}

/** Dropdown for selecting the preferred screen orientation. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OrientationPicker(
    selected: Int,
    onSelected: (Int) -> Unit
) {
    val options = listOf(
        ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED to "自动（自由旋转）",
        ActivityInfo.SCREEN_ORIENTATION_PORTRAIT to "竖屏（锁定）",
        ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE to "横屏（锁定）"
    )

    var expanded by remember { mutableStateOf(false) }
    val selectedLabel = options.firstOrNull { it.first == selected }?.second ?: "自动（自由旋转）"

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it }
    ) {
        OutlinedTextField(
            value = selectedLabel,
            onValueChange = {},
            readOnly = true,
            label = { Text("首选方向") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth()
                .padding(top = 8.dp)
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            options.forEach { (value, label) ->
                DropdownMenuItem(
                    text = { Text(label) },
                    onClick = {
                        onSelected(value)
                        expanded = false
                    }
                )
            }
        }
    }
}

/**
 * A slider for battery percentage thresholds with a label.
 *
 * The [Slider] emits continuous float values. We round to the nearest
 * integer and clamp to the allowed range before saving.
 */
@Composable
private fun BatteryThresholdSlider(
    label: String,
    description: String,
    currentPercent: Int,
    minPercent: Int,
    maxPercent: Int,
    onChanged: (Int) -> Unit
) {
    ListItem(
        headlineContent = { Text(label) },
        supportingContent = { Text(description) }
    )
    Text(
        text = "$currentPercent%",
        style = MaterialTheme.typography.bodyLarge,
        modifier = Modifier.padding(start = 16.dp)
    )
    Slider(
        value = currentPercent.toFloat(),
        onValueChange = { onChanged(it.roundToInt().coerceIn(minPercent, maxPercent)) },
        valueRange = minPercent.toFloat()..maxPercent.toFloat(),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    )
    SliderLabels(
        left = "$minPercent%",
        right = "$maxPercent%"
    )
}

/** Dropdown picker for image stabilization mode. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StabilizationPicker(
    selectedMode: StabilizationMode,
    supportedModes: Set<StabilizationMode>,
    onSelected: (StabilizationMode) -> Unit
) {
    // Always include OFF; filter others by device support
    val options = listOf(
        StabilizationMode.OFF to "关闭",
        StabilizationMode.EIS to "电子防抖（EIS）",
        StabilizationMode.OIS to "光学防抖（OIS）"
    ).filter { it.first in supportedModes }

    // If only OFF is supported, show a non-interactive label
    if (options.size <= 1) {
        ListItem(
            headlineContent = { Text("画面防抖") },
            supportingContent = { Text("当前相机不支持防抖") }
        )
        return
    }

    var expanded by remember { mutableStateOf(false) }
    val selectedLabel = options.firstOrNull { it.first == selectedMode }?.second ?: "关闭"

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it }
    ) {
        OutlinedTextField(
            value = selectedLabel,
            onValueChange = {},
            readOnly = true,
            label = { Text("画面防抖") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth()
                .padding(top = 8.dp)
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            options.forEach { (mode, label) ->
                DropdownMenuItem(
                    text = { Text(label) },
                    onClick = {
                        onSelected(mode)
                        expanded = false
                    }
                )
            }
        }
    }
    Text(
        text = "EIS 使用数字处理；OIS 使用光学镜头移动获得更平稳的画面",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 16.dp, top = 4.dp, end = 16.dp)
    )
}
