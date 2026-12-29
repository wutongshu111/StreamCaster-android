package com.port80.app.ui.components

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/**
 * Shows a dialog guiding the user to disable battery optimization for StreamCaster.
 * Aggressive battery management by Samsung, Xiaomi, Huawei, etc. can kill our
 * foreground service and stop the stream.
 *
 * The dialog explains WHY this is needed and provides a button to open system settings.
 */
@Composable
fun BatteryOptimizationGuide(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val isOptimized = remember { isAppBatteryOptimized(context) }

    if (isOptimized) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("电池优化") },
            text = { Text(getBatteryGuideText()) },
            confirmButton = {
                TextButton(onClick = {
                    openBatterySettings(context)
                    onDismiss()
                }) { Text("打开设置") }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) { Text("稍后") }
            }
        )
    }
}

/** Check if the app is subject to battery optimization. */
fun isAppBatteryOptimized(context: Context): Boolean {
    val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    return !pm.isIgnoringBatteryOptimizations(context.packageName)
}

/** Open the battery optimization settings for this app. */
fun openBatterySettings(context: Context) {
    try {
        val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    } catch (_: Exception) {
        // Fallback to general battery settings
        val intent = Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }
}

/** Get OEM-specific guidance text. */
fun getBatteryGuideText(): String {
    val manufacturer = Build.MANUFACTURER.lowercase()
    return when {
        manufacturer.contains("samsung") ->
            "三星设备可能会结束后台应用。" +
                "请前往“设置 → 应用 → 直播推流器 → 电池 → 不受限制”，" +
                "以避免推流中断。"
        manufacturer.contains("xiaomi") || manufacturer.contains("redmi") ->
            "小米/红米设备可能会强制结束后台应用。" +
                "请前往“设置 → 应用 → 直播推流器 → 自启动”和" +
                "“省电策略 → 无限制”。"
        manufacturer.contains("huawei") || manufacturer.contains("honor") ->
            "华为/荣耀设备可能会停止后台推流。" +
                "请前往“设置 → 应用 → 直播推流器 → 电池 → 不受管理”。"
        manufacturer.contains("oppo") || manufacturer.contains("realme") ||
            manufacturer.contains("oneplus") ->
            "请前往“设置 → 电池 → 应用耗电管理 → 直播推流器”，" +
                "选择“不优化”。"
        else ->
            "为避免设备在后台停止推流，请在系统设置中关闭直播推流器的电池优化。"
    }
}
