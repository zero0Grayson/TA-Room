package com.aistudio.occollection.shimeji

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Toast
import androidx.core.app.NotificationCompat
import com.aistudio.nightpatrol.MainActivity
import com.aistudio.occollection.core.data.CollectionRepository
import com.aistudio.occollection.core.model.OcOutfitConfig
import com.aistudio.occollection.core.model.SingingPetRoleConfig
import com.aistudio.occollection.core.model.SingingPetSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.json.JSONObject
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Second style floating desktop mascot service (crash-safe multi-role):
 * - Hosts Roles 1-4 (capped at [MAX_SIMULTANEOUS_SINGING_PETS]) simultaneously alongside Shimeji
 * - Shares ONE ref-counted [SharedLipSyncHub] (single Android Visualizer) across all windows
 * - Reuses ONE cached 256x256 bitmap per role via [SingingPetSpriteRepository]
 * - Guards all WindowManager calls against BadToken/IllegalArgument/IllegalState crashes
 */
class SingingPetDesktopService : Service() {
    private var windowManager: WindowManager? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val repository by lazy { CollectionRepository(applicationContext) }

    private var currentSettings = SingingPetSettings()
    private var currentAppearance = OcAppearanceSpec.fromOcId("role_a", OcOutfitConfig())
    private val roleViews = LinkedHashMap<String, SingingPetFloatingView>()
    private val roleLps = LinkedHashMap<String, WindowManager.LayoutParams>()
    private var hubAcquired = false
    private var menuView: View? = null
    private var menuLp: WindowManager.LayoutParams? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (intent?.action == ACTION_DISABLE_PASSTHROUGH) {
            applyMenuSettings(currentSettings.copy(touchPassthrough = false))
            return START_STICKY
        }

        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }

        val defSizeDp = intent?.getFloatExtra(EXTRA_SIZE_DP, 88f) ?: 88f
        val defMic = intent?.getBooleanExtra(EXTRA_USE_MIC_LIP_SYNC, false) ?: false
        val rawDefSync = intent?.getBooleanExtra(EXTRA_SYNC_MUSIC, true) ?: true
        val defSync = if (defMic) false else rawDefSync
        val defWander = intent?.getBooleanExtra(EXTRA_AUTO_WANDER, false) ?: false
        val defSens = intent?.getFloatExtra(EXTRA_SENSITIVITY, 1.0f) ?: 1.0f
        val defOpacity = (intent?.getFloatExtra(EXTRA_OPACITY, 1.0f) ?: 1.0f).coerceIn(0.15f, 1.0f)
        val perRole =
            decodePerRoleJson(
                raw = intent?.getStringExtra(EXTRA_PER_ROLE_JSON),
                defSync = defSync,
                defMic = defMic,
                defWander = defWander,
                defSize = defSizeDp,
                defOpacity = defOpacity,
                defSens = defSens,
            )

        val extraRolesSet =
            intent?.getStringArrayListExtra(EXTRA_EXTRA_ENABLED_ROLES)?.filter { it.isNotBlank() }?.toSet() ?: emptySet()
        intent?.getStringExtra(EXTRA_ROLE_NAMES_JSON)?.let { rawNames ->
            runCatching {
                val obj = JSONObject(rawNames)
                val map = mutableMapOf<String, String>()
                obj.keys().forEach { k ->
                    val v = obj.optString(k)
                    if (v.isNotBlank()) map[k] = v
                }
                ShimejiRoleIds.syncCustomRoles(map, extraRolesSet.toList())
            }
        }

        val settings =
            SingingPetSettings(
                enabled = true,
                sizeDp = defSizeDp,
                syncWithMusic = defSync,
                useMicLipSync = defMic,
                autoWander = defWander,
                sensitivity = defSens,
                opacity = defOpacity,
                touchPassthrough = intent?.getBooleanExtra(EXTRA_PASSTHROUGH, false) ?: false,
                roleAEnabled = intent?.getBooleanExtra(EXTRA_ROLE_A_ENABLED, true) ?: true,
                roleBEnabled = intent?.getBooleanExtra(EXTRA_ROLE_B_ENABLED, false) ?: false,
                roleCEnabled = intent?.getBooleanExtra(EXTRA_ROLE_C_ENABLED, false) ?: false,
                roleDEnabled = intent?.getBooleanExtra(EXTRA_ROLE_D_ENABLED, false) ?: false,
                perRoleConfigs = perRole,
                extraEnabledRoles = extraRolesSet,
            )

        val outfit =
            OcOutfitConfig(
                hairId = intent?.getStringExtra(EXTRA_HAIR_ID) ?: "hair_jelly_bob",
                topId = intent?.getStringExtra(EXTRA_TOP_ID) ?: "top_hoodie_mint",
                bottomId = intent?.getStringExtra(EXTRA_BOTTOM_ID) ?: "bottom_shorts_cream",
                shoesId = intent?.getStringExtra(EXTRA_SHOES_ID) ?: "shoes_sneaker_berry",
                accessoryId = intent?.getStringExtra(EXTRA_ACCESSORY_ID) ?: "acc_star_clip",
            )
        val activeOcId = intent?.getStringExtra(EXTRA_OC_ID) ?: "role_a"
        val appearance = OcAppearanceSpec.fromOcId(activeOcId, outfit)
        currentSettings = settings
        currentAppearance = appearance

        val desiredRoles = enabledSingingRolesFrom(settings)
        if (desiredRoles.isEmpty()) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (!hubAcquired) {
            SharedLipSyncHub.acquire(applicationContext)
            hubAcquired = true
        }
        val needsLipSync = settings.anyRoleNeedsLipSync(desiredRoles)
        val needsMic = settings.anyRoleNeedsMic(desiredRoles)
        if (needsMic && MicrophoneLipSyncEngine.hasRecordPermission(applicationContext)) {
            MicrophoneLipSyncEngine.start(applicationContext)
        } else {
            MicrophoneLipSyncEngine.stop()
        }
        SharedLipSyncHub.setCaptureEnabled(needsLipSync && !needsMic)
        if (needsLipSync && !needsMic) SharedLipSyncHub.tryAttachVisualizer()

        startForeground(NOTIFICATION_ID, buildNotification(settings.touchPassthrough, desiredRoles.size))
        attachOrUpdateOverlays(settings, appearance, desiredRoles)
        return START_STICKY
    }

    private fun applyMenuSettings(next: SingingPetSettings) {
        val enabledPassthrough = !currentSettings.touchPassthrough && next.touchPassthrough
        var resolved = next
        val desiredRoles = enabledSingingRolesFrom(resolved)
        if (desiredRoles.isEmpty()) {
            MicrophoneLipSyncEngine.stop()
            serviceScope.launch { repository.updateSingingPetSettings { resolved.copy(enabled = false) } }
            stopSelf()
            return
        }

        val wantsMic = resolved.anyRoleNeedsMic(desiredRoles)
        if (wantsMic) {
            if (!MicrophoneLipSyncEngine.hasRecordPermission(applicationContext)) {
                Toast.makeText(this, "请先在 App 房间或设置中开启一次麦克风权限", Toast.LENGTH_SHORT).show()
                resolved =
                    desiredRoles.fold(resolved) { acc, rid ->
                        acc.updateRole(rid) { it.copy(useMicLipSync = false) }
                    }
                MicrophoneLipSyncEngine.stop()
            } else {
                val started = MicrophoneLipSyncEngine.start(applicationContext)
                if (!started) {
                    Toast.makeText(this, "麦克风暂时被占用，请稍后再试", Toast.LENGTH_SHORT).show()
                }
            }
        } else {
            MicrophoneLipSyncEngine.stop()
        }

        currentSettings = resolved
        attachOrUpdateOverlays(resolved, currentAppearance, desiredRoles)
        val mgr = getSystemService(NotificationManager::class.java)
        mgr?.notify(NOTIFICATION_ID, buildNotification(resolved.touchPassthrough, desiredRoles.size))
        if (enabledPassthrough) {
            Toast.makeText(this, "已开启点击穿透，可从通知栏或 App 内关闭", Toast.LENGTH_SHORT).show()
        }
        serviceScope.launch {
            repository.updateSingingPetSettings { resolved }
        }
    }

    private fun safeAddView(wm: WindowManager, view: View, lp: WindowManager.LayoutParams): Boolean =
        runCatching {
            if (!view.isAttachedToWindow) {
                wm.addView(view, lp)
            }
            true
        }.getOrDefault(false)

    private fun safeUpdateLayout(wm: WindowManager, view: View, lp: WindowManager.LayoutParams) {
        if (!view.isAttachedToWindow) return
        runCatching { wm.updateViewLayout(view, lp) }
    }

    private fun safeRemoveView(view: View?) {
        if (view == null) return
        runCatching {
            if (view.isAttachedToWindow) {
                windowManager?.removeViewImmediate(view)
            } else {
                windowManager?.removeView(view)
            }
        }
    }

    private fun showMiniMenu(
        sourceRoleId: String,
        anchorX: Float,
        anchorY: Float,
        petSizePx: Float,
    ) {
        val wm = windowManager ?: return
        dismissMiniMenu()
        val bounds = resolveScreenBounds(this)
        val menuW = (bounds.density * 260f).roundToInt().coerceAtMost((bounds.widthPx - 24f * bounds.density).roundToInt())
        val maxMenuX = (bounds.widthPx - menuW).roundToInt().coerceAtLeast(0)
        val maxMenuY = (bounds.heightPx - bounds.density * 220f).roundToInt().coerceAtLeast(0)
        val activeRoles = enabledSingingRolesFrom(currentSettings)
        lateinit var menuLpRef: WindowManager.LayoutParams
        val view =
            buildSingingPetMiniMenuView(
                context = this,
                activeRoles = activeRoles,
                initialSelectedRoleId = sourceRoleId,
                initialSettings = currentSettings,
                onDragMenu = { dx, dy ->
                    val v = menuView ?: return@buildSingingPetMiniMenuView
                    if (v.isAttachedToWindow) {
                        menuLpRef.x = (menuLpRef.x + dx).coerceIn(0, maxMenuX)
                        menuLpRef.y = (menuLpRef.y + dy).coerceIn(0, maxMenuY)
                        runCatching { wm.updateViewLayout(v, menuLpRef) }
                    }
                },
                onSettingsChanged = { updated -> applyMenuSettings(updated) },
                onCloseCurrentRole = { roleToClose ->
                    val next = currentSettings.withRoleEnabled(roleToClose, false)
                    applyMenuSettings(next)
                },
                onCloseAll = {
                    serviceScope.launch {
                        repository.updateSingingPetSettings { it.copy(enabled = false) }
                    }
                    stopSelf()
                },
                onDismiss = { dismissMiniMenu() },
            )
        view.measure(
            View.MeasureSpec.makeMeasureSpec(menuW, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
        )
        val menuH = view.measuredHeight.coerceAtLeast((bounds.density * 180f).roundToInt())
        val (mx, my) = computeMiniMenuPosition(anchorX, anchorY, petSizePx, menuW, menuH, bounds)
        val type =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            }
        val lp =
            WindowManager.LayoutParams(
                menuW,
                WindowManager.LayoutParams.WRAP_CONTENT,
                type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT,
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = mx
                y = my
            }
        menuLpRef = lp
        menuView = view
        menuLp = lp
        safeAddView(wm, view, lp)
    }

    private fun dismissMiniMenu() {
        safeRemoveView(menuView)
        menuView = null
        menuLp = null
    }

    private fun attachOrUpdateOverlays(
        settings: SingingPetSettings,
        appearance: OcAppearanceSpec,
        desiredRoles: List<String>,
    ) {
        val wm = windowManager ?: (getSystemService(WINDOW_SERVICE) as? WindowManager)?.also { windowManager = it } ?: return
        val bounds = resolveScreenBounds(this)
        val baseFlags =
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        val desiredFlags =
            if (settings.touchPassthrough) {
                baseFlags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
            } else {
                baseFlags
            }

        // Pause/resume Visualizer capture based on whether any active role enables music lip-sync (without mic)
        val needsLipSync = desiredRoles.any { val rc = settings.configFor(it); rc.syncWithMusic && !rc.useMicLipSync }
        SharedLipSyncHub.setCaptureEnabled(needsLipSync)
        if (needsLipSync) SharedLipSyncHub.tryAttachVisualizer()

        // Remove roles that were turned off
        val toRemove = roleViews.keys.filter { it !in desiredRoles }
        toRemove.forEach { removeRole(it) }

        val spawnFractions = listOf(0.20f, 0.72f, 0.44f, 0.08f, 0.86f, 0.32f, 0.60f, 0.14f)
        val type =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            }

        desiredRoles.forEachIndexed { idx, roleId ->
            val roleCfg = settings.configFor(roleId)
            val petPx = bounds.clampPetPx(roleCfg.sizeDp * bounds.density)
            val targetAlpha = roleCfg.opacity.coerceIn(0.15f, 1.0f)
            val existing = roleViews[roleId]
            if (existing == null) {
                val frac = spawnFractions[idx % spawnFractions.size]
                val lp =
                    WindowManager.LayoutParams(
                        petPx,
                        petPx,
                        type,
                        desiredFlags,
                        PixelFormat.TRANSLUCENT,
                    ).apply {
                        gravity = Gravity.TOP or Gravity.START
                        alpha = targetAlpha
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                            layoutInDisplayCutoutMode =
                                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            fitInsetsTypes = 0
                        }
                        x = ((bounds.widthPx - petPx) * frac).roundToInt()
                            .coerceIn(bounds.flushMinX().roundToInt(), bounds.flushMaxX(petPx.toFloat()).roundToInt())
                        y = bounds.flushBottom(petPx.toFloat()).roundToInt()
                    }
                lateinit var viewRef: SingingPetFloatingView
                viewRef =
                    SingingPetFloatingView(
                        context = this,
                        roleId = roleId,
                        spawnFractionX = frac,
                        phaseOffset = idx * 1.15f,
                        petSizePx = petPx.toFloat(),
                        settings = settings,
                        roleConfig = roleCfg,
                        appearance = appearance,
                        onMoveWindow = { nx, ny ->
                            if (lp.x != nx || lp.y != ny) {
                                lp.x = nx
                                lp.y = ny
                                safeUpdateLayout(wm, viewRef, lp)
                            }
                        },
                        onDoubleTap = { rid, ax, ay, size -> showMiniMenu(rid, ax, ay, size) },
                    )
                viewRef.alpha = targetAlpha
                if (safeAddView(wm, viewRef, lp)) {
                    roleLps[roleId] = lp
                    roleViews[roleId] = viewRef
                } else {
                    viewRef.stopLoop()
                }
            } else {
                val clampedPos = existing.updateState(settings, roleCfg, appearance, petPx.toFloat())
                roleLps[roleId]?.let { lp ->
                    val changed =
                        lp.width != petPx ||
                            lp.height != petPx ||
                            lp.flags != desiredFlags ||
                            lp.alpha != targetAlpha ||
                            lp.x != clampedPos.first ||
                            lp.y != clampedPos.second
                    if (changed) {
                        lp.width = petPx
                        lp.height = petPx
                        lp.flags = desiredFlags
                        lp.alpha = targetAlpha
                        lp.x = clampedPos.first
                        lp.y = clampedPos.second
                        existing.alpha = lp.alpha
                        safeUpdateLayout(wm, existing, lp)
                    }
                }
            }
        }
    }

    private fun removeRole(roleId: String) {
        val view = roleViews.remove(roleId)
        view?.stopLoop()
        safeRemoveView(view)
        roleLps.remove(roleId)
    }

    override fun onDestroy() {
        dismissMiniMenu()
        roleViews.keys.toList().forEach { removeRole(it) }
        MicrophoneLipSyncEngine.stop()
        if (hubAcquired) {
            SharedLipSyncHub.release()
            hubAcquired = false
        }
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = getSystemService(NotificationManager::class.java)
            val channel =
                NotificationChannel(
                    CHANNEL_ID,
                    "桌面音乐对口型桌宠",
                    NotificationManager.IMPORTANCE_LOW,
                )
            mgr.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(touchPassthrough: Boolean = false, activeCount: Int = 1): Notification {
        val openIntent =
            PendingIntent.getActivity(
                this,
                0,
                Intent(this, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE,
            )
        val stopIntent =
            PendingIntent.getService(
                this,
                2,
                Intent(this, SingingPetDesktopService::class.java).setAction(ACTION_STOP),
                PendingIntent.FLAG_IMMUTABLE,
            )
        val title =
            if (activeCount > 1) {
                "$activeCount 位歌唱对口型小桌宠在桌面陪伴你"
            } else {
                "歌唱对口型小桌宠在桌面坐着陪你"
            }
        val builder =
            NotificationCompat
                .Builder(this, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_media_play)
                .setContentTitle(title)
                .setContentText(
                    if (touchPassthrough) "当前已开启点击穿透，点击下方按钮可恢复拖动" else "双击桌宠可打开菜单 · 共享频谱防崩溃 · 随人声切换 AEIOU",
                ).setContentIntent(openIntent)
                .addAction(0, "收起歌唱桌宠", stopIntent)
                .setOngoing(true)
        if (touchPassthrough) {
            val unlockIntent =
                PendingIntent.getService(
                    this,
                    4,
                    Intent(this, SingingPetDesktopService::class.java).setAction(ACTION_DISABLE_PASSTHROUGH),
                    PendingIntent.FLAG_IMMUTABLE,
                )
            builder.addAction(0, "关闭穿透", unlockIntent)
        }
        return builder.build()
    }

    companion object {
        private const val CHANNEL_ID = "singing_desktop_pet"
        private const val NOTIFICATION_ID = 20482
        const val ACTION_STOP = "com.aistudio.occollection.STOP_SINGING_PET"
        const val ACTION_DISABLE_PASSTHROUGH = "com.aistudio.occollection.SINGING_DISABLE_PASSTHROUGH"

        const val EXTRA_SIZE_DP = "size_dp"
        const val EXTRA_SYNC_MUSIC = "sync_music"
        const val EXTRA_USE_MIC_LIP_SYNC = "use_mic_lip_sync"
        const val EXTRA_AUTO_WANDER = "auto_wander"
        const val EXTRA_SENSITIVITY = "sensitivity"
        const val EXTRA_OPACITY = "opacity"
        const val EXTRA_PASSTHROUGH = "touch_passthrough"
        const val EXTRA_ROLE_A_ENABLED = "role_a_enabled"
        const val EXTRA_ROLE_B_ENABLED = "role_b_enabled"
        const val EXTRA_ROLE_C_ENABLED = "role_c_enabled"
        const val EXTRA_ROLE_D_ENABLED = "role_d_enabled"
        const val EXTRA_PER_ROLE_JSON = "per_role_json"
        const val EXTRA_EXTRA_ENABLED_ROLES = "extra_enabled_roles"
        const val EXTRA_ROLE_NAMES_JSON = "role_names_json"
        const val EXTRA_OC_ID = "oc_id"
        const val EXTRA_HAIR_ID = "hair_id"
        const val EXTRA_TOP_ID = "top_id"
        const val EXTRA_BOTTOM_ID = "bottom_id"
        const val EXTRA_SHOES_ID = "shoes_id"
        const val EXTRA_ACCESSORY_ID = "acc_id"

        private fun encodePerRoleJson(map: Map<String, SingingPetRoleConfig>): String {
            if (map.isEmpty()) return ""
            val root = JSONObject()
            map.forEach { (rid, cfg) ->
                root.put(
                    rid,
                    JSONObject().apply {
                        put("syncWithMusic", cfg.syncWithMusic)
                        put("useMicLipSync", cfg.useMicLipSync)
                        put("autoWander", cfg.autoWander)
                        put("bounceStrength", cfg.bounceStrength.toDouble())
                        put("sizeDp", cfg.sizeDp.toDouble())
                        put("opacity", cfg.opacity.toDouble())
                        put("sensitivity", cfg.sensitivity.toDouble())
                    },
                )
            }
            return root.toString()
        }

        private fun decodePerRoleJson(
            raw: String?,
            defSync: Boolean,
            defMic: Boolean,
            defWander: Boolean,
            defSize: Float,
            defOpacity: Float,
            defSens: Float,
        ): Map<String, SingingPetRoleConfig> {
            if (raw.isNullOrBlank()) return emptyMap()
            return runCatching {
                val root = JSONObject(raw)
                val out = HashMap<String, SingingPetRoleConfig>()
                root.keys().forEach { rid ->
                    val obj = root.optJSONObject(rid) ?: return@forEach
                    val useMic = obj.optBoolean("useMicLipSync", defMic)
                    val syncMusic = if (useMic) false else obj.optBoolean("syncWithMusic", defSync)
                    out[rid] =
                        SingingPetRoleConfig(
                            syncWithMusic = syncMusic,
                            useMicLipSync = useMic,
                            autoWander = obj.optBoolean("autoWander", defWander),
                            bounceStrength = obj.optDouble("bounceStrength", 0.5).toFloat().coerceIn(0f, 1.0f),
                            sizeDp = obj.optDouble("sizeDp", defSize.toDouble()).toFloat().coerceIn(52f, 180f),
                            opacity = obj.optDouble("opacity", defOpacity.toDouble()).toFloat().coerceIn(0.15f, 1.0f),
                            sensitivity = obj.optDouble("sensitivity", defSens.toDouble()).toFloat().coerceIn(0.5f, 2.0f),
                        )
                }
                out
            }.getOrDefault(emptyMap())
        }

        fun startOrUpdate(
            context: Context,
            settings: SingingPetSettings,
            activeOcId: String,
            outfit: OcOutfitConfig,
            roleCustomNames: Map<String, String> = ShimejiRoleIds.currentCustomNames(),
        ) {
            if (!Settings.canDrawOverlays(context)) return
            val namesJson =
                JSONObject().apply {
                    roleCustomNames.forEach { (k, v) -> put(k, v) }
                }.toString()
            val intent =
                Intent(context, SingingPetDesktopService::class.java).apply {
                    putExtra(EXTRA_SIZE_DP, settings.sizeDp)
                    putExtra(EXTRA_SYNC_MUSIC, settings.syncWithMusic)
                    putExtra(EXTRA_USE_MIC_LIP_SYNC, settings.useMicLipSync)
                    putExtra(EXTRA_AUTO_WANDER, settings.autoWander)
                    putExtra(EXTRA_SENSITIVITY, settings.sensitivity)
                    putExtra(EXTRA_OPACITY, settings.opacity)
                    putExtra(EXTRA_PASSTHROUGH, settings.touchPassthrough)
                    putExtra(EXTRA_ROLE_A_ENABLED, settings.roleAEnabled)
                    putExtra(EXTRA_ROLE_B_ENABLED, settings.roleBEnabled)
                    putExtra(EXTRA_ROLE_C_ENABLED, settings.roleCEnabled)
                    putExtra(EXTRA_ROLE_D_ENABLED, settings.roleDEnabled)
                    putExtra(EXTRA_PER_ROLE_JSON, encodePerRoleJson(settings.perRoleConfigs))
                    putStringArrayListExtra(EXTRA_EXTRA_ENABLED_ROLES, ArrayList(settings.extraEnabledRoles))
                    putExtra(EXTRA_ROLE_NAMES_JSON, namesJson)
                    putExtra(EXTRA_OC_ID, activeOcId)
                    putExtra(EXTRA_HAIR_ID, outfit.hairId)
                    putExtra(EXTRA_TOP_ID, outfit.topId)
                    putExtra(EXTRA_BOTTOM_ID, outfit.bottomId)
                    putExtra(EXTRA_SHOES_ID, outfit.shoesId)
                    putExtra(EXTRA_ACCESSORY_ID, outfit.accessoryId)
                }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, SingingPetDesktopService::class.java))
        }
    }
}

private class SingingPetFloatingView(
    context: Context,
    private val roleId: String,
    spawnFractionX: Float,
    phaseOffset: Float,
    private var petSizePx: Float,
    private var settings: SingingPetSettings,
    private var roleConfig: SingingPetRoleConfig,
    private var appearance: OcAppearanceSpec,
    private val onMoveWindow: (Int, Int) -> Unit,
    private val onDoubleTap: (String, Float, Float, Float) -> Unit,
) : View(context) {
    private val stepper = SingingPetStepper()
    private var effectiveRoleSettings =
        settings.copy(
            sizeDp = roleConfig.sizeDp,
            syncWithMusic = roleConfig.syncWithMusic,
            autoWander = roleConfig.autoWander,
            sensitivity = roleConfig.sensitivity,
            opacity = roleConfig.opacity,
        )

    private var cachedBounds = resolveScreenBounds(context)
    private var lastWinX = Int.MIN_VALUE
    private var lastWinY = Int.MIN_VALUE
    private var lastDrawVowel = VowelShape.CLOSED
    private var lastDrawBlink = false
    private var lastDrawFacing = true
    private var lastDrawSwayBucket = -1
    private var lastDrawIntensityBucket = -1
    private var lastDrawBounceBucket = -1

    private var running = true
    private var lastTickNs = System.nanoTime()
    private var dragStartRawX = 0f
    private var dragStartRawY = 0f
    private var dragStartX = 0f
    private var dragStartY = 0f
    private var downTimeMs = 0L
    private var lastTapUpMs = 0L
    private var lastTapUpX = 0f
    private var lastTapUpY = 0f

    private var sim =
        cachedBounds.let { b ->
            val sx = ((b.widthPx - petSizePx) * spawnFractionX).coerceIn(b.flushMinX(), b.flushMaxX(petSizePx))
            val sy = b.flushBottom(petSizePx)
            lastWinX = sx.roundToInt()
            lastWinY = sy.roundToInt()
            SingingPetSimulationState(
                xPx = sx,
                yPx = sy,
                facingRight = spawnFractionX < 0.5f,
                swayPhase = phaseOffset,
                blinkTimerSec = 1.8f + phaseOffset * 0.6f,
            )
        }

    private fun moveWindowIfChanged(nx: Int, ny: Int) {
        if (nx != lastWinX || ny != lastWinY) {
            lastWinX = nx
            lastWinY = ny
            onMoveWindow(nx, ny)
        }
    }

    private val ticker =
        object : Runnable {
            override fun run() {
                if (!running) return
                val now = System.nanoTime()
                val dt = ((now - lastTickNs) / 1_000_000_000f).coerceIn(0.004f, 0.08f)
                lastTickNs = now

                val bounds = cachedBounds
                val minX = bounds.flushMinX()
                val maxX = bounds.flushMaxX(petSizePx)
                val topMargin = bounds.flushTop()
                val bottomFloor = bounds.flushBottom(petSizePx)

                val sample =
                    SharedLipSyncHub.sample(
                        timeSec = sim.timeSec,
                        sensitivity = roleConfig.sensitivity,
                        syncWithMusic = roleConfig.syncWithMusic,
                        useMicLipSync = roleConfig.useMicLipSync,
                    )

                sim =
                    stepper.step(
                        sim = sim,
                        dt = dt,
                        settings = effectiveRoleSettings,
                        sample = sample,
                        minX = minX,
                        maxX = maxX,
                        topMargin = topMargin,
                        bottomFloor = bottomFloor,
                    )
                moveWindowIfChanged(sim.xPx.roundToInt(), sim.yPx.roundToInt())

                // Only trigger redraw when visual frame visibly changes
                val bounceBucket = (roleConfig.bounceStrength.coerceIn(0f, 1f) * 100f).roundToInt()
                val swayBucket = if (bounceBucket == 0) 0 else (sim.swayPhase * 12f).toInt()
                val intensityBucket = (sim.singIntensity * 20f).toInt()
                if (sim.vowel != lastDrawVowel ||
                    sim.isBlinking != lastDrawBlink ||
                    sim.facingRight != lastDrawFacing ||
                    swayBucket != lastDrawSwayBucket ||
                    intensityBucket != lastDrawIntensityBucket ||
                    bounceBucket != lastDrawBounceBucket
                ) {
                    lastDrawVowel = sim.vowel
                    lastDrawBlink = sim.isBlinking
                    lastDrawFacing = sim.facingRight
                    lastDrawSwayBucket = swayBucket
                    lastDrawIntensityBucket = intensityBucket
                    lastDrawBounceBucket = bounceBucket
                    invalidate()
                }

                // Thermal-aware adaptive frame pacing
                val delayMs =
                    when {
                        sim.isDragged -> 16L
                        sample.musicDetected || roleConfig.useMicLipSync || roleConfig.autoWander -> 33L
                        roleConfig.bounceStrength > 0.005f -> 64L
                        else -> 140L
                    }
                postDelayed(this, delayMs)
            }
        }

    init {
        post(ticker)
    }

    override fun onDetachedFromWindow() {
        stopLoop()
        super.onDetachedFromWindow()
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration?) {
        super.onConfigurationChanged(newConfig)
        cachedBounds = resolveScreenBounds(context)
    }

    fun updateState(
        newSettings: SingingPetSettings,
        newRoleConfig: SingingPetRoleConfig,
        newAppearance: OcAppearanceSpec,
        newPetSizePx: Float,
    ): Pair<Int, Int> {
        settings = newSettings
        roleConfig = newRoleConfig
        effectiveRoleSettings =
            newSettings.copy(
                sizeDp = newRoleConfig.sizeDp,
                syncWithMusic = newRoleConfig.syncWithMusic,
                autoWander = newRoleConfig.autoWander,
                sensitivity = newRoleConfig.sensitivity,
                opacity = newRoleConfig.opacity,
            )
        appearance = newAppearance
        petSizePx = newPetSizePx
        alpha = newRoleConfig.opacity.coerceIn(0.15f, 1.0f)
        // Reuse cachedBounds to avoid WindowManager IPC thrashing during slider drags
        val b = cachedBounds
        val clampedX = sim.xPx.coerceIn(b.flushMinX(), b.flushMaxX(petSizePx))
        val clampedY = sim.yPx.coerceIn(b.flushTop(), b.flushBottom(petSizePx))
        sim = sim.copy(xPx = clampedX, yPx = clampedY)
        lastWinX = clampedX.roundToInt()
        lastWinY = clampedY.roundToInt()
        lastDrawSwayBucket = -1
        lastDrawBounceBucket = -1
        invalidate()
        return lastWinX to lastWinY
    }

    fun stopLoop() {
        running = false
        removeCallbacks(ticker)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (settings.touchPassthrough) return false
        val bounds = cachedBounds
        val minX = bounds.flushMinX()
        val maxX = bounds.flushMaxX(petSizePx)
        val topMargin = bounds.flushTop()
        val bottomFloor = bounds.flushBottom(petSizePx)

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downTimeMs = SystemClock.uptimeMillis()
                dragStartRawX = event.rawX
                dragStartRawY = event.rawY
                dragStartX = sim.xPx
                dragStartY = sim.yPx
                sim = sim.copy(isDragged = true)
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = event.rawX - dragStartRawX
                val dy = event.rawY - dragStartRawY
                sim =
                    sim.copy(
                        xPx = (dragStartX + dx).coerceIn(minX, maxX),
                        yPx = (dragStartY + dy).coerceIn(topMargin, bottomFloor),
                    )
                moveWindowIfChanged(sim.xPx.roundToInt(), sim.yPx.roundToInt())
                return true
            }
            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_CANCEL,
            -> {
                sim = sim.copy(isDragged = false)
                val nowMs = SystemClock.uptimeMillis()
                val travel = hypot((event.rawX - dragStartRawX).toDouble(), (event.rawY - dragStartRawY).toDouble())
                if (event.actionMasked == MotionEvent.ACTION_UP &&
                    (nowMs - downTimeMs) < 300L &&
                    travel < 14f * bounds.density
                ) {
                    val dtTap = nowMs - lastTapUpMs
                    val distPrev = hypot((event.rawX - lastTapUpX).toDouble(), (event.rawY - lastTapUpY).toDouble())
                    if (dtTap in 1L..340L && distPrev < 42f * bounds.density) {
                        lastTapUpMs = 0L
                        onDoubleTap(roleId, sim.xPx, sim.yPx, petSizePx)
                    } else {
                        lastTapUpMs = nowMs
                        lastTapUpX = event.rawX
                        lastTapUpY = event.rawY
                    }
                }
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val drewSprite =
            SingingPetSpriteRepository.draw(
                context = context,
                canvas = canvas,
                width = width.toFloat(),
                height = height.toFloat(),
                roleId = roleId,
                vowel = sim.vowel,
                isBlinking = sim.isBlinking,
                swayPhase = sim.swayPhase,
                singIntensity = sim.singIntensity,
                facingRight = sim.facingRight,
                showMusicNotes = true,
                bounceStrength = roleConfig.bounceStrength,
            )
        if (!drewSprite) {
            CozySittingOcRenderer.draw(
                canvas = canvas,
                width = width.toFloat(),
                height = height.toFloat(),
                appearance = appearance,
                vowel = sim.vowel,
                isBlinking = sim.isBlinking,
                swayPhase = sim.swayPhase,
                singIntensity = sim.singIntensity,
                facingRight = sim.facingRight,
                holdingConsole = false,
                showMusicNotes = true,
                bounceStrength = roleConfig.bounceStrength,
            )
        }
    }
}

