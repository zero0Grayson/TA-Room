package com.aistudio.occollection.shimeji

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.provider.Settings
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.Toast
import androidx.core.app.NotificationCompat
import com.aistudio.nightpatrol.MainActivity
import com.aistudio.occollection.core.assets.AssetPipeline
import com.aistudio.occollection.core.data.CollectionRepository
import com.aistudio.occollection.core.model.CustomShimejiIdleAction
import com.aistudio.occollection.core.model.ShimejiRoleConfig
import com.aistudio.occollection.core.model.ShimejiSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

internal data class DesktopScreenBounds(
    val widthPx: Float,
    val heightPx: Float,
    val leftInsetPx: Float,
    val topInsetPx: Float,
    val rightInsetPx: Float,
    val bottomInsetPx: Float,
    val density: Float,
) {
    // Safe inset bounds (used by stationary SingingPet so it doesn't sit under system gesture bars)
    fun minX(petPx: Float): Float = (leftInsetPx + 4f * density).coerceAtLeast(0f)
    fun maxX(petPx: Float): Float = (widthPx - petPx - rightInsetPx - 4f * density).coerceAtLeast(minX(petPx))
    fun topMargin(): Float = (topInsetPx + 8f * density).coerceAtLeast(0f)
    fun bottomFloor(petPx: Float): Float = (heightPx - petPx - bottomInsetPx - 12f * density).coerceAtLeast(topMargin())

    // Physical flush edges (used by Shimeji so feet/hands/head hug the exact edges of the phone screen)
    fun flushMinX(): Float = 0f
    fun flushMaxX(petPx: Float): Float = (widthPx - petPx).coerceAtLeast(0f)
    fun flushTop(): Float = 0f
    fun flushBottom(petPx: Float): Float = (heightPx - petPx).coerceAtLeast(0f)

    fun clampPetPx(requestedPx: Float): Int {
        val availW = (widthPx - leftInsetPx - rightInsetPx - 8f * density).coerceAtLeast(96f)
        val availH = (heightPx - topInsetPx - bottomInsetPx - 20f * density).coerceAtLeast(96f)
        val maxAllowed = minOf(availW * 0.45f, availH * 0.40f).roundToInt().coerceAtLeast(72)
        return requestedPx.roundToInt().coerceIn(72, maxAllowed)
    }
}

internal fun resolveScreenBounds(context: Context): DesktopScreenBounds {
    val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
    val metrics = context.resources.displayMetrics
    val density = metrics.density

    var widthPx = metrics.widthPixels.toFloat()
    var heightPx = metrics.heightPixels.toFloat()
    var leftInset = 0f
    var topInset = 28f * density
    var rightInset = 0f
    var bottomInset = 48f * density

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && wm != null) {
        val maxMetrics = wm.maximumWindowMetrics
        val curMetrics = wm.currentWindowMetrics
        val bounds = maxMetrics.bounds
        widthPx = bounds.width().toFloat()
        heightPx = bounds.height().toFloat()

        val insets = curMetrics.windowInsets.getInsetsIgnoringVisibility(
            WindowInsets.Type.navigationBars() or
                WindowInsets.Type.statusBars() or
                WindowInsets.Type.displayCutout(),
        )
        leftInset = insets.left.toFloat()
        topInset = insets.top.toFloat().coerceAtLeast(24f * density)
        rightInset = insets.right.toFloat()
        bottomInset = insets.bottom.toFloat().coerceAtLeast(48f * density)
    } else {
        if (wm != null) {
            val realMetrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            wm.defaultDisplay?.getRealMetrics(realMetrics)
            if (realMetrics.widthPixels > 0 && realMetrics.heightPixels > 0) {
                widthPx = realMetrics.widthPixels.toFloat()
                heightPx = realMetrics.heightPixels.toFloat()
            }
        }
        val statusBarResId = context.resources.getIdentifier("status_bar_height", "dimen", "android")
        if (statusBarResId > 0) {
            topInset = context.resources.getDimensionPixelSize(statusBarResId).toFloat()
        }
        val navBarResId = context.resources.getIdentifier("navigation_bar_height", "dimen", "android")
        if (navBarResId > 0) {
            bottomInset = context.resources.getDimensionPixelSize(navBarResId).toFloat().coerceAtLeast(48f * density)
        }
    }

    return DesktopScreenBounds(
        widthPx = widthPx,
        heightPx = heightPx,
        leftInsetPx = leftInset,
        topInsetPx = topInset,
        rightInsetPx = rightInset,
        bottomInsetPx = bottomInset,
        density = density,
    )
}

/**
 * System-wide floating desktop Shimeji overlay service (requires SYSTEM_ALERT_WINDOW).
 * Dynamically hosts multiple roles (role_a..role_d, extensible to 8+) using a point-to-point
 * [ShimejiSignalBus] with mutual-exclusion reservations capped at floor(N / 2) concurrent pairs.
 * Optimized with cached bounds, conditional updateViewLayout IPC, and zero per-frame allocations.
 */
class ShimejiDesktopService : Service() {
    private var windowManager: WindowManager? = null
    private val signalBus = ShimejiSignalBus()
    private val coordinator = ShimejiDuoCoordinator(signalBus)
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val repository by lazy { CollectionRepository(applicationContext) }
    private val assetPipeline by lazy { AssetPipeline(applicationContext) }

    private var currentSettings = ShimejiSettings()
    private val roleViews = LinkedHashMap<String, ShimejiFloatingView>()
    private val roleLps = LinkedHashMap<String, WindowManager.LayoutParams>()
    private var activeRoles: List<String> = listOf(ShimejiRoleIds.ROLE_A)
    private var customIdleActions: List<CustomShimejiIdleAction> = emptyList()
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
            val next = currentSettings.copy(touchPassthrough = false)
            applyMenuSettings(next)
            return START_STICKY
        }

        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }

        val defSize = intent?.getFloatExtra(EXTRA_SIZE_DP, 88f) ?: 88f
        val defOpacity = (intent?.getFloatExtra(EXTRA_OPACITY, 1.0f) ?: 1.0f).coerceIn(0.15f, 1.0f)
        val defLock =
            intent?.getStringExtra(EXTRA_POSE_LOCK_MODE)?.ifBlank { ShimejiPoseLockModes.FREE }
                ?: ShimejiPoseLockModes.FREE
        val perRoleMap = decodePerRoleJson(intent?.getStringExtra(EXTRA_PER_ROLE_JSON), defLock, defSize, defOpacity)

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
            ShimejiSettings(
                enabled = true,
                sizeDp = defSize,
                speedMultiplier = intent?.getFloatExtra(EXTRA_SPEED, 1.0f) ?: 1.0f,
                peekProbability = intent?.getFloatExtra(EXTRA_PEEK_PROB, 0.25f) ?: 0.25f,
                sleepProbability = intent?.getFloatExtra(EXTRA_SLEEP_PROB, 0.20f) ?: 0.20f,
                climbProbability = intent?.getFloatExtra(EXTRA_CLIMB_PROB, 0.35f) ?: 0.35f,
                opacity = defOpacity,
                touchPassthrough = intent?.getBooleanExtra(EXTRA_PASSTHROUGH, false) ?: false,
                roleAEnabled = intent?.getBooleanExtra(EXTRA_ROLE_A_ENABLED, true) ?: true,
                roleBEnabled = intent?.getBooleanExtra(EXTRA_ROLE_B_ENABLED, true) ?: true,
                roleCEnabled = intent?.getBooleanExtra(EXTRA_ROLE_C_ENABLED, false) ?: false,
                roleDEnabled = intent?.getBooleanExtra(EXTRA_ROLE_D_ENABLED, false) ?: false,
                hugProbability = (intent?.getFloatExtra(EXTRA_HUG_PROB, 0.25f) ?: 0.25f).coerceIn(0f, 1f),
                poseLockMode = defLock,
                perRoleConfigs = perRoleMap,
                extraEnabledRoles = extraRolesSet,
            )
        currentSettings = settings
        intent?.getStringExtra(EXTRA_CUSTOM_IDLE_JSON)?.let { raw ->
            customIdleActions = decodeCustomIdleJson(raw)
        }
        val forceReloadAssets = intent?.getBooleanExtra(EXTRA_RELOAD_ASSETS, false) ?: false
        if (computeDesiredRoles(settings).isEmpty()) {
            stopSelf()
            return START_NOT_STICKY
        }

        startForeground(NOTIFICATION_ID, buildNotification(settings.touchPassthrough))
        attachOrUpdateOverlays(settings, forceReloadAssets)
        return START_STICKY
    }

    private fun applyMenuSettings(next: ShimejiSettings) {
        val enabledPassthrough = !currentSettings.touchPassthrough && next.touchPassthrough
        currentSettings = next
        attachOrUpdateOverlays(next, forceReloadAssets = false)
        val mgr = getSystemService(NotificationManager::class.java)
        mgr?.notify(NOTIFICATION_ID, buildNotification(next.touchPassthrough))
        if (enabledPassthrough) {
            Toast.makeText(this, "已开启点击穿透，可从通知栏或 App 内关闭", Toast.LENGTH_SHORT).show()
        }
        serviceScope.launch {
            repository.updateShimejiSettings { next }
        }
    }

    private fun triggerPairHug(initiatorRoleId: String, targetRoleId: String) {
        if (initiatorRoleId == targetRoleId) return
        if (initiatorRoleId !in activeRoles || targetRoleId !in activeRoles) return
        val bounds = resolveScreenBounds(this)
        val initRoleCfg = currentSettings.configFor(initiatorRoleId)
        val petPx = bounds.clampPetPx(initRoleCfg.sizeDp * bounds.density).toFloat()
        val floor = bounds.flushBottom(petPx)
        val initSnap = signalBus.getSnapshot(initiatorRoleId)
        val targetSnap = signalBus.getSnapshot(targetRoleId)
        signalBus.releasePairFor(initiatorRoleId)
        signalBus.releasePairFor(targetRoleId)
        val signal =
            signalBus.tryReserveAndSendHugRequest(
                initiatorRoleId = initiatorRoleId,
                targetRoleId = targetRoleId,
                targetX = initSnap?.xPx ?: bounds.widthPx * 0.5f,
                targetY = floor,
                ttlMs = 10_000L,
                requireFloorSnapshots = false,
                activeRoleCountOverride = activeRoles.size,
            )
        if (signal == null) {
            Toast.makeText(
                this,
                "当前空闲角色不足或已达同时拥抱上限（${maxConcurrentHugInitiators(activeRoles.size)} 对）",
                Toast.LENGTH_SHORT,
            ).show()
            return
        }
        roleViews[initiatorRoleId]?.forceWaitForHug(
            targetX = targetSnap?.xPx ?: initSnap?.xPx ?: 0f,
            floorY = floor,
            partnerId = targetRoleId,
        )
    }

    private fun showMiniMenu(sourceRoleId: String, anchorX: Float, anchorY: Float, petSizePx: Float) {
        val wm = windowManager ?: return
        dismissMiniMenu()
        val bounds = resolveScreenBounds(this)
        val menuW = (bounds.density * 276f).roundToInt().coerceAtMost((bounds.widthPx - 20f * bounds.density).roundToInt())
        val maxMenuX = (bounds.widthPx - menuW).roundToInt().coerceAtLeast(0)
        val maxMenuY = (bounds.heightPx - bounds.density * 240f).roundToInt().coerceAtLeast(0)
        lateinit var menuLpRef: WindowManager.LayoutParams
        val view =
            buildShimejiMiniMenuView(
                context = this,
                activeRoles = activeRoles,
                initialSelectedRoleId = sourceRoleId,
                initialSettings = currentSettings,
                customIdleActions = customIdleActions,
                onDragMenu = { dx, dy ->
                    val v = menuView ?: return@buildShimejiMiniMenuView
                    if (v.isAttachedToWindow) {
                        menuLpRef.x = (menuLpRef.x + dx).coerceIn(0, maxMenuX)
                        menuLpRef.y = (menuLpRef.y + dy).coerceIn(0, maxMenuY)
                        runCatching { wm.updateViewLayout(v, menuLpRef) }
                    }
                },
                onSettingsChanged = { updated -> applyMenuSettings(updated) },
                onRoleActionTriggered = { targetRoleId, actionMode ->
                    roleViews[targetRoleId]?.triggerAction(actionMode)
                },
                onTriggerPairHug = { initId, recvId -> triggerPairHug(initId, recvId) },
                onCloseCurrentRole = { roleToClose ->
                    val next = currentSettings.withRoleEnabled(roleToClose, false)
                    if (computeDesiredRoles(next).isEmpty()) {
                        serviceScope.launch { repository.updateShimejiSettings { next.copy(enabled = false) } }
                        stopSelf()
                    } else {
                        applyMenuSettings(next)
                    }
                },
                onCloseAll = {
                    serviceScope.launch {
                        repository.updateShimejiSettings { it.copy(enabled = false) }
                    }
                    stopSelf()
                },
                onDismiss = { dismissMiniMenu() },
            )
        view.measure(
            View.MeasureSpec.makeMeasureSpec(menuW, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
        )
        val menuH = view.measuredHeight.coerceAtLeast((bounds.density * 200f).roundToInt())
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
        runCatching { wm.addView(view, lp) }
    }

    private fun dismissMiniMenu() {
        menuView?.let { v -> runCatching { windowManager?.removeView(v) } }
        menuView = null
        menuLp = null
    }

    private fun computeDesiredRoles(settings: ShimejiSettings): List<String> =
        buildList {
            if (settings.roleAEnabled) {
                add(ShimejiRoleIds.ROLE_A)
            }
            if (settings.roleBEnabled && assetPipeline.hasShimejiRoleAssets(ShimejiRoleIds.ROLE_B)) {
                add(ShimejiRoleIds.ROLE_B)
            }
            if (settings.roleCEnabled && assetPipeline.hasShimejiRoleAssets(ShimejiRoleIds.ROLE_C)) {
                add(ShimejiRoleIds.ROLE_C)
            }
            if (settings.roleDEnabled && assetPipeline.hasShimejiRoleAssets(ShimejiRoleIds.ROLE_D)) {
                add(ShimejiRoleIds.ROLE_D)
            }
            addAll(settings.extraEnabledRoles.sorted())
        }.distinct()

    private fun attachOrUpdateOverlays(
        settings: ShimejiSettings,
        forceReloadAssets: Boolean,
    ) {
        val wm = windowManager ?: (getSystemService(WINDOW_SERVICE) as WindowManager).also { windowManager = it }
        val bounds = resolveScreenBounds(this)
        val desiredFlags = computeWindowFlags(settings.touchPassthrough)
        val desiredRoles = computeDesiredRoles(settings)
        activeRoles = desiredRoles
        signalBus.setActiveRoles(desiredRoles)

        if (forceReloadAssets) {
            ShimejiFrameRepositoryCache.reloadAll()
        }

        // Remove roles that were toggled off
        val toRemove = roleViews.keys.filter { it !in desiredRoles }
        toRemove.forEach { removeRole(it) }

        val spawnFractions = listOf(0.76f, 0.22f, 0.50f, 0.08f, 0.88f, 0.36f, 0.64f, 0.14f)

        desiredRoles.forEachIndexed { idx, roleId ->
            val roleCfg = settings.configFor(roleId)
            val petPx = bounds.clampPetPx(roleCfg.sizeDp * bounds.density)
            val targetAlpha = roleCfg.opacity.coerceIn(0.15f, 1.0f)
            val candidates = desiredRoles.filter { it != roleId }
            val existingView = roleViews[roleId]
            if (existingView == null) {
                val spawnX = spawnFractions[idx % spawnFractions.size]
                val lp = createWindowLp(bounds, petPx, desiredFlags, targetAlpha, spawnFractionX = spawnX)
                lateinit var viewRef: ShimejiFloatingView
                viewRef =
                    ShimejiFloatingView(
                        context = this,
                        roleId = roleId,
                        initialCandidateTargets = candidates,
                        initialActiveRoleCount = desiredRoles.size,
                        spawnFractionX = spawnX,
                        petSizePx = petPx.toFloat(),
                        settings = settings,
                        roleConfig = roleCfg,
                        signalBus = signalBus,
                        coordinator = coordinator,
                        onUpdateWindow = { nx, ny, nw, nh ->
                            if (lp.x != nx || lp.y != ny || lp.width != nw || lp.height != nh) {
                                lp.x = nx
                                lp.y = ny
                                lp.width = nw
                                lp.height = nh
                                runCatching { wm.updateViewLayout(viewRef, lp) }
                            }
                        },
                        onDoubleTap = { rId, ax, ay, size -> showMiniMenu(rId, ax, ay, size) },
                    )
                viewRef.alpha = targetAlpha
                roleLps[roleId] = lp
                roleViews[roleId] = viewRef
                runCatching { wm.addView(viewRef, lp) }
            } else {
                val update =
                    existingView.updateSettings(
                        newSettings = settings,
                        newRoleConfig = roleCfg,
                        newPetSizePx = petPx.toFloat(),
                        newCandidateTargets = candidates,
                        newActiveRoleCount = desiredRoles.size,
                    )
                roleLps[roleId]?.let { lp ->
                    val changed =
                        lp.width != update.third ||
                            lp.height != update.third ||
                            lp.flags != desiredFlags ||
                            lp.alpha != targetAlpha ||
                            lp.x != update.first ||
                            lp.y != update.second
                    if (changed) {
                        lp.width = update.third
                        lp.height = update.third
                        lp.flags = desiredFlags
                        lp.alpha = targetAlpha
                        lp.x = update.first
                        lp.y = update.second
                        existingView.alpha = lp.alpha
                        runCatching { wm.updateViewLayout(existingView, lp) }
                    }
                }
            }
        }
    }

    private fun removeRole(roleId: String) {
        val view = roleViews.remove(roleId)
        view?.stopLoop()
        view?.let { v -> runCatching { windowManager?.removeView(v) } }
        roleLps.remove(roleId)
        signalBus.removeRole(roleId)
    }

    private fun computeWindowFlags(touchPassthrough: Boolean): Int {
        val baseFlags =
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        return if (touchPassthrough) {
            baseFlags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        } else {
            baseFlags
        }
    }

    private fun createWindowLp(
        bounds: DesktopScreenBounds,
        petPx: Int,
        desiredFlags: Int,
        opacity: Float,
        spawnFractionX: Float,
    ): WindowManager.LayoutParams {
        val type =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            }
        return WindowManager.LayoutParams(
            petPx,
            petPx,
            type,
            desiredFlags,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            alpha = opacity.coerceIn(0.15f, 1.0f)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                fitInsetsTypes = 0
            }
            x = (bounds.flushMaxX(petPx.toFloat()) * spawnFractionX).roundToInt()
                .coerceIn(0, bounds.flushMaxX(petPx.toFloat()).roundToInt())
            y = bounds.flushBottom(petPx.toFloat()).roundToInt()
        }
    }

    override fun onDestroy() {
        dismissMiniMenu()
        roleViews.keys.toList().forEach { removeRole(it) }
        signalBus.clearAll()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = getSystemService(NotificationManager::class.java)
            val channel =
                NotificationChannel(
                    CHANNEL_ID,
                    "桌面 Shimeji 桌宠",
                    NotificationManager.IMPORTANCE_LOW,
                )
            mgr.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(touchPassthrough: Boolean = false): Notification {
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
                1,
                Intent(this, ShimejiDesktopService::class.java).setAction(ACTION_STOP),
                PendingIntent.FLAG_IMMUTABLE,
            )
        val builder =
            NotificationCompat
                .Builder(this, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.star_on)
                .setContentTitle("OC 桌宠正在手机桌面陪伴你")
                .setContentText(
                    if (touchPassthrough) "当前已开启点击穿透，点击下方按钮可恢复拖动" else "双击桌宠可打开动作菜单 · 支持抛掷粘墙与拥抱",
                ).setContentIntent(openIntent)
                .addAction(0, "收起桌宠", stopIntent)
                .setOngoing(true)
        if (touchPassthrough) {
            val unlockIntent =
                PendingIntent.getService(
                    this,
                    3,
                    Intent(this, ShimejiDesktopService::class.java).setAction(ACTION_DISABLE_PASSTHROUGH),
                    PendingIntent.FLAG_IMMUTABLE,
                )
            builder.addAction(0, "关闭穿透", unlockIntent)
        }
        return builder.build()
    }

    companion object {
        private const val CHANNEL_ID = "shimeji_desktop_pet"
        private const val NOTIFICATION_ID = 20481
        const val ACTION_STOP = "com.aistudio.occollection.STOP_SHIMEJI"
        const val ACTION_DISABLE_PASSTHROUGH = "com.aistudio.occollection.SHIMEJI_DISABLE_PASSTHROUGH"
        const val EXTRA_SIZE_DP = "size_dp"
        const val EXTRA_SPEED = "speed"
        const val EXTRA_PEEK_PROB = "peek_prob"
        const val EXTRA_SLEEP_PROB = "sleep_prob"
        const val EXTRA_CLIMB_PROB = "climb_prob"
        const val EXTRA_OPACITY = "opacity"
        const val EXTRA_PASSTHROUGH = "touch_passthrough"
        const val EXTRA_ROLE_A_ENABLED = "role_a_enabled"
        const val EXTRA_ROLE_B_ENABLED = "role_b_enabled"
        const val EXTRA_ROLE_C_ENABLED = "role_c_enabled"
        const val EXTRA_ROLE_D_ENABLED = "role_d_enabled"
        const val EXTRA_HUG_PROB = "hug_prob"
        const val EXTRA_POSE_LOCK_MODE = "pose_lock_mode"
        const val EXTRA_PER_ROLE_JSON = "per_role_json"
        const val EXTRA_EXTRA_ENABLED_ROLES = "extra_enabled_roles"
        const val EXTRA_ROLE_NAMES_JSON = "role_names_json"
        const val EXTRA_CUSTOM_IDLE_JSON = "custom_idle_json"
        const val EXTRA_RELOAD_ASSETS = "reload_assets"

        private fun encodeCustomIdleJson(list: List<CustomShimejiIdleAction>): String {
            if (list.isEmpty()) return "[]"
            val arr = JSONArray()
            list.forEach { a ->
                arr.put(
                    JSONObject().apply {
                        put("id", a.id)
                        put("name", a.name)
                        put("roleId", a.roleId)
                        put("frameCount", a.frameCount)
                    },
                )
            }
            return arr.toString()
        }

        private fun decodeCustomIdleJson(raw: String?): List<CustomShimejiIdleAction> {
            if (raw.isNullOrBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val id = obj.optString("id")
                        val name = obj.optString("name")
                        val roleId = obj.optString("roleId")
                        if (id.isNotBlank() && name.isNotBlank() && roleId.isNotBlank()) {
                            add(CustomShimejiIdleAction(id, name, roleId, obj.optInt("frameCount", 0)))
                        }
                    }
                }
            }.getOrDefault(emptyList())
        }

        private fun encodePerRoleJson(map: Map<String, ShimejiRoleConfig>): String {
            if (map.isEmpty()) return ""
            val root = JSONObject()
            map.forEach { (rid, cfg) ->
                root.put(
                    rid,
                    JSONObject().apply {
                        put("poseLockMode", cfg.poseLockMode)
                        put("sizeDp", cfg.sizeDp.toDouble())
                        put("opacity", cfg.opacity.toDouble())
                    },
                )
            }
            return root.toString()
        }

        private fun decodePerRoleJson(
            raw: String?,
            defLock: String,
            defSize: Float,
            defOpacity: Float,
        ): Map<String, ShimejiRoleConfig> {
            if (raw.isNullOrBlank()) return emptyMap()
            return runCatching {
                val root = JSONObject(raw)
                val out = HashMap<String, ShimejiRoleConfig>()
                root.keys().forEach { rid ->
                    val obj = root.optJSONObject(rid) ?: return@forEach
                    out[rid] =
                        ShimejiRoleConfig(
                            poseLockMode = obj.optString("poseLockMode", defLock).ifBlank { "FREE" },
                            sizeDp = obj.optDouble("sizeDp", defSize.toDouble()).toFloat().coerceIn(52f, 180f),
                            opacity = obj.optDouble("opacity", defOpacity.toDouble()).toFloat().coerceIn(0.15f, 1.0f),
                        )
                }
                out
            }.getOrDefault(emptyMap())
        }

        fun startOrUpdate(
            context: Context,
            settings: ShimejiSettings,
            reloadAssets: Boolean = false,
            roleCustomNames: Map<String, String> = ShimejiRoleIds.currentCustomNames(),
            customIdleActions: List<CustomShimejiIdleAction> = emptyList(),
        ) {
            if (!Settings.canDrawOverlays(context)) return
            val namesJson =
                JSONObject().apply {
                    roleCustomNames.forEach { (k, v) -> put(k, v) }
                }.toString()
            val intent =
                Intent(context, ShimejiDesktopService::class.java).apply {
                    putExtra(EXTRA_SIZE_DP, settings.sizeDp)
                    putExtra(EXTRA_SPEED, settings.speedMultiplier)
                    putExtra(EXTRA_PEEK_PROB, settings.peekProbability)
                    putExtra(EXTRA_SLEEP_PROB, settings.sleepProbability)
                    putExtra(EXTRA_CLIMB_PROB, settings.climbProbability)
                    putExtra(EXTRA_OPACITY, settings.opacity)
                    putExtra(EXTRA_PASSTHROUGH, settings.touchPassthrough)
                    putExtra(EXTRA_ROLE_A_ENABLED, settings.roleAEnabled)
                    putExtra(EXTRA_ROLE_B_ENABLED, settings.roleBEnabled)
                    putExtra(EXTRA_ROLE_C_ENABLED, settings.roleCEnabled)
                    putExtra(EXTRA_ROLE_D_ENABLED, settings.roleDEnabled)
                    putExtra(EXTRA_HUG_PROB, settings.hugProbability)
                    putExtra(EXTRA_POSE_LOCK_MODE, settings.poseLockMode)
                    putExtra(EXTRA_PER_ROLE_JSON, encodePerRoleJson(settings.perRoleConfigs))
                    putStringArrayListExtra(EXTRA_EXTRA_ENABLED_ROLES, ArrayList(settings.extraEnabledRoles))
                    putExtra(EXTRA_ROLE_NAMES_JSON, namesJson)
                    putExtra(EXTRA_CUSTOM_IDLE_JSON, encodeCustomIdleJson(customIdleActions))
                    putExtra(EXTRA_RELOAD_ASSETS, reloadAssets)
                }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, ShimejiDesktopService::class.java))
        }
    }
}

private class ShimejiFloatingView(
    context: Context,
    private val roleId: String,
    initialCandidateTargets: List<String>,
    initialActiveRoleCount: Int,
    spawnFractionX: Float,
    private var petSizePx: Float,
    private var settings: ShimejiSettings,
    private var roleConfig: ShimejiRoleConfig,
    private val signalBus: ShimejiSignalBus,
    private val coordinator: ShimejiDuoCoordinator,
    private val onUpdateWindow: (Int, Int, Int, Int) -> Unit,
    private val onDoubleTap: (String, Float, Float, Float) -> Unit,
) : View(context) {
    private val frameRepo = ShimejiFrameRepositoryCache.get(context, roleId)
    private val stepper = ShimejiStepper()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val strokePaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            color = Color.parseColor("#2B2238")
        }
    private val dstRect = RectF()

    private var candidateTargetRoleIds: List<String> = initialCandidateTargets
    private var activeRoleCount: Int = initialActiveRoleCount

    private var cachedBounds = resolveScreenBounds(context)
    private var lastWinX = Int.MIN_VALUE
    private var lastWinY = Int.MIN_VALUE
    private var lastWinW = -1
    private var lastWinH = -1

    private var lastDrawAnim: ShimejiAnimState? = null
    private var lastDrawFrame = -1
    private var lastDrawFacing = false
    private var lastDrawAnchor: ShimejiAnchor? = null
    private var lastDrawPartner: String? = null
    private var lastHidden = false
    private var lastSnapX = Float.NaN
    private var lastSnapY = Float.NaN
    private var lastSnapAnchor: ShimejiAnchor? = null
    private var lastSnapAnim: ShimejiAnimState? = null

    private var running = true
    private var lastTickNs = System.nanoTime()
    private var dragStartRawX = 0f
    private var dragStartRawY = 0f
    private var dragStartX = 0f
    private var dragStartY = 0f
    private var dragStartAnchor = ShimejiAnchor.FLOOR
    private var dragStartAnim = ShimejiAnimState.STAND
    private var downTimeMs = 0L
    private var lastTapUpMs = 0L
    private var lastTapUpX = 0f
    private var lastTapUpY = 0f
    private var velocityTracker: VelocityTracker? = null

    private var sim =
        cachedBounds.let { b ->
            val floor = b.flushBottom(petSizePx)
            val mx = (b.flushMaxX(petSizePx) * spawnFractionX).coerceIn(b.flushMinX(), b.flushMaxX(petSizePx))
            ShimejiSimulationState(
                xPx = mx,
                yPx = floor,
                animState = ShimejiAnimState.APPEAR,
                anchor = ShimejiAnchor.FLOOR,
                justAppeared = true,
            )
        }

    private fun pushWindowIfChanged(
        x: Int,
        y: Int,
        w: Int,
        h: Int,
    ) {
        if (x != lastWinX || y != lastWinY || w != lastWinW || h != lastWinH) {
            lastWinX = x
            lastWinY = y
            lastWinW = w
            lastWinH = h
            onUpdateWindow(x, y, w, h)
        }
    }

    private fun syncVisualWindow() {
        val isCombinedHug = sim.isHugRenderer && sim.animState == ShimejiAnimState.HUG
        val targetDim = if (isCombinedHug) (petSizePx * 1.18f).roundToInt() else petSizePx.roundToInt()
        val bounds = cachedBounds
        val tx =
            if (isCombinedHug) {
                (sim.xPx - petSizePx * 0.09f).coerceIn(0f, (bounds.widthPx - targetDim).coerceAtLeast(0f)).roundToInt()
            } else {
                sim.xPx.roundToInt()
            }
        val ty =
            if (isCombinedHug) {
                (bounds.heightPx - targetDim).coerceAtLeast(0f).roundToInt()
            } else {
                sim.yPx.roundToInt()
            }
        pushWindowIfChanged(tx, ty, targetDim, targetDim)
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

                // Poll ONLY signals addressed specifically to this roleId
                val incoming = signalBus.pollNextFor(roleId)
                if (incoming != null) {
                    val prev = sim
                    sim = stepper.applyIncomingSignal(sim, incoming, bottomFloor, isPrimaryHugRenderer = false)
                    if (incoming.type == ShimejiSignalType.CANCEL_INTERACTION) {
                        signalBus.releasePairFor(roleId)
                    } else if (incoming.type == ShimejiSignalType.REQUEST_HUG &&
                        prev.animState == sim.animState &&
                        sim.partnerRoleId != incoming.fromRoleId
                    ) {
                        signalBus.send(
                            fromRoleId = roleId,
                            targetRoleId = incoming.fromRoleId,
                            type = ShimejiSignalType.CANCEL_INTERACTION,
                        )
                    }
                }

                // Every free role can bidirectionally initiate toward another free role
                if (candidateTargetRoleIds.isNotEmpty() && roleConfig.poseLockMode == ShimejiPoseLockModes.FREE) {
                    val chosenTarget =
                        coordinator.tickInitiatorCheck(
                            dt = dt,
                            initiatorRoleId = roleId,
                            candidateTargetRoleIds = candidateTargetRoleIds,
                            activeRoleCount = activeRoleCount,
                            hugProbability = settings.hugProbability,
                            minDistancePx = petSizePx * 0.55f,
                            maxDistancePx = maxX.coerceAtLeast(petSizePx * 2f),
                        )
                    if (chosenTarget != null) {
                        val partnerSnap = signalBus.getSnapshot(chosenTarget)
                        sim =
                            sim.copy(
                                animState = ShimejiAnimState.INTERACT_WAIT,
                                partnerRoleId = chosenTarget,
                                interactTargetX = partnerSnap?.xPx ?: sim.xPx,
                                interactTargetY = bottomFloor,
                                facingRight = (partnerSnap?.xPx ?: sim.xPx) >= sim.xPx,
                                isHugRenderer = true,
                                hideForCombinedHug = false,
                                pendingAction = ShimejiPendingAction.NONE,
                                frameIndex = 0,
                                cycleCount = 0,
                                stateTimerSec = 0f,
                            )
                    }
                }

                val prevState = sim.animState
                val prevPartner = sim.partnerRoleId
                val perRoleSettings =
                    settings.copy(
                        poseLockMode = roleConfig.poseLockMode,
                        sizeDp = roleConfig.sizeDp,
                        opacity = roleConfig.opacity,
                    )
                val customIds = frameRepo.getAvailableCustomIdleIds()
                sim =
                    stepper.step(
                        sim = sim,
                        dt = dt,
                        cfg = perRoleSettings,
                        maxX = maxX,
                        topSafeMargin = topMargin,
                        bottomSafeFloor = bottomFloor,
                        minX = minX,
                        loadedFrameCountFor = { st ->
                            when (st) {
                                ShimejiAnimState.HUG -> frameRepo.getPairHugFrames(sim.partnerRoleId).size
                                ShimejiAnimState.INTERACT_WAIT -> frameRepo.getPairPhaseFrames(sim.partnerRoleId, "wait", st).size
                                ShimejiAnimState.APPROACH_TARGET ->
                                    frameRepo.getSpriteFrames(ShimejiAnimState.WALK).ifEmpty {
                                        frameRepo.getSpriteFrames(ShimejiAnimState.APPROACH_TARGET)
                                    }.size
                                else -> frameRepo.getSpriteFrames(st).size
                            }
                        },
                        customIdleActionIds = customIds,
                        customIdleFrameCountFor = { cid -> frameRepo.getCustomIdleFrames(cid).size },
                    )

                if (prevState == ShimejiAnimState.APPROACH_TARGET &&
                    sim.animState == ShimejiAnimState.HUG &&
                    sim.partnerRoleId != null
                ) {
                    signalBus.send(
                        fromRoleId = roleId,
                        targetRoleId = sim.partnerRoleId!!,
                        type = ShimejiSignalType.ARRIVED_FOR_HUG,
                        targetX = sim.xPx,
                        targetY = sim.yPx,
                    )
                }

                if (prevPartner != null && sim.partnerRoleId == null) {
                    signalBus.releasePairFor(roleId)
                }

                // Throttle synchronized snapshot writes to reduce lock contention with 4-8 roles
                if (lastSnapX.isNaN() ||
                    kotlin.math.abs(sim.xPx - lastSnapX) > 1.5f ||
                    kotlin.math.abs(sim.yPx - lastSnapY) > 1.5f ||
                    sim.anchor != lastSnapAnchor ||
                    sim.animState != lastSnapAnim
                ) {
                    lastSnapX = sim.xPx
                    lastSnapY = sim.yPx
                    lastSnapAnchor = sim.anchor
                    lastSnapAnim = sim.animState
                    signalBus.updateSnapshot(
                        ShimejiRoleSnapshot(
                            roleId = roleId,
                            xPx = sim.xPx,
                            yPx = sim.yPx,
                            anchor = sim.anchor,
                            animState = sim.animState,
                        ),
                    )
                }

                val shouldHide = sim.hideForCombinedHug
                if (shouldHide != lastHidden) {
                    lastHidden = shouldHide
                    visibility = if (shouldHide) GONE else VISIBLE
                }

                if (!shouldHide) {
                    syncVisualWindow()
                    if (sim.animState != lastDrawAnim ||
                        sim.frameIndex != lastDrawFrame ||
                        sim.facingRight != lastDrawFacing ||
                        sim.anchor != lastDrawAnchor ||
                        sim.partnerRoleId != lastDrawPartner
                    ) {
                        lastDrawAnim = sim.animState
                        lastDrawFrame = sim.frameIndex
                        lastDrawFacing = sim.facingRight
                        lastDrawAnchor = sim.anchor
                        lastDrawPartner = sim.partnerRoleId
                        invalidate()
                    }
                }

                // Thermal adaptive pacing: 60fps drag/physics, 30fps moving, ~8fps static/sleeping
                val delayMs =
                    when {
                        sim.anchor == ShimejiAnchor.DRAGGED ||
                            sim.anchor == ShimejiAnchor.AIRBORNE ||
                            sim.animState == ShimejiAnimState.APPROACH_TARGET -> 16L
                        sim.animState == ShimejiAnimState.SLEEP ||
                            sim.animState == ShimejiAnimState.SIT ||
                            sim.animState == ShimejiAnimState.PEEK_SIDE ||
                            sim.animState == ShimejiAnimState.PEEK_BOTTOM ||
                            sim.animState == ShimejiAnimState.HANG_IDLE ||
                            sim.animState == ShimejiAnimState.INTERACT_WAIT -> 120L
                        else -> 33L
                    }
                postDelayed(this, delayMs)
            }
        }

    init {
        post(ticker)
    }

    override fun onConfigurationChanged(newConfig: Configuration?) {
        super.onConfigurationChanged(newConfig)
        cachedBounds = resolveScreenBounds(context)
    }

    fun updateSettings(
        newSettings: ShimejiSettings,
        newRoleConfig: ShimejiRoleConfig,
        newPetSizePx: Float,
        newCandidateTargets: List<String>,
        newActiveRoleCount: Int,
    ): Triple<Int, Int, Int> {
        settings = newSettings
        roleConfig = newRoleConfig
        petSizePx = newPetSizePx
        candidateTargetRoleIds = newCandidateTargets
        activeRoleCount = newActiveRoleCount
        alpha = newRoleConfig.opacity.coerceIn(0.15f, 1.0f)
        // Reuse cachedBounds during slider drags to avoid WindowManager IPC thrashing
        val b = cachedBounds
        val clampedX =
            when (sim.anchor) {
                ShimejiAnchor.LEFT_WALL -> b.flushMinX()
                ShimejiAnchor.RIGHT_WALL -> b.flushMaxX(petSizePx)
                else -> sim.xPx.coerceIn(b.flushMinX(), b.flushMaxX(petSizePx))
            }
        val clampedY =
            when (sim.anchor) {
                ShimejiAnchor.FLOOR -> b.flushBottom(petSizePx)
                ShimejiAnchor.CEILING -> b.flushTop()
                else -> sim.yPx.coerceIn(b.flushTop(), b.flushBottom(petSizePx))
            }
        sim = sim.copy(xPx = clampedX, yPx = clampedY)
        val isCombinedHug = sim.isHugRenderer && sim.animState == ShimejiAnimState.HUG
        val targetDim = if (isCombinedHug) (petSizePx * 1.18f).roundToInt() else petSizePx.roundToInt()
        lastWinX = clampedX.roundToInt()
        lastWinY = clampedY.roundToInt()
        lastWinW = targetDim
        lastWinH = targetDim
        lastDrawFrame = -1
        invalidate()
        return Triple(lastWinX, lastWinY, targetDim)
    }

    fun triggerAction(actionMode: String) {
        val b = cachedBounds
        sim =
            stepper.triggerMenuAction(
                current = sim,
                actionMode = actionMode,
                minX = b.flushMinX(),
                maxX = b.flushMaxX(petSizePx),
                topSafeMargin = b.flushTop(),
                bottomSafeFloor = b.flushBottom(petSizePx),
            )
        syncVisualWindow()
        lastDrawFrame = -1
        invalidate()
    }

    fun forceWaitForHug(targetX: Float, floorY: Float, partnerId: String) {
        sim =
            sim.copy(
                anchor = ShimejiAnchor.FLOOR,
                yPx = floorY,
                animState = ShimejiAnimState.INTERACT_WAIT,
                partnerRoleId = partnerId,
                interactTargetX = targetX,
                interactTargetY = floorY,
                isHugRenderer = true,
                hideForCombinedHug = false,
                pendingAction = ShimejiPendingAction.NONE,
                frameIndex = 0,
                cycleCount = 0,
                stateTimerSec = 0f,
            )
        syncVisualWindow()
        invalidate()
    }

    fun stopLoop() {
        running = false
        removeCallbacks(ticker)
        velocityTracker?.recycle()
        velocityTracker = null
    }

    private fun trackAbsoluteMotion(event: MotionEvent) {
        val vt = velocityTracker ?: VelocityTracker.obtain().also { velocityTracker = it }
        val rawEvent = MotionEvent.obtain(event)
        rawEvent.setLocation(event.rawX, event.rawY)
        vt.addMovement(rawEvent)
        rawEvent.recycle()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (settings.touchPassthrough) return false
        val bounds = cachedBounds
        val density = bounds.density
        val minX = bounds.flushMinX()
        val maxX = bounds.flushMaxX(petSizePx)
        val topMargin = bounds.flushTop()
        val bottomFloor = bounds.flushBottom(petSizePx)
        val arenaH = (bottomFloor - topMargin).coerceAtLeast(100f)

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                velocityTracker?.recycle()
                velocityTracker = VelocityTracker.obtain()
                trackAbsoluteMotion(event)
                downTimeMs = SystemClock.uptimeMillis()
                dragStartRawX = event.rawX
                dragStartRawY = event.rawY
                dragStartX = sim.xPx
                dragStartY = sim.yPx
                dragStartAnchor = sim.anchor
                dragStartAnim = sim.animState
                val partner = sim.partnerRoleId
                if (partner != null) {
                    signalBus.send(
                        fromRoleId = roleId,
                        targetRoleId = partner,
                        type = ShimejiSignalType.CANCEL_INTERACTION,
                    )
                    signalBus.releasePairFor(roleId)
                }
                sim =
                    sim.copy(
                        anchor = ShimejiAnchor.DRAGGED,
                        animState = ShimejiAnimState.PICK_UP,
                        vx = 0f,
                        vy = 0f,
                        partnerRoleId = null,
                        hideForCombinedHug = false,
                        isHugRenderer = false,
                        frameIndex = 0,
                        stateTimerSec = 0f,
                    )
                syncVisualWindow()
                invalidate()
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                trackAbsoluteMotion(event)
                val dx = event.rawX - dragStartRawX
                val dy = event.rawY - dragStartRawY
                val nextX = (dragStartX + dx).coerceIn(minX, maxX)
                val nextY = (dragStartY + dy).coerceIn(topMargin, bottomFloor)
                val movedX = nextX - sim.xPx
                sim =
                    sim.copy(
                        xPx = nextX,
                        yPx = nextY,
                        facingRight = if (movedX > 1.5f) true else if (movedX < -1.5f) false else sim.facingRight,
                    )
                syncVisualWindow()
                return true
            }
            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_CANCEL,
            -> {
                trackAbsoluteMotion(event)
                val vt = velocityTracker
                vt?.computeCurrentVelocity(1000, 4200f)
                val rawVx = vt?.xVelocity ?: 0f
                val rawVy = vt?.yVelocity ?: 0f
                vt?.recycle()
                velocityTracker = null

                val nowMs = SystemClock.uptimeMillis()
                val travel = hypot((event.rawX - dragStartRawX).toDouble(), (event.rawY - dragStartRawY).toDouble())
                val isQuickTap = event.actionMasked == MotionEvent.ACTION_UP && (nowMs - downTimeMs) < 300L && travel < 14f * density
                if (isQuickTap) {
                    val dtTap = nowMs - lastTapUpMs
                    val distPrev = hypot((event.rawX - lastTapUpX).toDouble(), (event.rawY - lastTapUpY).toDouble())
                    sim =
                        sim.copy(
                            anchor = dragStartAnchor,
                            animState = dragStartAnim,
                            xPx = dragStartX.coerceIn(minX, maxX),
                            yPx = dragStartY.coerceIn(topMargin, bottomFloor),
                            vx = 0f,
                            vy = 0f,
                        )
                    syncVisualWindow()
                    invalidate()
                    if (dtTap in 1L..340L && distPrev < 42f * density) {
                        lastTapUpMs = 0L
                        onDoubleTap(roleId, sim.xPx, sim.yPx, petSizePx)
                    } else {
                        lastTapUpMs = nowMs
                        lastTapUpX = event.rawX
                        lastTapUpY = event.rawY
                    }
                    return true
                }

                val snapDist = 48f * density
                val topWallDeadzone = ShimejiEdgeDebounce.TOP_CORNER_WALL_DEADZONE_PX * density
                val isNearLeftWall = sim.xPx <= minX + snapDist
                val isNearRightWall = sim.xPx >= maxX - snapDist
                val isNearCeiling = sim.yPx <= topMargin + snapDist
                val isNearFloor = sim.yPx >= bottomFloor - 36f * density
                val allowWallSnap = sim.yPx >= topMargin + topWallDeadzone

                val hasFling = kotlin.math.hypot(rawVx.toDouble(), rawVy.toDouble()) > 220.0
                val isThrownLeft = rawVx < -260f
                val isThrownRight = rawVx > 260f
                val isThrownUp = rawVy < -260f

                sim =
                    when {
                        isNearCeiling -> {
                            val cornerPad = maxOf(24f, ShimejiEdgeDebounce.CEILING_CORNER_PAD_PX) * density
                            val safeX =
                                if (maxX > minX + cornerPad * 2f) {
                                    sim.xPx.coerceIn(minX + cornerPad, maxX - cornerPad)
                                } else {
                                    (minX + maxX) * 0.5f
                                }
                            val safeFacingRight =
                                when {
                                    sim.xPx >= maxX - snapDist -> false
                                    sim.xPx <= minX + snapDist -> true
                                    else -> rawVx >= 0f
                                }
                            ShimejiEdgeDebounce.onAnchorChanged(
                                sim.copy(
                                    animState = ShimejiAnimState.HANG_CLIMB,
                                    facingRight = safeFacingRight,
                                    xPx = safeX,
                                    yPx = topMargin,
                                    vx = 0f,
                                    vy = 0f,
                                    wallLatchCooldownSec = 0.55f,
                                    frameIndex = 0,
                                    cycleCount = 0,
                                    stateTimerSec = 0f,
                                ),
                                newAnchor = ShimejiAnchor.CEILING,
                            )
                        }
                        isNearLeftWall && !isNearFloor && allowWallSnap ->
                            ShimejiEdgeDebounce.onAnchorChanged(
                                sim.copy(
                                    animState = ShimejiAnimState.WALL_CLIMB,
                                    facingRight = false,
                                    xPx = minX,
                                    vx = 0f,
                                    vy = 0f,
                                    frameIndex = 0,
                                    cycleCount = 0,
                                    stateTimerSec = 0f,
                                ),
                                newAnchor = ShimejiAnchor.LEFT_WALL,
                            )
                        isNearRightWall && !isNearFloor && allowWallSnap ->
                            ShimejiEdgeDebounce.onAnchorChanged(
                                sim.copy(
                                    animState = ShimejiAnimState.WALL_CLIMB,
                                    facingRight = true,
                                    xPx = maxX,
                                    vx = 0f,
                                    vy = 0f,
                                    frameIndex = 0,
                                    cycleCount = 0,
                                    stateTimerSec = 0f,
                                ),
                                newAnchor = ShimejiAnchor.RIGHT_WALL,
                            )
                        hasFling && (isThrownUp || isThrownLeft || isThrownRight) -> {
                            val heightFromTop = (sim.yPx - topMargin).coerceAtLeast(100f)
                            val boostVy =
                                if (isThrownUp) {
                                    val minCeilVy = -sqrt(2f * ShimejiStepper.GRAVITY * (heightFromTop * 0.95f))
                                    minOf(rawVy * 1.25f, minCeilVy).coerceIn(-3200f, -650f)
                                } else {
                                    (rawVy * 1.1f).coerceIn(-2200f, 900f)
                                }
                            val boostVx =
                                when {
                                    isThrownLeft -> minOf(rawVx * 1.25f, -720f).coerceIn(-2400f, -350f)
                                    isThrownRight -> maxOf(rawVx * 1.25f, 720f).coerceIn(350f, 2400f)
                                    else -> (rawVx * 1.0f).coerceIn(-1600f, 1600f)
                                }
                            sim.copy(
                                anchor = ShimejiAnchor.AIRBORNE,
                                animState = if (boostVy < 0f) ShimejiAnimState.JUMP else ShimejiAnimState.FALL,
                                vx = boostVx,
                                vy = boostVy,
                                facingRight = if (boostVx > 20f) true else if (boostVx < -20f) false else sim.facingRight,
                                frameIndex = 0,
                                cycleCount = 0,
                                stateTimerSec = 0f,
                            )
                        }
                        isNearFloor ->
                            sim.copy(
                                anchor = ShimejiAnchor.FLOOR,
                                animState = ShimejiAnimState.LAND,
                                yPx = bottomFloor,
                                vx = 0f,
                                vy = 0f,
                                frameIndex = 0,
                                cycleCount = 0,
                                stateTimerSec = 0f,
                            )
                        else -> {
                            val flingVx = rawVx.coerceIn(-1400f, 1400f)
                            val flingVy = rawVy.coerceIn(-sqrt(2f * ShimejiStepper.GRAVITY * arenaH), 1200f)
                            sim.copy(
                                anchor = ShimejiAnchor.AIRBORNE,
                                animState = if (flingVy < 0f) ShimejiAnimState.JUMP else ShimejiAnimState.FALL,
                                vx = flingVx,
                                vy = flingVy,
                                facingRight = if (flingVx > 20f) true else if (flingVx < -20f) false else sim.facingRight,
                                frameIndex = 0,
                                cycleCount = 0,
                                stateTimerSec = 0f,
                            )
                        }
                    }
                syncVisualWindow()
                invalidate()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val vw = width.toFloat().coerceAtLeast(1f)
        val vh = height.toFloat().coerceAtLeast(1f)
        val isOnLeftEdge = sim.xPx <= cachedBounds.widthPx * 0.5f

        val frames =
            when {
                sim.animState == ShimejiAnimState.HUG -> frameRepo.getPairHugFrames(sim.partnerRoleId)
                sim.animState == ShimejiAnimState.INTERACT_WAIT -> frameRepo.getPairPhaseFrames(sim.partnerRoleId, "wait", ShimejiAnimState.INTERACT_WAIT)
                sim.animState == ShimejiAnimState.APPROACH_TARGET ->
                    frameRepo.getSpriteFrames(ShimejiAnimState.WALK).ifEmpty {
                        frameRepo.getSpriteFrames(ShimejiAnimState.APPROACH_TARGET)
                    }
                sim.animState == ShimejiAnimState.STAND && !sim.activeCustomIdleId.isNullOrBlank() ->
                    frameRepo.getCustomIdleFrames(sim.activeCustomIdleId).ifEmpty { frameRepo.getSpriteFrames(sim.animState) }
                else -> frameRepo.getSpriteFrames(sim.animState)
            }
        if (frames.isNotEmpty()) {
            val sprite = frames[sim.frameIndex % frames.size]
            val bmp = sprite.bitmap
            val rect = sprite.contentRect
            val mirror = sim.facingRight && sim.animState != ShimejiAnimState.HUG
            val placement =
                computeFlushSpritePlacement(
                    viewW = vw,
                    viewH = vh,
                    bmpW = bmp.width,
                    bmpH = bmp.height,
                    contentLeft = rect.left,
                    contentTop = rect.top,
                    contentRight = rect.right,
                    contentBottom = rect.bottom,
                    facingRight = mirror,
                    anchor = sim.anchor,
                    animState = sim.animState,
                    isOnLeftEdge = isOnLeftEdge,
                )
            canvas.save()
            if (mirror) {
                val midX = placement.left + placement.width * 0.5f
                val midY = placement.top + placement.height * 0.5f
                canvas.scale(-1f, 1f, midX, midY)
            }
            dstRect.set(
                placement.left,
                placement.top,
                placement.left + placement.width,
                placement.top + placement.height,
            )
            canvas.drawBitmap(bmp, null, dstRect, paint)
            canvas.restore()
        } else {
            val cx = vw / 2f
            val cy = vh / 2f
            canvas.save()
            if (sim.facingRight) {
                canvas.scale(-1f, 1f, cx, cy)
            }
            drawProceduralDesktopChibi(canvas, cx, cy, vw.coerceAtMost(vh) * 0.34f)
            canvas.restore()
        }
    }

    private fun drawProceduralDesktopChibi(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        r: Float,
    ) {
        val wave = sin((sim.frameIndex.toFloat() / sim.animState.frameCount.coerceAtLeast(1)) * 2f * PI).toFloat()
        paint.color = Color.parseColor("#2A2F42")
        canvas.drawCircle(cx - r * 0.45f, cy - r * 0.56f, r * 0.28f, paint)
        canvas.drawCircle(cx + r * 0.45f, cy - r * 0.56f, r * 0.28f, paint)

        paint.color = Color.parseColor("#FFE4D8")
        canvas.drawCircle(cx, cy, r * 0.76f, paint)

        paint.color = Color.parseColor("#222634")
        dstRect.set(cx - r * 0.80f, cy - r * 0.86f, cx + r * 0.80f, cy + r * 0.20f)
        canvas.drawArc(dstRect, 180f, 180f, true, paint)
        paint.color = Color.parseColor("#3B82F6")
        canvas.drawCircle(cx - r * 0.22f, cy - r * 0.46f, r * 0.11f, paint)

        paint.color = Color.parseColor("#1D2335")
        if (sim.animState == ShimejiAnimState.SLEEP) {
            strokePaint.strokeWidth = r * 0.08f
            canvas.drawLine(cx - r * 0.36f, cy + r * 0.04f, cx - r * 0.14f, cy + r * 0.04f, strokePaint)
            canvas.drawLine(cx + r * 0.14f, cy + r * 0.04f, cx + r * 0.36f, cy + r * 0.04f, strokePaint)
        } else {
            canvas.drawCircle(cx - r * 0.25f, cy + r * 0.04f, r * 0.11f, paint)
            canvas.drawCircle(cx + r * 0.25f, cy + r * 0.04f, r * 0.11f, paint)
        }

        if (sim.animState == ShimejiAnimState.IDLE_SPIN) {
            strokePaint.color = Color.parseColor("#3B82F6")
            strokePaint.strokeWidth = r * 0.14f
            val dx = cos(wave * 1.4).toFloat() * r * 0.65f
            val dy = sin(wave * 1.4).toFloat() * r * 0.65f
            canvas.drawLine(cx - r * 0.5f - dx, cy - dy, cx - r * 0.5f + dx, cy + dy, strokePaint)
        }
    }
}
