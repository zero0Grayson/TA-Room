package com.aistudio.occollection.shimeji

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.aistudio.occollection.core.jelly.JellyButton
import com.aistudio.occollection.core.jelly.JellyPalette
import com.aistudio.occollection.core.model.CustomShimejiIdleAction
import com.aistudio.occollection.core.model.OcOutfitConfig
import com.aistudio.occollection.core.model.ShimejiSettings
import com.aistudio.occollection.core.model.SingingPetSettings

fun hasDesktopOverlayPermission(context: Context): Boolean = Settings.canDrawOverlays(context)

fun hasNotificationPermission(context: Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED

fun hasRecordAudioPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED

data class DesktopOverlayController(
    val hasOverlayPermission: Boolean,
    val hasAudioSpectrumPermission: Boolean,
    val requestEnableDesktopPet: () -> Unit,
    val requestEnableSingingPet: () -> Unit,
    val requestAudioSpectrumPermission: () -> Unit,
    val syncDesktopPet: (ShimejiSettings, Boolean) -> Unit,
    val syncSingingPet: (SingingPetSettings, String, OcOutfitConfig) -> Unit,
    val stopDesktopPet: () -> Unit,
)

@Composable
fun rememberDesktopOverlayController(
    settings: ShimejiSettings,
    singingSettings: SingingPetSettings,
    activeOcId: String,
    outfit: OcOutfitConfig,
    customIdleActions: List<CustomShimejiIdleAction> = emptyList(),
    onPermissionResultMessage: (String) -> Unit,
): DesktopOverlayController {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var overlayGranted by remember { mutableStateOf(hasDesktopOverlayPermission(context)) }
    var audioSpectrumGranted by remember { mutableStateOf(hasRecordAudioPermission(context)) }
    var showExplainDialog by remember { mutableStateOf(false) }

    val audioSpectrumLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            audioSpectrumGranted = granted
            if (granted && overlayGranted && singingSettings.enabled) {
                SingingPetDesktopService.startOrUpdate(context, singingSettings, activeOcId, outfit)
            }
            onPermissionResultMessage(
                if (granted) {
                    "已授权实时频谱分析！歌唱桌宠现将精确识别音乐 AEIOU 口型"
                } else {
                    "已保持免权限音乐节拍同步模式，播放音乐时桌宠也会对口型唱歌"
                },
            )
        }

    val overlaySettingsLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            val granted = hasDesktopOverlayPermission(context)
            overlayGranted = granted
            if (granted) {
                if (settings.enabled) {
                    ShimejiDesktopService.startOrUpdate(context, settings.copy(enabled = true), customIdleActions = customIdleActions)
                }
                if (singingSettings.enabled) {
                    SingingPetDesktopService.startOrUpdate(context, singingSettings.copy(enabled = true), activeOcId, outfit)
                }
                onPermissionResultMessage("悬浮窗权限已授权，桌宠已发送到手机桌面！")
            } else {
                onPermissionResultMessage("未授予悬浮窗权限，当前保持应用内桌宠陪伴")
            }
        }

    val notificationLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            if (!hasDesktopOverlayPermission(context)) {
                val intent =
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:${context.packageName}"),
                    )
                overlaySettingsLauncher.launch(intent)
            } else {
                overlayGranted = true
                if (settings.enabled) {
                    ShimejiDesktopService.startOrUpdate(context, settings.copy(enabled = true), customIdleActions = customIdleActions)
                }
                if (singingSettings.enabled) {
                    SingingPetDesktopService.startOrUpdate(context, singingSettings.copy(enabled = true), activeOcId, outfit)
                }
            }
        }

    DisposableEffect(lifecycleOwner, settings, singingSettings, activeOcId, outfit, customIdleActions) {
        val observer =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    val granted = hasDesktopOverlayPermission(context)
                    overlayGranted = granted
                    audioSpectrumGranted = hasRecordAudioPermission(context)
                    if (granted && settings.enabled) {
                        ShimejiDesktopService.startOrUpdate(context, settings, customIdleActions = customIdleActions)
                    } else if (!settings.enabled) {
                        ShimejiDesktopService.stop(context)
                    }
                    if (granted && singingSettings.enabled) {
                        SingingPetDesktopService.startOrUpdate(context, singingSettings, activeOcId, outfit)
                    } else if (!singingSettings.enabled) {
                        SingingPetDesktopService.stop(context)
                    }
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (showExplainDialog) {
        AlertDialog(
            onDismissRequest = { showExplainDialog = false },
            containerColor = JellyPalette.CardWhite,
            title = {
                Text(
                    text = "开启桌面悬浮桌宠权限",
                    fontWeight = FontWeight.ExtraBold,
                    color = JellyPalette.InkDeep,
                )
            },
            text = {
                Text(
                    text = "允许「显示在其他应用上层」后，Shimeji 桌宠与音乐对口型歌唱小桌宠可以同时召唤到手机桌面陪伴你！不用时可在通知栏或设置中一键收起。",
                    color = JellyPalette.InkSoft,
                )
            },
            confirmButton = {
                JellyButton(
                    text = "去授权开启",
                    backgroundColor = JellyPalette.CoralButton,
                    onClick = {
                        showExplainDialog = false
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission(context)) {
                            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            val intent =
                                Intent(
                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:${context.packageName}"),
                                )
                            overlaySettingsLauncher.launch(intent)
                        }
                    },
                )
            },
            dismissButton = {
                TextButton(onClick = { showExplainDialog = false }) {
                    Text("暂不开启", color = JellyPalette.InkSoft)
                }
            },
        )
    }

    return remember(overlayGranted, audioSpectrumGranted, settings, singingSettings, activeOcId, outfit, customIdleActions) {
        DesktopOverlayController(
            hasOverlayPermission = overlayGranted,
            hasAudioSpectrumPermission = audioSpectrumGranted,
            requestEnableDesktopPet = {
                if (hasDesktopOverlayPermission(context)) {
                    overlayGranted = true
                    ShimejiDesktopService.startOrUpdate(context, settings.copy(enabled = true), customIdleActions = customIdleActions)
                    onPermissionResultMessage("Shimeji 桌宠已发送到手机桌面！")
                } else {
                    showExplainDialog = true
                }
            },
            requestEnableSingingPet = {
                if (hasDesktopOverlayPermission(context)) {
                    overlayGranted = true
                    SingingPetDesktopService.startOrUpdate(context, singingSettings.copy(enabled = true), activeOcId, outfit)
                    onPermissionResultMessage("歌唱对口型桌宠已与 Shimeji 一起发送到手机桌面！")
                } else {
                    showExplainDialog = true
                }
            },
            requestAudioSpectrumPermission = {
                if (hasRecordAudioPermission(context)) {
                    audioSpectrumGranted = true
                    onPermissionResultMessage("已开启实时音频频谱识别")
                } else {
                    audioSpectrumLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            },
            syncDesktopPet = { nextSettings, reloadAssets ->
                if (nextSettings.enabled && hasDesktopOverlayPermission(context)) {
                    ShimejiDesktopService.startOrUpdate(
                        context = context,
                        settings = nextSettings,
                        reloadAssets = reloadAssets,
                        customIdleActions = customIdleActions,
                    )
                } else {
                    ShimejiDesktopService.stop(context)
                }
            },
            syncSingingPet = { nextSinging, ocId, nextOutfit ->
                if (nextSinging.enabled && hasDesktopOverlayPermission(context)) {
                    SingingPetDesktopService.startOrUpdate(context, nextSinging, ocId, nextOutfit)
                } else {
                    SingingPetDesktopService.stop(context)
                }
            },
            stopDesktopPet = {
                ShimejiDesktopService.stop(context)
                SingingPetDesktopService.stop(context)
            },
        )
    }
}
