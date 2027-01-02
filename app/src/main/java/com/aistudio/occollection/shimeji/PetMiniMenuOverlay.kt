package com.aistudio.occollection.shimeji

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import com.aistudio.occollection.core.model.CustomShimejiIdleAction
import com.aistudio.occollection.core.model.ShimejiSettings
import com.aistudio.occollection.core.model.SingingPetSettings
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Available pose/action modes for the Shimeji double-tap mini-menu.
 * Each mode can be applied independently per role.
 */
object ShimejiPoseLockModes {
    const val FREE = "FREE"
    const val APPEAR = "APPEAR"
    const val WALK = "WALK"
    const val SIT = "SIT"
    const val PEEK_SIDE = "PEEK_SIDE"
    const val PEEK_BOTTOM = "PEEK_BOTTOM"
    const val HANG = "HANG"
    const val IDLE_SPIN = "IDLE_SPIN"
    const val SLEEP = "SLEEP"
    const val SIT_SWING_LEGS = "SIT_SWING_LEGS"
    const val CUSTOM_PREFIX = "CUSTOM:"

    fun customMode(id: String): String = "$CUSTOM_PREFIX$id"

    fun parseCustomId(mode: String?): String? =
        mode
            ?.takeIf { it.startsWith(CUSTOM_PREFIX) }
            ?.removePrefix(CUSTOM_PREFIX)
            ?.takeIf { it.isNotBlank() }

    val allOptions: List<Pair<String, String>> =
        listOf(
            FREE to "自由活动",
            APPEAR to "出场",
            WALK to "走动",
            PEEK_SIDE to "侧边探头",
            HANG to "悬挂",
            SLEEP to "睡觉",
            SIT to "坐下",
            SIT_SWING_LEGS to "坐下晃腿",
            IDLE_SPIN to "转棍子",
            PEEK_BOTTOM to "下方探头",
        )
}

internal object PetMenuPalette {
    val InkBlack = Color.parseColor("#111827")
    val CreamBody = Color.parseColor("#FFFDF5")
    val HeaderPink = Color.parseColor("#F9A8D4")
    val HeaderSky = Color.parseColor("#7DD3FC")
    val ActiveYellow = Color.parseColor("#FFE600")
    val ActiveMint = Color.parseColor("#86EFAC")
    val DangerPink = Color.parseColor("#FF2E93")
    val ChipNeutral = Color.parseColor("#F3F4F6")
    val DropdownBg = Color.parseColor("#FFFFFF")
    val TextDark = Color.parseColor("#111827")
    val TextMuted = Color.parseColor("#4B5563")
    val TextWhite = Color.parseColor("#FFFFFF")
}

internal fun computeMiniMenuPosition(
    anchorX: Float,
    anchorY: Float,
    anchorSizePx: Float,
    menuW: Int,
    menuH: Int,
    bounds: DesktopScreenBounds,
): Pair<Int, Int> {
    val pad = (8f * bounds.density).roundToInt()
    val minX = bounds.leftInsetPx.roundToInt() + pad
    val maxX = (bounds.widthPx - bounds.rightInsetPx).roundToInt() - menuW - pad
    val minY = bounds.topInsetPx.roundToInt() + pad
    val maxY = (bounds.heightPx - bounds.bottomInsetPx).roundToInt() - menuH - pad

    val preferCenterX = (anchorX + anchorSizePx * 0.5f - menuW * 0.5f).roundToInt()
    val spaceAbove = anchorY - minY
    val rawY =
        if (spaceAbove >= menuH + pad) {
            (anchorY - menuH - pad).roundToInt()
        } else {
            (anchorY + anchorSizePx + pad).roundToInt()
        }

    val clampedX = if (maxX >= minX) preferCenterX.coerceIn(minX, maxX) else minX
    val clampedY = if (maxY >= minY) rawY.coerceIn(minY, maxY) else minY
    return clampedX to clampedY
}

private fun Context.dp(value: Float): Int = (value * resources.displayMetrics.density).roundToInt()

private fun buildHardShadowBox(
    context: Context,
    fillColor: Int,
    borderDp: Float = 2.5f,
    shadowDp: Float = 4f,
    radiusDp: Float = 10f,
): Drawable {
    val strokePx = context.dp(borderDp)
    val shadowPx = context.dp(shadowDp)
    val radPx = context.dp(radiusDp).toFloat()

    val shadow =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radPx
            setColor(PetMenuPalette.InkBlack)
        }
    val face =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radPx
            setColor(fillColor)
            setStroke(strokePx, PetMenuPalette.InkBlack)
        }
    return LayerDrawable(arrayOf(shadow, face)).apply {
        setLayerInset(0, shadowPx, shadowPx, 0, 0)
        setLayerInset(1, 0, 0, shadowPx, shadowPx)
    }
}

private fun buildFlatBorderBox(
    context: Context,
    fillColor: Int,
    borderDp: Float = 2f,
    radiusDp: Float = 8f,
): Drawable =
    GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = context.dp(radiusDp).toFloat()
        setColor(fillColor)
        setStroke(context.dp(borderDp), PetMenuPalette.InkBlack)
    }

private fun makeChipButton(
    context: Context,
    label: String,
    fillColor: Int,
    textColor: Int = PetMenuPalette.TextDark,
    minHeightDp: Float = 38f,
    onClick: () -> Unit,
): TextView =
    TextView(context).apply {
        text = label
        textSize = 11.5f
        setTextColor(textColor)
        typeface = Typeface.DEFAULT_BOLD
        gravity = Gravity.CENTER
        minHeight = context.dp(minHeightDp)
        maxLines = 1
        setPadding(context.dp(6f), context.dp(4f), context.dp(6f), context.dp(4f))
        background = buildFlatBorderBox(context, fillColor, borderDp = 2f, radiusDp = 8f)
        setOnClickListener { onClick() }
    }

private fun buildRetroMenuRoot(
    context: Context,
    title: String,
    headerColor: Int,
    onDragMenu: (dx: Int, dy: Int) -> Unit = { _, _ -> },
    onDismiss: () -> Unit,
): Pair<LinearLayout, LinearLayout> {
    val root =
        LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = buildHardShadowBox(context, PetMenuPalette.CreamBody)
            setPadding(0, 0, context.dp(4f), context.dp(4f))
        }

    val titleBar =
        LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(context.dp(10f), context.dp(6f), context.dp(6f), context.dp(6f))
            background =
                GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    val r = context.dp(8f).toFloat()
                    cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
                    setColor(headerColor)
                    setStroke(context.dp(2f), PetMenuPalette.InkBlack)
                }
        }

    val titleText =
        TextView(context).apply {
            text = title
            textSize = 13f
            setTextColor(PetMenuPalette.TextDark)
            typeface = Typeface.DEFAULT_BOLD
            maxLines = 1
        }
    titleBar.addView(
        titleText,
        LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f),
    )

    val closeBtn =
        TextView(context).apply {
            text = "×"
            textSize = 15f
            setTextColor(PetMenuPalette.TextDark)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            minWidth = context.dp(34f)
            minHeight = context.dp(30f)
            background = buildFlatBorderBox(context, PetMenuPalette.ActiveYellow, borderDp = 2f, radiusDp = 6f)
            setOnClickListener { onDismiss() }
        }
    titleBar.addView(
        closeBtn,
        LinearLayout.LayoutParams(context.dp(34f), context.dp(30f)),
    )

    var lastRawX = 0f
    var lastRawY = 0f
    var draggingTitle = false
    titleBar.setOnTouchListener { _, event ->
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                lastRawX = event.rawX
                lastRawY = event.rawY
                draggingTitle = true
                true
            }
            MotionEvent.ACTION_MOVE -> {
                if (draggingTitle) {
                    val dx = (event.rawX - lastRawX).roundToInt()
                    val dy = (event.rawY - lastRawY).roundToInt()
                    if (dx != 0 || dy != 0) {
                        lastRawX += dx
                        lastRawY += dy
                        onDragMenu(dx, dy)
                    }
                }
                true
            }
            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_CANCEL,
            -> {
                draggingTitle = false
                true
            }
            else -> false
        }
    }

    val body =
        LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(context.dp(10f), context.dp(8f), context.dp(10f), context.dp(10f))
        }

    root.addView(
        titleBar,
        LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT),
    )
    root.addView(
        body,
        LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT),
    )
    return root to body
}

/**
 * Reusable inline role dropdown selector bar:
 * [当前操作角色：角色 1（夜翼）] [▾]
 * Safe inside FLAG_NOT_FOCUSABLE overlay windows without PopupWindow token issues.
 */
private class RoleDropdownSelector(
    private val context: Context,
    private val prefixLabel: String,
    private val availableRoles: List<String>,
    initialRoleId: String,
    private val accentColor: Int,
    private val onRoleSelected: (String) -> Unit,
) {
    val container = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
    private var selectedRoleId: String = initialRoleId
    private var expanded = false

    private val headerRow =
        LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = context.dp(38f)
            setPadding(context.dp(8f), context.dp(4f), context.dp(8f), context.dp(4f))
            background = buildFlatBorderBox(context, PetMenuPalette.DropdownBg, borderDp = 2f, radiusDp = 8f)
        }

    private val labelText =
        TextView(context).apply {
            textSize = 11.5f
            setTextColor(PetMenuPalette.TextDark)
            typeface = Typeface.DEFAULT_BOLD
            maxLines = 1
        }

    private val arrowText =
        TextView(context).apply {
            text = "▾"
            textSize = 13f
            setTextColor(PetMenuPalette.TextDark)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            minWidth = context.dp(24f)
        }

    private val listPanel =
        LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            background = buildFlatBorderBox(context, PetMenuPalette.DropdownBg, borderDp = 1.5f, radiusDp = 8f)
            setPadding(context.dp(4f), context.dp(4f), context.dp(4f), context.dp(4f))
        }

    init {
        headerRow.addView(labelText, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        headerRow.addView(arrowText, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        headerRow.setOnClickListener {
            expanded = !expanded
            refresh()
        }
        container.addView(
            headerRow,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT),
        )
        container.addView(
            listPanel,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = context.dp(3f)
            },
        )
        refresh()
    }

    fun setSelected(roleId: String) {
        selectedRoleId = roleId
        refresh()
    }

    fun getSelected(): String = selectedRoleId

    fun refresh(rolesOverride: List<String>? = null) {
        val roles = rolesOverride ?: availableRoles
        labelText.text = "$prefixLabel${ShimejiRoleIds.displayName(selectedRoleId)}"
        arrowText.text = if (expanded) "▴" else "▾"
        listPanel.visibility = if (expanded) View.VISIBLE else View.GONE
        listPanel.removeAllViews()
        if (!expanded) return

        roles.forEachIndexed { idx, rid ->
            val isSelected = rid == selectedRoleId
            val item =
                TextView(context).apply {
                    text = if (isSelected) "✓ ${ShimejiRoleIds.displayName(rid)}" else ShimejiRoleIds.displayName(rid)
                    textSize = 11.5f
                    setTextColor(PetMenuPalette.TextDark)
                    typeface = if (isSelected) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                    gravity = Gravity.CENTER_VERTICAL
                    minHeight = context.dp(34f)
                    setPadding(context.dp(8f), context.dp(4f), context.dp(8f), context.dp(4f))
                    background =
                        if (isSelected) {
                            GradientDrawable().apply {
                                shape = GradientDrawable.RECTANGLE
                                cornerRadius = context.dp(6f).toFloat()
                                setColor(accentColor)
                            }
                        } else {
                            null
                        }
                    setOnClickListener {
                        selectedRoleId = rid
                        expanded = false
                        refresh()
                        onRoleSelected(rid)
                    }
                }
            listPanel.addView(
                item,
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    if (idx > 0) topMargin = context.dp(2f)
                },
            )
        }
    }
}

internal fun buildShimejiMiniMenuView(
    context: Context,
    activeRoles: List<String>,
    initialSelectedRoleId: String,
    initialSettings: ShimejiSettings,
    customIdleActions: List<CustomShimejiIdleAction> = emptyList(),
    onDragMenu: (dx: Int, dy: Int) -> Unit = { _, _ -> },
    onSettingsChanged: (ShimejiSettings) -> Unit,
    onRoleActionTriggered: (roleId: String, actionMode: String) -> Unit,
    onTriggerPairHug: (initiatorRoleId: String, targetRoleId: String) -> Unit,
    onCloseCurrentRole: (roleId: String) -> Unit,
    onCloseAll: () -> Unit,
    onDismiss: () -> Unit,
): View {
    var current = initialSettings
    val roles = activeRoles.ifEmpty { listOf(ShimejiRoleIds.ROLE_A) }
    var selectedRoleId = if (initialSelectedRoleId in roles) initialSelectedRoleId else roles.first()
    var actionPage = 0
    var showHugPicker = false
    var hugInitiator = selectedRoleId
    var hugReceiver = roles.firstOrNull { it != hugInitiator } ?: ""

    val (root, body) = buildRetroMenuRoot(context, "桌宠动作菜单", PetMenuPalette.HeaderPink, onDragMenu, onDismiss)

    // 1. Top "当前操作角色" dropdown switcher bar
    lateinit var refreshMenuForSelectedRole: () -> Unit
    val roleSelector =
        RoleDropdownSelector(
            context = context,
            prefixLabel = "当前操作角色：",
            availableRoles = roles,
            initialRoleId = selectedRoleId,
            accentColor = PetMenuPalette.ActiveYellow,
        ) { nextRoleId ->
            selectedRoleId = nextRoleId
            actionPage = 0
            hugInitiator = nextRoleId
            if (hugReceiver == hugInitiator || hugReceiver !in roles) {
                hugReceiver = roles.firstOrNull { it != hugInitiator } ?: ""
            }
            refreshMenuForSelectedRole()
        }
    body.addView(
        roleSelector.container,
        LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = context.dp(6f)
        },
    )

    val hintText =
        TextView(context).apply {
            text = "动作与大小设置仅对当前选中角色生效 · 按住标题栏可拖动菜单"
            textSize = 10f
            setTextColor(PetMenuPalette.TextMuted)
            setPadding(0, 0, 0, context.dp(6f))
        }
    body.addView(hintText)

    // 2. Single-role actions 3x3 9-grid container + pagination bar
    val actionsGridContainer = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
    body.addView(actionsGridContainer)

    val pageBar =
        LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
        }
    val prevPageBtn =
        makeChipButton(context, "上一页", PetMenuPalette.ChipNeutral, minHeightDp = 30f) {
            if (actionPage > 0) {
                actionPage -= 1
                refreshMenuForSelectedRole()
            }
        }
    val pageLabel =
        TextView(context).apply {
            textSize = 11f
            setTextColor(PetMenuPalette.TextMuted)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
        }
    val nextPageBtn =
        makeChipButton(context, "下一页", PetMenuPalette.ChipNeutral, minHeightDp = 30f) {
            actionPage += 1
            refreshMenuForSelectedRole()
        }
    pageBar.addView(prevPageBtn, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
    pageBar.addView(pageLabel, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 0.75f))
    pageBar.addView(nextPageBtn, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
    body.addView(
        pageBar,
        LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = context.dp(6f)
        },
    )

    // 3. Dual-role hug picker (expandable inline)
    val hugPanel =
        LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            background = buildFlatBorderBox(context, Color.parseColor("#ECFDF5"), borderDp = 2f, radiusDp = 8f)
            setPadding(context.dp(8f), context.dp(6f), context.dp(8f), context.dp(6f))
        }
    lateinit var hugToggleBtn: TextView
    lateinit var initiatorPicker: RoleDropdownSelector
    lateinit var receiverPicker: RoleDropdownSelector

    if (roles.size >= 2) {
        hugToggleBtn =
            makeChipButton(
                context = context,
                label = "发起拥抱",
                fillColor = PetMenuPalette.ActiveMint,
                minHeightDp = 38f,
            ) {
                showHugPicker = !showHugPicker
                if (showHugPicker) {
                    hugInitiator = selectedRoleId
                    if (hugReceiver == hugInitiator || hugReceiver !in roles) {
                        hugReceiver = roles.firstOrNull { it != hugInitiator } ?: ""
                    }
                    initiatorPicker.setSelected(hugInitiator)
                    receiverPicker.refresh(roles.filter { it != hugInitiator })
                    receiverPicker.setSelected(hugReceiver)
                }
                hugPanel.visibility = if (showHugPicker) View.VISIBLE else View.GONE
            }
        body.addView(
            hugToggleBtn,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = context.dp(2f)
                bottomMargin = context.dp(5f)
            },
        )

        initiatorPicker =
            RoleDropdownSelector(
                context = context,
                prefixLabel = "发起者：",
                availableRoles = roles,
                initialRoleId = hugInitiator,
                accentColor = PetMenuPalette.ActiveMint,
            ) { nextInit ->
                hugInitiator = nextInit
                val validReceivers = roles.filter { it != nextInit }
                if (hugReceiver !in validReceivers && validReceivers.isNotEmpty()) {
                    hugReceiver = validReceivers.first()
                }
                receiverPicker.setSelected(hugReceiver)
                receiverPicker.refresh(validReceivers)
            }
        receiverPicker =
            RoleDropdownSelector(
                context = context,
                prefixLabel = "接受者：",
                availableRoles = roles.filter { it != hugInitiator },
                initialRoleId = hugReceiver,
                accentColor = PetMenuPalette.ActiveYellow,
            ) { nextRecv ->
                hugReceiver = nextRecv
            }
        hugPanel.addView(
            initiatorPicker.container,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = context.dp(5f)
            },
        )
        hugPanel.addView(
            receiverPicker.container,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = context.dp(6f)
            },
        )
        val confirmHugBtn =
            makeChipButton(
                context = context,
                label = "确认拥抱",
                fillColor = PetMenuPalette.ActiveYellow,
                minHeightDp = 36f,
            ) {
                if (hugInitiator != hugReceiver && hugReceiver.isNotBlank()) {
                    current =
                        current
                            .updateRole(hugInitiator) { it.copy(poseLockMode = ShimejiPoseLockModes.FREE) }
                            .updateRole(hugReceiver) { it.copy(poseLockMode = ShimejiPoseLockModes.FREE) }
                    onSettingsChanged(current)
                    onTriggerPairHug(hugInitiator, hugReceiver)
                    onDismiss()
                }
            }
        hugPanel.addView(confirmHugBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        body.addView(
            hugPanel,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = context.dp(6f)
            },
        )
    }

    // 4. Independent Size Slider (52dp .. 180dp)
    val sizeLabel =
        TextView(context).apply {
            textSize = 11f
            setTextColor(PetMenuPalette.TextDark)
            typeface = Typeface.DEFAULT_BOLD
        }
    body.addView(sizeLabel)
    val sizeSeek =
        SeekBar(context).apply {
            max = 128 // 52 .. 180 dp
            setOnSeekBarChangeListener(
                object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                        val nextSize = (52 + progress).toFloat().coerceIn(52f, 180f)
                        sizeLabel.text = "桌宠大小 ${nextSize.roundToInt()} dp"
                        if (fromUser) {
                            current = current.updateRole(selectedRoleId) { it.copy(sizeDp = nextSize) }
                            onSettingsChanged(current)
                        }
                    }

                    override fun onStartTrackingTouch(seekBar: SeekBar?) {}

                    override fun onStopTrackingTouch(seekBar: SeekBar?) {}
                },
            )
        }
    body.addView(
        sizeSeek,
        LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = context.dp(5f)
        },
    )

    // 5. Independent Opacity Slider (15% .. 100%)
    val opacityLabel =
        TextView(context).apply {
            textSize = 11f
            setTextColor(PetMenuPalette.TextDark)
            typeface = Typeface.DEFAULT_BOLD
        }
    body.addView(opacityLabel)
    val opacitySeek =
        SeekBar(context).apply {
            max = 85 // 15% .. 100%
            setOnSeekBarChangeListener(
                object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                        val nextOpacity = ((progress + 15) / 100f).coerceIn(0.15f, 1.0f)
                        opacityLabel.text = "透明度 ${(nextOpacity * 100f).roundToInt()}%"
                        if (fromUser) {
                            current = current.updateRole(selectedRoleId) { it.copy(opacity = nextOpacity) }
                            onSettingsChanged(current)
                        }
                    }

                    override fun onStartTrackingTouch(seekBar: SeekBar?) {}

                    override fun onStopTrackingTouch(seekBar: SeekBar?) {}
                },
            )
        }
    body.addView(
        opacitySeek,
        LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = context.dp(6f)
        },
    )

    refreshMenuForSelectedRole = {
        val rc = current.configFor(selectedRoleId)
        val roleCustom =
            customIdleActions
                .filter { it.roleId == selectedRoleId }
                .map { ShimejiPoseLockModes.customMode(it.id) to it.name }
        val allActions = ShimejiPoseLockModes.allOptions + roleCustom
        val totalPages = ((allActions.size + 8) / 9).coerceAtLeast(1)
        actionPage = actionPage.coerceIn(0, totalPages - 1)
        val pageStart = actionPage * 9
        val pageItems = allActions.subList(pageStart, minOf(allActions.size, pageStart + 9))

        actionsGridContainer.removeAllViews()
        for (i in pageItems.indices step 3) {
            val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
            for (col in 0 until 3) {
                val idx = i + col
                if (idx < pageItems.size) {
                    val (mode, label) = pageItems[idx]
                    val selected = rc.poseLockMode == mode
                    val btn =
                        makeChipButton(
                            context = context,
                            label = label,
                            fillColor = if (selected) PetMenuPalette.ActiveYellow else PetMenuPalette.ChipNeutral,
                            minHeightDp = 36f,
                        ) {
                            current = current.updateRole(selectedRoleId) { it.copy(poseLockMode = mode) }
                            refreshMenuForSelectedRole()
                            onSettingsChanged(current)
                            onRoleActionTriggered(selectedRoleId, mode)
                        }
                    row.addView(
                        btn,
                        LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                            if (col > 0) leftMargin = context.dp(3f)
                            if (col < 2) rightMargin = context.dp(3f)
                            bottomMargin = context.dp(5f)
                        },
                    )
                } else {
                    row.addView(
                        View(context),
                        LinearLayout.LayoutParams(0, context.dp(36f), 1f).apply {
                            if (col > 0) leftMargin = context.dp(3f)
                            if (col < 2) rightMargin = context.dp(3f)
                        },
                    )
                }
            }
            actionsGridContainer.addView(row)
        }

        if (totalPages > 1) {
            pageBar.visibility = View.VISIBLE
            pageLabel.text = "${actionPage + 1}/$totalPages"
            prevPageBtn.alpha = if (actionPage > 0) 1f else 0.45f
            nextPageBtn.alpha = if (actionPage < totalPages - 1) 1f else 0.45f
        } else {
            pageBar.visibility = View.GONE
        }

        val sz = rc.sizeDp.coerceIn(52f, 180f)
        sizeLabel.text = "桌宠大小 ${sz.roundToInt()} dp"
        sizeSeek.progress = (sz.roundToInt() - 52).coerceIn(0, 128)

        val op = rc.opacity.coerceIn(0.15f, 1.0f)
        opacityLabel.text = "透明度 ${(op * 100f).roundToInt()}%"
        opacitySeek.progress = ((op - 0.15f) * 100f).roundToInt().coerceIn(0, 85)
    }
    refreshMenuForSelectedRole()

    // 6. Bottom rows: passthrough + close current + close all
    val passthroughBtn =
        makeChipButton(
            context = context,
            label = if (current.touchPassthrough) "穿透: 开" else "点击穿透",
            fillColor = if (current.touchPassthrough) PetMenuPalette.HeaderSky else PetMenuPalette.ChipNeutral,
        ) {
            current = current.copy(touchPassthrough = !current.touchPassthrough)
            onSettingsChanged(current)
            onDismiss()
        }
    body.addView(
        passthroughBtn,
        LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = context.dp(5f)
        },
    )
    val closeRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
    val closeCurrentBtn =
        makeChipButton(
            context = context,
            label = "关闭当前",
            fillColor = Color.parseColor("#FDE68A"),
            textColor = PetMenuPalette.TextDark,
        ) {
            onCloseCurrentRole(selectedRoleId)
            onDismiss()
        }
    closeRow.addView(
        closeCurrentBtn,
        LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
            rightMargin = context.dp(4f)
        },
    )
    val closeAllBtn =
        makeChipButton(
            context = context,
            label = "关闭全部",
            fillColor = PetMenuPalette.DangerPink,
            textColor = PetMenuPalette.TextWhite,
        ) {
            onCloseAll()
            onDismiss()
        }
    closeRow.addView(
        closeAllBtn,
        LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
            leftMargin = context.dp(4f)
        },
    )
    body.addView(closeRow)

    return root
}

internal fun buildSingingPetMiniMenuView(
    context: Context,
    activeRoles: List<String>,
    initialSelectedRoleId: String,
    initialSettings: SingingPetSettings,
    onDragMenu: (dx: Int, dy: Int) -> Unit = { _, _ -> },
    onSettingsChanged: (SingingPetSettings) -> Unit,
    onCloseCurrentRole: (roleId: String) -> Unit,
    onCloseAll: () -> Unit,
    onDismiss: () -> Unit,
): View {
    var current = initialSettings
    val roles = activeRoles.ifEmpty { listOf(ShimejiRoleIds.ROLE_A) }
    var selectedRoleId = if (initialSelectedRoleId in roles) initialSelectedRoleId else roles.first()

    val (root, body) = buildRetroMenuRoot(context, "歌唱桌宠菜单", PetMenuPalette.HeaderSky, onDragMenu, onDismiss)

    lateinit var refreshRoleControls: () -> Unit

    // 1. Unified top "当前操作角色" dropdown switcher bar
    val roleSelector =
        RoleDropdownSelector(
            context = context,
            prefixLabel = "当前操作角色：",
            availableRoles = roles,
            initialRoleId = selectedRoleId,
            accentColor = PetMenuPalette.ActiveYellow,
        ) { nextRoleId ->
            selectedRoleId = nextRoleId
            refreshRoleControls()
        }
    body.addView(
        roleSelector.container,
        LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = context.dp(7f)
        },
    )

    // 2. Per-role toggles (对口型 / 麦克风 / 散步)
    val toggleRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
    val syncBtn =
        makeChipButton(context, "对口型", PetMenuPalette.ActiveYellow) {
            val rc = current.configFor(selectedRoleId)
            val nextSync = !rc.syncWithMusic
            current = current.updateRole(selectedRoleId) {
                it.copy(
                    syncWithMusic = nextSync,
                    useMicLipSync = if (nextSync) false else it.useMicLipSync,
                )
            }
            refreshRoleControls()
            onSettingsChanged(current)
        }
    val micBtn =
        makeChipButton(context, "麦克风", PetMenuPalette.ActiveMint) {
            val rc = current.configFor(selectedRoleId)
            val nextMic = !rc.useMicLipSync
            current = current.updateRole(selectedRoleId) {
                it.copy(
                    useMicLipSync = nextMic,
                    syncWithMusic = if (nextMic) false else it.syncWithMusic,
                )
            }
            refreshRoleControls()
            onSettingsChanged(current)
        }
    val wanderBtn =
        makeChipButton(context, "散步", PetMenuPalette.ActiveMint) {
            current = current.updateRole(selectedRoleId) { it.copy(autoWander = !it.autoWander) }
            refreshRoleControls()
            onSettingsChanged(current)
        }
    toggleRow.addView(
        syncBtn,
        LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
            rightMargin = context.dp(3f)
            bottomMargin = context.dp(7f)
        },
    )
    toggleRow.addView(
        micBtn,
        LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
            leftMargin = context.dp(3f)
            rightMargin = context.dp(3f)
            bottomMargin = context.dp(7f)
        },
    )
    toggleRow.addView(
        wanderBtn,
        LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
            leftMargin = context.dp(3f)
            bottomMargin = context.dp(7f)
        },
    )
    body.addView(toggleRow)

    // 3. Per-role Q弹程度 Slider (0% .. 100%, 0 = off)
    val bounceLabel =
        TextView(context).apply {
            textSize = 11f
            setTextColor(PetMenuPalette.TextDark)
            typeface = Typeface.DEFAULT_BOLD
        }
    body.addView(bounceLabel)
    val bounceSeek =
        SeekBar(context).apply {
            max = 100
            setOnSeekBarChangeListener(
                object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                        val strength = (progress / 100f).coerceIn(0f, 1.0f)
                        bounceLabel.text = "Q 弹程度 $progress%"
                        if (fromUser) {
                            current = current.updateRole(selectedRoleId) { it.copy(bounceStrength = strength) }
                            onSettingsChanged(current)
                        }
                    }

                    override fun onStartTrackingTouch(seekBar: SeekBar?) {}

                    override fun onStopTrackingTouch(seekBar: SeekBar?) {}
                },
            )
        }
    body.addView(
        bounceSeek,
        LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = context.dp(5f)
        },
    )

    // 4. Per-role Size Slider (52dp .. 180dp)
    val sizeLabel =
        TextView(context).apply {
            textSize = 11f
            setTextColor(PetMenuPalette.TextDark)
            typeface = Typeface.DEFAULT_BOLD
        }
    body.addView(sizeLabel)
    val sizeSeek =
        SeekBar(context).apply {
            max = 128 // 52 .. 180 dp
            setOnSeekBarChangeListener(
                object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                        val nextSize = (52 + progress).toFloat().coerceIn(52f, 180f)
                        sizeLabel.text = "桌宠大小 ${nextSize.roundToInt()} dp"
                        if (fromUser) {
                            current = current.updateRole(selectedRoleId) { it.copy(sizeDp = nextSize) }
                            onSettingsChanged(current)
                        }
                    }

                    override fun onStartTrackingTouch(seekBar: SeekBar?) {}

                    override fun onStopTrackingTouch(seekBar: SeekBar?) {}
                },
            )
        }
    body.addView(
        sizeSeek,
        LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = context.dp(5f)
        },
    )

    // 5. Per-role Opacity Slider (15% .. 100%)
    val opacityLabel =
        TextView(context).apply {
            textSize = 11f
            setTextColor(PetMenuPalette.TextDark)
            typeface = Typeface.DEFAULT_BOLD
        }
    body.addView(opacityLabel)
    val opacitySeek =
        SeekBar(context).apply {
            max = 85
            setOnSeekBarChangeListener(
                object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                        val nextOpacity = ((progress + 15) / 100f).coerceIn(0.15f, 1.0f)
                        opacityLabel.text = "透明度 ${(nextOpacity * 100f).roundToInt()}%"
                        if (fromUser) {
                            current = current.updateRole(selectedRoleId) { it.copy(opacity = nextOpacity) }
                            onSettingsChanged(current)
                        }
                    }

                    override fun onStartTrackingTouch(seekBar: SeekBar?) {}

                    override fun onStopTrackingTouch(seekBar: SeekBar?) {}
                },
            )
        }
    body.addView(
        opacitySeek,
        LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = context.dp(5f)
        },
    )

    // 6. Per-role Sensitivity Slider (0.5x .. 2.0x)
    val sensLabel =
        TextView(context).apply {
            textSize = 11f
            setTextColor(PetMenuPalette.TextDark)
            typeface = Typeface.DEFAULT_BOLD
        }
    body.addView(sensLabel)
    val sensSeek =
        SeekBar(context).apply {
            max = 15 // 0.5 .. 2.0
            setOnSeekBarChangeListener(
                object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                        val nextSens = (0.5f + progress * 0.1f).coerceIn(0.5f, 2.0f)
                        sensLabel.text = "人声灵敏度 ${"%.1f".format(nextSens)}x"
                        if (fromUser) {
                            current = current.updateRole(selectedRoleId) { it.copy(sensitivity = nextSens) }
                            onSettingsChanged(current)
                        }
                    }

                    override fun onStartTrackingTouch(seekBar: SeekBar?) {}

                    override fun onStopTrackingTouch(seekBar: SeekBar?) {}
                },
            )
        }
    body.addView(
        sensSeek,
        LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = context.dp(8f)
        },
    )

    refreshRoleControls = {
        val rc = current.configFor(selectedRoleId)
        syncBtn.text = if (rc.syncWithMusic) "对口型: 开" else "对口型: 关"
        syncBtn.background =
            buildFlatBorderBox(
                context,
                if (rc.syncWithMusic) PetMenuPalette.ActiveYellow else PetMenuPalette.ChipNeutral,
            )
        micBtn.text = if (rc.useMicLipSync) "麦克风: 开" else "麦克风: 关"
        micBtn.background =
            buildFlatBorderBox(
                context,
                if (rc.useMicLipSync) PetMenuPalette.ActiveMint else PetMenuPalette.ChipNeutral,
            )
        wanderBtn.text = if (rc.autoWander) "散步: 开" else "散步: 关"
        wanderBtn.background =
            buildFlatBorderBox(
                context,
                if (rc.autoWander) PetMenuPalette.ActiveMint else PetMenuPalette.ChipNeutral,
            )

        val bouncePct = (rc.bounceStrength.coerceIn(0f, 1f) * 100f).roundToInt()
        bounceLabel.text = "Q 弹程度 $bouncePct%"
        bounceSeek.progress = bouncePct

        val sz = rc.sizeDp.coerceIn(52f, 180f)
        sizeLabel.text = "桌宠大小 ${sz.roundToInt()} dp"
        sizeSeek.progress = (sz.roundToInt() - 52).coerceIn(0, 128)

        val op = rc.opacity.coerceIn(0.15f, 1f)
        opacityLabel.text = "透明度 ${(op * 100f).roundToInt()}%"
        opacitySeek.progress = ((op - 0.15f) * 100f).roundToInt().coerceIn(0, 85)

        val sn = rc.sensitivity.coerceIn(0.5f, 2.0f)
        sensLabel.text = "人声灵敏度 ${"%.1f".format(sn)}x"
        sensSeek.progress = ((sn - 0.5f) * 10f).roundToInt().coerceIn(0, 15)
    }
    refreshRoleControls()

    val passthroughBtn =
        makeChipButton(
            context = context,
            label = if (current.touchPassthrough) "穿透: 开" else "点击穿透",
            fillColor = if (current.touchPassthrough) PetMenuPalette.HeaderPink else PetMenuPalette.ChipNeutral,
        ) {
            current = current.copy(touchPassthrough = !current.touchPassthrough)
            onSettingsChanged(current)
            onDismiss()
        }
    body.addView(
        passthroughBtn,
        LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = context.dp(5f)
        },
    )
    val closeRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
    val closeCurrentBtn =
        makeChipButton(
            context = context,
            label = "关闭当前",
            fillColor = Color.parseColor("#FDE68A"),
            textColor = PetMenuPalette.TextDark,
        ) {
            onCloseCurrentRole(selectedRoleId)
            onDismiss()
        }
    closeRow.addView(
        closeCurrentBtn,
        LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
            rightMargin = context.dp(4f)
        },
    )
    val closeAllBtn =
        makeChipButton(
            context = context,
            label = "关闭全部",
            fillColor = PetMenuPalette.DangerPink,
            textColor = PetMenuPalette.TextWhite,
        ) {
            onCloseAll()
            onDismiss()
        }
    closeRow.addView(
        closeAllBtn,
        LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
            leftMargin = context.dp(4f)
        },
    )
    body.addView(closeRow)

    return root
}
