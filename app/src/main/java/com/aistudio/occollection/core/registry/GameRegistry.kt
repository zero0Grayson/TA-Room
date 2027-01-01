package com.aistudio.occollection.core.registry

import com.example.R
import com.aistudio.occollection.core.model.AchievementDefinition
import com.aistudio.occollection.core.model.AssetKind
import com.aistudio.occollection.core.model.AssetSlotSpec
import com.aistudio.occollection.core.model.GameCategory
import com.aistudio.occollection.core.model.GameDevStatus
import com.aistudio.occollection.core.model.MinigameDefinition
import com.aistudio.occollection.core.model.OcCharacterSpec

object GameRegistry {
    const val GAME_NIGHT_PATROL = "night_patrol"
    const val GAME_INFINITE_JUMP = "infinite_jump"
    const val GAME_SIDE_RUNNER = "side_runner"
    const val GAME_RHYTHM_DASH = "rhythm_dash"
    const val GAME_BRICK_BREAKER = "brick_breaker"
    const val GAME_SLINGSHOT = "slingshot"
    const val GAME_JELLY_SNAKE = "jelly_snake"
    const val GAME_WHACK_A_MOLE = "whack_a_mole"
    const val GAME_STACK_TOWER = "stack_tower"
    const val GAME_TETRIS = "tetris"
    const val GAME_MATCH_THREE = "match_three"
    const val GAME_LINK_MATCH = "link_match"
    const val GAME_2048 = "game_2048"
    const val GAME_TRIPLE_TILE = "triple_tile"
    const val GAME_WATER_SORT = "water_sort"
    const val GAME_ITEM_MERGE = "item_merge"
    const val GAME_MINESWEEPER = "minesweeper"
    const val GAME_KLOTSKI = "klotski"
    const val GAME_MEMORY_FLIP = "memory_flip"
    const val GAME_RHYTHM_TAP = "rhythm_tap"
    const val GAME_OC_PET = "oc_pet"
    const val GAME_OC_DANCE = "oc_dance"
    const val GAME_OC_THEATER = "oc_theater"
    const val GAME_OC_ROOM = "oc_room"
    const val GAME_OC_DRESSUP = "oc_dressup"
    const val GAME_SUIKA_MERGE = "suika_merge"

    val allGames: List<MinigameDefinition> =
        listOf(
            MinigameDefinition(
                id = GAME_NIGHT_PATROL,
                orderNumber = 1,
                title = "夜巡模拟器",
                shortDescription = "保留原有竖屏像素风与 8 位义警、4 档参数及自定义皮肤。",
                category = GameCategory.ACTION,
                status = GameDevStatus.COMPLETED,
                usesJellyStyle = false,
                supportsResumeState = false,
                accentColorHex = 0xFFF3CA62,
                qBounceNote = "独立保留原有像素风规范，不套用 Q 弹变形。",
                assetSlots =
                    listOf(
                        AssetSlotSpec(GAME_NIGHT_PATROL, "hero_sprite", "义警角色 PNG/GIF", "256×256 PNG 或 ≤5MB GIF", AssetKind.IMAGE_PNG, required = true),
                        AssetSlotSpec(GAME_NIGHT_PATROL, "obstacle_skin", "障碍皮肤 4 套", "端头 128×256 / 柱身 128×128", AssetKind.IMAGE_PNG, required = true),
                        AssetSlotSpec(GAME_NIGHT_PATROL, "bg_sky", "夜巡背景", "2160×1920 或 ≥1080×960", AssetKind.IMAGE_PNG, required = true),
                        AssetSlotSpec(GAME_NIGHT_PATROL, "bgm_main", "bgm_main.mp3", "内置默认像素 BGM", AssetKind.AUDIO, required = true),
                    ),
            ),
            MinigameDefinition(
                id = GAME_SUIKA_MERGE,
                orderNumber = 26,
                title = "Q弹合成大西瓜",
                shortDescription = "真实重力、滚动、挤压碰撞与 10 级果冻融合大挑战。",
                category = GameCategory.PHYSICS,
                status = GameDevStatus.COMPLETED,
                usesJellyStyle = true,
                supportsResumeState = true,
                accentColorHex = 0xFFFF6B9D,
                qBounceNote = "接触先挤压回弹再融合升级，核心 Q 弹物理展示。",
                assetSlots =
                    listOf(
                        AssetSlotSpec(GAME_SUIKA_MERGE, "fruit_tiers", "10 级果冻水果/OC头像", "透明 PNG 1:1，未上传用果冻球占位", AssetKind.IMAGE_PNG),
                        AssetSlotSpec(GAME_SUIKA_MERGE, "container_bg", "容器与背景", "竖屏背景 PNG", AssetKind.IMAGE_PNG),
                        AssetSlotSpec(GAME_SUIKA_MERGE, "bgm_suika", "合成主题 BGM", "MP3 / WAV / OGG", AssetKind.AUDIO),
                    ),
            ),
            MinigameDefinition(
                id = GAME_2048,
                orderNumber = 13,
                title = "Q弹 2048",
                shortDescription = "滑动果冻数字方块，靠近挤压融合并弹出更高等级。",
                category = GameCategory.PUZZLE,
                status = GameDevStatus.COMPLETED,
                usesJellyStyle = true,
                supportsResumeState = true,
                accentColorHex = 0xFF5CAEFF,
                qBounceNote = "合并时双块靠近挤压再弹出。",
                assetSlots =
                    listOf(
                        AssetSlotSpec(GAME_2048, "tile_atlas", "数字方块皮肤", "圆角 PNG，未上传用果冻块占位", AssetKind.IMAGE_PNG),
                        AssetSlotSpec(GAME_2048, "bgm_2048", "益智背景音", "MP3 / WAV / OGG", AssetKind.AUDIO),
                    ),
            ),
            MinigameDefinition(
                id = GAME_WHACK_A_MOLE,
                orderNumber = 8,
                title = "Q弹打地鼠",
                shortDescription = "OC 软胶头像从洞口弹跳冒出，敲击享受果冻压扁回弹。",
                category = GameCategory.ACTION,
                status = GameDevStatus.COMPLETED,
                usesJellyStyle = true,
                supportsResumeState = false,
                accentColorHex = 0xFF4CD4B0,
                qBounceNote = "弹出与缩回带过冲弹性，击中瞬间扁平回弹。",
                assetSlots =
                    listOf(
                        AssetSlotSpec(GAME_WHACK_A_MOLE, "mole_oc", "OC 地鼠立绘", "256×256 PNG，未上传用几何 OC 占位", AssetKind.IMAGE_PNG),
                        AssetSlotSpec(GAME_WHACK_A_MOLE, "hammer", "软胶锤子", "透明 PNG", AssetKind.IMAGE_PNG),
                    ),
            ),
            MinigameDefinition(
                id = GAME_MEMORY_FLIP,
                orderNumber = 19,
                title = "Q弹记忆翻牌",
                shortDescription = "弹性弯曲翻开卡牌，配对成功后两张同步欢呼弹起。",
                category = GameCategory.PUZZLE,
                status = GameDevStatus.COMPLETED,
                usesJellyStyle = true,
                supportsResumeState = false,
                accentColorHex = 0xFF9F7AEA,
                qBounceNote = "翻牌轻微弯折，配对成功同步弹跳。",
                assetSlots =
                    listOf(
                        AssetSlotSpec(GAME_MEMORY_FLIP, "card_back", "卡牌背面", "PNG，未上传用果冻星徽占位", AssetKind.IMAGE_PNG),
                        AssetSlotSpec(GAME_MEMORY_FLIP, "card_faces", "8 组 OC 图案正面", "PNG，未上传用几何徽章占位", AssetKind.IMAGE_PNG),
                    ),
            ),
            MinigameDefinition(
                id = GAME_JELLY_SNAKE,
                orderNumber = 7,
                title = "Q弹贪吃蛇",
                shortDescription = "柔性摆动的果冻蛇身，吃到糖果时蛇头鼓起回弹。",
                category = GameCategory.ACTION,
                status = GameDevStatus.COMPLETED,
                usesJellyStyle = true,
                supportsResumeState = false,
                accentColorHex = 0xFFFFB74D,
                qBounceNote = "蛇身柔性跟随摆动，进食头部鼓胀反馈。",
                assetSlots =
                    listOf(
                        AssetSlotSpec(GAME_JELLY_SNAKE, "snake_head", "蛇头 / OC 头部", "透明 PNG", AssetKind.IMAGE_PNG),
                        AssetSlotSpec(GAME_JELLY_SNAKE, "snake_food", "普通与特殊糖果", "透明 PNG", AssetKind.IMAGE_PNG),
                    ),
            ),
            plannedGame(2, GAME_INFINITE_JUMP, "无限向上跳跃", "踩踏弹性平台不断冲刺高空，收集道具躲避障碍。", GameCategory.ACTION, GameDevStatus.COMPLETED, 0xFF4CD4B0, "落地压缩回弹，平台受踩下陷。"),
            plannedGame(3, GAME_SIDE_RUNNER, "横版跑酷", "自动冲刺中跳跃与滑行，收集途中道具。", GameCategory.ACTION, GameDevStatus.COMPLETED, 0xFFFF8A65, "落地压缩、起跳拉伸、碰撞软弹。"),
            plannedGame(4, GAME_RHYTHM_DASH, "节奏跳跃", "跟随节拍跨越地刺与方块的几何冲刺挑战。", GameCategory.RHYTHM, GameDevStatus.COMPLETED, 0xFF7986CB, "落地弹性反馈与短暂挤压。"),
            plannedGame(5, GAME_BRICK_BREAKER, "弹球打砖块", "控制挡板反弹果冻球，击碎特殊砖块并收集强化。", GameCategory.PHYSICS, GameDevStatus.COMPLETED, 0xFF4DD0E1, "球体撞击短暂形变，砖块晃动。"),
            plannedGame(6, GAME_SLINGSHOT, "弹弓物理射击", "拉动软胶弹弓瞄准发射，利用碰撞击倒目标建筑。", GameCategory.PHYSICS, GameDevStatus.COMPLETED, 0xFFFF8A80, "弹弓拉伸、发射物挤压与倒塌弹性。"),
            plannedGame(9, GAME_STACK_TOWER, "方块叠叠乐", "精准叠放移动中的果冻方块，切掉偏移保持平衡。", GameCategory.ACTION, GameDevStatus.COMPLETED, 0xFFFFD54F, "下落压扁回弹，塔身轻微晃动。"),
            plannedGame(10, GAME_TETRIS, "俄罗斯方块", "旋转堆叠七种果冻方块，消行时柔化粒子散开。", GameCategory.PUZZLE, GameDevStatus.COMPLETED, 0xFF64B5F6, "落地微弹，消除缩放软化。"),
            plannedGame(11, GAME_MATCH_THREE, "三消", "交换相邻果冻物品组成三连，触发特殊组合消除。", GameCategory.PUZZLE, GameDevStatus.COMPLETED, 0xFFF06292, "交换拉伸、碰撞鼓起、消除弹跳缩小。"),
            plannedGame(12, GAME_LINK_MATCH, "连连看", "在规则折线内连接相同 OC 图案并优雅消除。", GameCategory.PUZZLE, GameDevStatus.COMPLETED, 0xFF81C784, "选中轻微放大，消除回弹消散。"),
            plannedGame(14, GAME_TRIPLE_TILE, "三层收集消除", "从多层牌堆选取图案放入收集槽，凑齐三个消除。", GameCategory.PUZZLE, GameDevStatus.COMPLETED, 0xFFBA68C8, "选中浮起，落入收集槽弹性落位。"),
            plannedGame(15, GAME_WATER_SORT, "颜色分类 / 水排序", "倾倒流动性果冻液体，将同色归类进对应试管。", GameCategory.PUZZLE, GameDevStatus.COMPLETED, 0xFF4FC3F7, "液体流动晃动与连续倾倒动画。"),
            plannedGame(16, GAME_ITEM_MERGE, "物品合并", "摆放同级物品挤压融合并弹出更高等级图鉴。", GameCategory.PUZZLE, GameDevStatus.COMPLETED, 0xFFFFB74D, "碰撞弹起，合并挤压融合再膨胀。"),
            plannedGame(17, GAME_MINESWEEPER, "扫雷", "推算数字标记地雷，享受果冻格子按压翻开手感。", GameCategory.PUZZLE, GameDevStatus.COMPLETED, 0xFF90A4AE, "按下压缩，翻开轻微弹起。"),
            plannedGame(18, GAME_KLOTSKI, "华容道 / 滑块解谜", "利用空格移动滑块，将核心方块送往目标出口。", GameCategory.PUZZLE, GameDevStatus.COMPLETED, 0xFFA1887F, "滑动阻尼与到位小幅回弹。"),
            plannedGame(20, GAME_RHYTHM_TAP, "节奏按键挑战", "在判定线上踩点敲击音符，冲击全连高评价。", GameCategory.RHYTHM, GameDevStatus.COMPLETED, 0xFFE57373, "按键按压压缩与判定成功弹性脉冲。"),
            plannedGame(21, GAME_OC_PET, "OC 养成 / 虚拟宠物", "喂食、清洁、摸头哄睡，与身穿同步服饰的 OC 互动。", GameCategory.OC_LIFE, GameDevStatus.COMPLETED, 0xFFFF80AB, "自然柔软动作与道具反馈。"),
            plannedGame(22, GAME_OC_DANCE, "OC 动作展示 / 舞蹈", "切换灯光舞台秀，按节拍触发 OC 舞蹈与歌唱口型。", GameCategory.OC_LIFE, GameDevStatus.COMPLETED, 0xFF9575CD, "动作自然缓冲与跟随效果。"),
            plannedGame(23, GAME_OC_THEATER, "OC 互动小剧场", "根据对话选项切换表情与口型差分，解锁多分支结局。", GameCategory.OC_LIFE, GameDevStatus.COMPLETED, 0xFF4DB6AC, "细微弹性互动不破坏剧情氛围。"),
            plannedGame(24, GAME_OC_ROOM, "OC 房间布置", "完成装修委托或自由定制墙纸地板，实时同步 OC 小屋。", GameCategory.OC_LIFE, GameDevStatus.COMPLETED, 0xFFFFCA28, "家具落位轻微弹动，拖动柔和跟随。"),
            plannedGame(25, GAME_OC_DRESSUP, "OC 换装", "限时主题穿搭评分赛，穿戴效果同步至桌面歌唱小人。", GameCategory.OC_LIFE, GameDevStatus.COMPLETED, 0xFFF48FB1, "穿戴轻微弹入定位不夸张变形。"),
        ).sortedBy { it.orderNumber }

    private fun plannedGame(
        order: Int,
        id: String,
        title: String,
        desc: String,
        category: GameCategory,
        status: GameDevStatus,
        accentHex: Long,
        qBounceNote: String,
    ): MinigameDefinition =
        MinigameDefinition(
            id = id,
            orderNumber = order,
            title = title,
            shortDescription = desc,
            category = category,
            status = status,
            usesJellyStyle = true,
            supportsResumeState = false,
            accentColorHex = accentHex,
            qBounceNote = qBounceNote,
            assetSlots =
                listOf(
                    AssetSlotSpec(id, "main_art", "核心玩法美术素材", "透明 PNG，待上传（当前为占位清单）", AssetKind.IMAGE_PNG),
                    AssetSlotSpec(id, "bgm_theme", "专属背景音乐", "MP3 / WAV / OGG", AssetKind.AUDIO),
                ),
        )

    fun findById(id: String): MinigameDefinition? = allGames.find { it.id == id }

    val ocCharacters: List<OcCharacterSpec> =
        listOf(
            OcCharacterSpec(
                id = "role_a",
                name = "角色 1",
                title = "角色 1",
                bio = "随时在房间里散步、玩耍与互动。",
                primaryColorHex = 0xFF9EC4FF,
                accentColorHex = 0xFF3B82F6,
                hairColorHex = 0xFF23283A,
                quoteList =
                    listOf(
                        "今天也要一起玩吗？",
                        "点击桌上的零食，我就会跑过去吃哦！",
                        "要不要打开电脑玩一局小游戏？",
                    ),
                avatarResId = R.drawable.oc_nightwing_portrait,
            ),
            OcCharacterSpec(
                id = "role_b",
                name = "角色 2",
                title = "角色 2",
                bio = "软萌又元气的小伙伴。",
                primaryColorHex = 0xFFAEEFE0,
                accentColorHex = 0xFF3FB89B,
                hairColorHex = 0xFF3FB89B,
                quoteList =
                    listOf(
                        "今天想吃什么零食呢？",
                        "衣帽间里有新的装扮可以试穿哦~",
                        "要不要让我陪你一起唱歌？",
                    ),
            ),
            OcCharacterSpec(
                id = "role_c",
                name = "角色 3",
                title = "角色 3",
                bio = "安静温柔的房间守护者。",
                primaryColorHex = 0xFFD9C2FF,
                accentColorHex = 0xFF7E57C2,
                hairColorHex = 0xFF7E57C2,
                quoteList =
                    listOf(
                        "点哪里我就会走到哪里哦。",
                        "赢了小游戏记得来兑换台逛逛~",
                        "呼呼，今天天气真舒服。",
                    ),
            ),
            OcCharacterSpec(
                id = "role_d",
                name = "角色 4",
                title = "角色 4",
                bio = "元气满满的小可爱。",
                primaryColorHex = 0xFFFFB8D0,
                accentColorHex = 0xFFFF6B97,
                hairColorHex = 0xFFFF7AA2,
                quoteList =
                    listOf(
                        "把零食拖到我身边也可以喂我哦！",
                        "今天有没有什么开心事？",
                        "一起去电脑里挑战新纪录吧！",
                    ),
            ),
        )

    fun allCharacters(state: com.aistudio.occollection.core.model.CollectionState): List<OcCharacterSpec> {
        val builtIn =
            ocCharacters.map { ch ->
                val customName = state.roleCustomNames[ch.id]?.takeIf { it.isNotBlank() }
                if (customName != null) ch.copy(name = customName, title = customName) else ch
            }
        val extra =
            state.customOcRoles.map { c ->
                val resolvedName = state.roleCustomNames[c.id]?.takeIf { it.isNotBlank() } ?: c.name
                OcCharacterSpec(
                    id = c.id,
                    name = resolvedName,
                    title = resolvedName,
                    bio = "自定义创建的房间与桌面伙伴。",
                    primaryColorHex = c.primaryColorHex,
                    accentColorHex = c.accentColorHex,
                    hairColorHex = c.hairColorHex,
                    quoteList =
                        listOf(
                            "你好呀，我是$resolvedName~",
                            "今天也要一起玩吗？",
                            "点哪里我就会走到哪里哦！",
                        ),
                )
            }
        return builtIn + extra
    }

    fun findCharacter(
        state: com.aistudio.occollection.core.model.CollectionState,
        roleId: String,
    ): OcCharacterSpec =
        allCharacters(state).find { it.id == roleId } ?: allCharacters(state).first()

    val roomOutfitCatalog: List<com.aistudio.occollection.core.model.RoomCatalogItem> =
        listOf(
            // 兽耳
            com.aistudio.occollection.core.model.RoomCatalogItem("ears_none", "ears", "不戴兽耳", "✕", 0, 0xFFE5E9F2),
            com.aistudio.occollection.core.model.RoomCatalogItem("ears_cat_black", "ears", "小黑猫耳", "🐱", 0, 0xFF23283A),
            com.aistudio.occollection.core.model.RoomCatalogItem("ears_bunny_pink", "ears", "软粉兔耳", "🐰", 25, 0xFFFF9EBB),
            com.aistudio.occollection.core.model.RoomCatalogItem("ears_fox_gold", "ears", "蜜狐长耳", "🦊", 40, 0xFFF5B841),
            com.aistudio.occollection.core.model.RoomCatalogItem("ears_puppy_cream", "ears", "垂耳小狗", "🐶", 35, 0xFFD9A97E),
            com.aistudio.occollection.core.model.RoomCatalogItem("ears_wolf_ice", "ears", "冰蓝狼耳", "🐺", 50, 0xFF7DD3FC),
            // 发饰/头饰
            com.aistudio.occollection.core.model.RoomCatalogItem("acc_none", "accessory", "简洁发顶", "✕", 0, 0xFFE5E9F2),
            com.aistudio.occollection.core.model.RoomCatalogItem("acc_star_clip", "accessory", "星星发夹", "⭐", 0, 0xFFFFDC66),
            com.aistudio.occollection.core.model.RoomCatalogItem("acc_bow_pink", "accessory", "蝴蝶结", "🎀", 20, 0xFFFF7AA2),
            com.aistudio.occollection.core.model.RoomCatalogItem("acc_crown_mini", "accessory", "迷你皇冠", "👑", 55, 0xFFFBBF24),
            com.aistudio.occollection.core.model.RoomCatalogItem("acc_headphone", "accessory", "猫耳耳机", "🎧", 45, 0xFF60A5FA),
            // 发型风格/发色点缀
            com.aistudio.occollection.core.model.RoomCatalogItem("hair_jelly_bob", "hair", "默认发型", "💇", 0, 0xFF334155),
            com.aistudio.occollection.core.model.RoomCatalogItem("hair_soft_curl", "hair", "蓬松微卷", "✨", 30, 0xFF7E57C2),
            com.aistudio.occollection.core.model.RoomCatalogItem("hair_twin_ribbon", "hair", "缎带双尾", "🎗", 45, 0xFFFF6B97),
            // 上衣/穿搭氛围
            com.aistudio.occollection.core.model.RoomCatalogItem("top_hoodie_mint", "top", "薄荷卫衣", "🧥", 0, 0xFFAEEFE0),
            com.aistudio.occollection.core.model.RoomCatalogItem("top_sailor_sky", "top", "海盐水手服", "👔", 35, 0xFF93C5FD),
            com.aistudio.occollection.core.model.RoomCatalogItem("top_cardigan_cream", "top", "奶白毛衣", "🧶", 30, 0xFFFFE4B5),
            com.aistudio.occollection.core.model.RoomCatalogItem("top_idol_star", "top", "星光打歌服", "🌟", 65, 0xFFF9A8D4),
            // 鞋子/配饰
            com.aistudio.occollection.core.model.RoomCatalogItem("shoes_sneaker_berry", "shoes", "浆果板鞋", "👟", 0, 0xFFFF8FAB),
            com.aistudio.occollection.core.model.RoomCatalogItem("shoes_loafer_dark", "shoes", "学院皮鞋", "👞", 20, 0xFF334155),
            com.aistudio.occollection.core.model.RoomCatalogItem("shoes_boot_cream", "shoes", "绒毛短靴", "👢", 35, 0xFFE6CCB2),
            // 房间墙面背景
            com.aistudio.occollection.core.model.RoomCatalogItem("wall_night_city", "wallpaper", "晚风窗景", "🌃", 0, 0xFFE8EEF8),
            com.aistudio.occollection.core.model.RoomCatalogItem("wall_cream_sun", "wallpaper", "暖阳奶油", "☀️", 0, 0xFFFFF5E4),
            com.aistudio.occollection.core.model.RoomCatalogItem("wall_sakura_tea", "wallpaper", "樱花茶室", "🌸", 40, 0xFFFFEDF2),
            com.aistudio.occollection.core.model.RoomCatalogItem("wall_mint_garden", "wallpaper", "薄荷花房", "🌿", 40, 0xFFEAFAF3),
        )

    val roomSnackCatalog: List<com.aistudio.occollection.core.model.RoomCatalogItem> =
        listOf(
            com.aistudio.occollection.core.model.RoomCatalogItem("snack_pudding", "snack", "布丁", "🍮", 0, 0xFFFFDC66, affinityBoost = 6, satietyBoost = 14, moodBoost = 8),
            com.aistudio.occollection.core.model.RoomCatalogItem("snack_strawberry", "snack", "草莓蛋糕", "🍰", 0, 0xFFFF9EBB, affinityBoost = 8, satietyBoost = 18, moodBoost = 10),
            com.aistudio.occollection.core.model.RoomCatalogItem("snack_donut", "snack", "糖霜甜甜圈", "🍩", 18, 0xFFF4A261, affinityBoost = 10, satietyBoost = 20, moodBoost = 12),
            com.aistudio.occollection.core.model.RoomCatalogItem("snack_boba", "snack", "珍珠奶茶", "🧋", 25, 0xFFD9A97E, affinityBoost = 12, satietyBoost = 16, moodBoost = 16),
            com.aistudio.occollection.core.model.RoomCatalogItem("snack_parfait", "snack", "水果圣代", "🍨", 35, 0xFF93C5FD, affinityBoost = 15, satietyBoost = 22, moodBoost = 18),
            com.aistudio.occollection.core.model.RoomCatalogItem("snack_taiyaki", "snack", "热乎鲷鱼烧", "🍪", 30, 0xFFE9C46A, affinityBoost = 14, satietyBoost = 24, moodBoost = 14),
        )

    val achievements: List<AchievementDefinition> =
        listOf(
            AchievementDefinition("ach_first_play", "初入游戏厅", "完成任意 1 局可游玩小游戏。", 50),
            AchievementDefinition("ach_multi_3", "全能玩家", "体验 3 款不同的小游戏。", 120),
            AchievementDefinition("ach_suika_300", "果冻大丰收", "在「Q弹合成大西瓜」中单局达到 300 分。", 150),
            AchievementDefinition("ach_2048_128", "倍增甜心", "在「Q弹 2048」中合成 128 或更高数字块。", 100),
            AchievementDefinition("ach_mole_12", "软胶神锤手", "在「Q弹打地鼠」中单局达到 12 分以上。", 100),
            AchievementDefinition("ach_memory_win", "过目不忘", "完成一局「Q弹记忆翻牌」配对。", 100),
            AchievementDefinition("ach_night_patrol", "哥谭守夜人", "在「夜巡模拟器」中获得 5 分以上。", 100),
            AchievementDefinition("ach_room_stylist", "小屋设计师", "在 OC 房间完成换装或房间布置互动。", 80),
            AchievementDefinition("ach_collector", "心动收藏家", "将 3 个项目加入收藏夹。", 80),
        )
}
