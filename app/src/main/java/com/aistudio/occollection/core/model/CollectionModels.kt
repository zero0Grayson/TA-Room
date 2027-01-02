package com.aistudio.occollection.core.model

enum class GameCategory(
    val displayName: String,
    val description: String,
) {
    ACTION("动作挑战", "考验反应与手速的爽快街机"),
    PUZZLE("益智消除", "Q 弹手感与策略思考的结合"),
    PHYSICS("物理弹射", "展示软胶碰撞与重力反馈"),
    RHYTHM("音乐节奏", "跟着节拍点击与跳跃"),
    OC_LIFE("OC 互动", "陪伴、换装与小屋生活"),
}

enum class GameDevStatus(
    val label: String,
    val isPlayable: Boolean,
) {
    COMPLETED("已完成", true),
    TESTING("测试中", true),
    IN_DEVELOPMENT("制作中", false),
    PLANNED("待制作", false),
}

enum class AssetStatus(
    val label: String,
) {
    OFFICIAL("正式素材"),
    PLACEHOLDER("占位素材"),
    PENDING("待补充"),
    OPTIONAL("可选素材"),
    REQUIRED_MISSING("必需素材缺失"),
}

enum class AssetKind {
    IMAGE_PNG,
    ANIMATION_GIF,
    AUDIO,
}

data class AssetSlotSpec(
    val gameId: String,
    val slotKey: String,
    val displayName: String,
    val specHint: String,
    val kind: AssetKind,
    val required: Boolean = false,
    val bundledRelativePath: String? = null,
)

data class ResolvedAssetEntry(
    val spec: AssetSlotSpec,
    val status: AssetStatus,
    val userFilePath: String? = null,
    val bundledPath: String? = null,
)

data class MinigameDefinition(
    val id: String,
    val orderNumber: Int,
    val title: String,
    val shortDescription: String,
    val category: GameCategory,
    val status: GameDevStatus,
    val usesJellyStyle: Boolean = true,
    val supportsResumeState: Boolean = false,
    val accentColorHex: Long,
    val qBounceNote: String,
    val assetSlots: List<AssetSlotSpec>,
)

data class GameScoreRecord(
    val gameId: String,
    val highScore: Int = 0,
    val bestDistance: Int = 0,
    val bestTimeSeconds: Int = 0,
    val maxLevelCleared: Int = 0,
    val playCount: Int = 0,
    val lastPlayedEpochMs: Long = 0L,
    val recentScores: List<Int> = emptyList(),
)

data class AchievementDefinition(
    val id: String,
    val title: String,
    val description: String,
    val pointsReward: Int,
)

data class AchievementProgress(
    val definition: AchievementDefinition,
    val unlocked: Boolean,
    val unlockedEpochMs: Long = 0L,
)

enum class FavoriteType(
    val label: String,
) {
    GAME("游戏"),
    OC("OC 角色"),
    OUTFIT("穿搭方案"),
    ROOM("房间搭配"),
    ALBUM("相册快照"),
}

data class FavoriteEntry(
    val id: String,
    val type: FavoriteType,
    val refId: String,
    val title: String,
    val subtitle: String,
)

data class OcCharacterSpec(
    val id: String,
    val name: String,
    val title: String,
    val bio: String,
    val primaryColorHex: Long,
    val accentColorHex: Long,
    val hairColorHex: Long,
    val quoteList: List<String>,
    val avatarResId: Int? = null,
)

data class OcOutfitConfig(
    val hairId: String = "hair_jelly_bob",
    val topId: String = "top_hoodie_mint",
    val bottomId: String = "bottom_shorts_cream",
    val shoesId: String = "shoes_sneaker_berry",
    val accessoryId: String = "acc_star_clip",
)

data class RoomFurniturePlacement(
    val id: String,
    val kindId: String,
    val label: String,
    val xFraction: Float,
    val yFraction: Float,
    val colorHex: Long,
)

data class CustomShimejiIdleAction(
    val id: String,
    val name: String,
    val roleId: String,
    val frameCount: Int = 0,
)

data class CustomOcRoleSpec(
    val id: String,
    val name: String,
    val primaryColorHex: Long = 0xFFA5F3FC,
    val accentColorHex: Long = 0xFF0EA5E9,
    val hairColorHex: Long = 0xFF334155,
    val hasShimeji: Boolean = true,
    val hasSingingPet: Boolean = true,
)

data class RoomCatalogItem(
    val id: String,
    val slot: String, // "ears", "hair", "top", "accessory", "shoes", "wallpaper", "snack"
    val label: String,
    val emoji: String,
    val priceStars: Int,
    val colorHex: Long,
    val affinityBoost: Int = 6,
    val satietyBoost: Int = 12,
    val moodBoost: Int = 8,
)

data class PetInstance(
    val id: String,
    val name: String,
    val species: String, // "cat", "dog", "bird", "snake", "custom"
    val movementType: String, // "ground", "air"
    val xFrac: Float = 0.30f,
    val yFrac: Float = 0.78f,
    val isSleeping: Boolean = false,
)

data class OcRoomState(
    val activeOcId: String = "role_a",
    val ocName: String = "角色 1",
    val starCount: Int = 60,
    val level: Int = 5,
    val currentXp: Int = 120,
    val maxXp: Int = 300,
    val expressionId: String = "happy",
    val actionId: String = "idle_bounce",
    val affinity: Int = 120,
    val mood: Int = 90,
    val satiety: Int = 85,
    val wallpaperId: String = "wall_night_city",
    val floorId: String = "floor_cozy_carpet",
    val outfit: OcOutfitConfig = OcOutfitConfig(),
    val furniture: List<RoomFurniturePlacement> = defaultRoomFurniture(),
    val albumNotes: List<String> = listOf("初到温馨小屋的第一张纪念照"),
    val dailyCheckInDone: Boolean = false,
    val dailyPlaysCount: Int = 0,
    val dailyRoomInteractCount: Int = 0,
    val unlockedOutfitIds: Set<String> = defaultUnlockedOutfits(),
    val unlockedSnackIds: Set<String> = setOf("snack_pudding", "snack_strawberry"),
    val activeTableSnackIds: List<String> = listOf("snack_pudding", "snack_strawberry"),
    val customQuotesByRole: Map<String, List<String>> = emptyMap(),
    val roomSingingEnabled: Boolean = false,
    val roomMicLipSyncEnabled: Boolean = false,
    val earStyleId: String = "ears_none",
    val roomMascotStyle: String = "shimeji",
    val weatherState: String = "starry", // "sunny", "rainy", "starry", "snow"
    val beddingStyle: String = "bed_pink",
    val fishCount: Int = 3,
    val pets: List<PetInstance> = listOf(
        PetInstance("pet_cat_1", "果冻布丁猫", "cat", "ground", 0.28f, 0.76f),
        PetInstance("pet_dog_1", "星糖小柴", "dog", "ground", 0.62f, 0.80f),
        PetInstance("pet_bird_1", "云朵小鸟", "bird", "air", 0.45f, 0.32f),
    ),
    val trophies: List<String> = listOf("初级收藏家奖杯", "2048达人奖杯", "合成大西瓜奖杯"),
    val unlockedPets: Set<String> = setOf("pet_cat_1", "pet_dog_1", "pet_bird_1"),
)

fun defaultUnlockedOutfits(): Set<String> =
    setOf(
        "ears_none",
        "ears_cat_black",
        "hair_jelly_bob",
        "top_hoodie_mint",
        "bottom_shorts_cream",
        "shoes_sneaker_berry",
        "acc_star_clip",
        "acc_none",
        "wall_night_city",
        "wall_cream_sun",
    )

fun defaultRoomFurniture(): List<RoomFurniturePlacement> =
    listOf(
        RoomFurniturePlacement("furn_bed", "bed", "温馨双人床", 0.15f, 0.48f, 0xFFFFB5C5),
        RoomFurniturePlacement("furn_sofa", "sofa", "果冻布丁沙发", 0.38f, 0.74f, 0xFFFFB5C5),
        RoomFurniturePlacement("furn_window", "window", "星空观景窗", 0.28f, 0.32f, 0xFF7DD3FC),
        RoomFurniturePlacement("furn_computer", "computer", "电脑游戏桌", 0.75f, 0.46f, 0xFFFFDC66),
        RoomFurniturePlacement("furn_wardrobe", "wardrobe", "换装衣柜", 0.08f, 0.52f, 0xFF93C5FD),
        RoomFurniturePlacement("furn_snacks", "snacks", "零食盘", 0.88f, 0.70f, 0xFFF4A261),
        RoomFurniturePlacement("furn_display", "display", "荣誉展示柜", 0.58f, 0.35f, 0xFFF5B841),
        RoomFurniturePlacement("furn_fish", "fish_tank", "梦幻鱼缸", 0.82f, 0.42f, 0xFF60A5FA),
        RoomFurniturePlacement("furn_pet_bed", "pet_bed", "宠物休息窝", 0.22f, 0.84f, 0xFFD9A97E),
        RoomFurniturePlacement("furn_pet_bowl", "pet_bowl", "宠物食盆", 0.31f, 0.84f, 0xFF86EFAC),
        RoomFurniturePlacement("furn_storage", "storage_box", "收纳整理箱", 0.90f, 0.55f, 0xFFC59369),
    )

enum class AudioSlotKind(
    val label: String,
    val isSfx: Boolean,
) {
    MAIN_BGM("主背景音乐", false),
    MENU_BGM("菜单音乐", false),
    GAME_SFX("游戏音效", true),
    CLICK_SFX("点击音效", true),
    COLLISION_SFX("碰撞音效", true),
    SUCCESS_SFX("成功音效", true),
    FAIL_SFX("失败音效", true),
}

data class GameAudioConfig(
    val gameId: String,
    val bgmEnabled: Boolean = true,
    val sfxEnabled: Boolean = true,
    val bgmVolume: Float = 0.75f,
    val sfxVolume: Float = 0.85f,
    val customPaths: Map<AudioSlotKind, String> = emptyMap(),
    val customDisplayNames: Map<AudioSlotKind, String> = emptyMap(),
)

data class AudioSchemePreset(
    val id: String,
    val name: String,
    val masterVolume: Float,
    val perGameConfigs: Map<String, GameAudioConfig>,
)

data class UserAudioLibraryItem(
    val id: String,
    val fileName: String,
    val filePath: String,
    val isSfx: Boolean,
)

data class ShimejiRoleConfig(
    val poseLockMode: String = "FREE",
    val sizeDp: Float = 84f,
    val opacity: Float = 1.0f,
)

data class ShimejiSettings(
    val enabled: Boolean = true,
    val sizeDp: Float = 84f,
    val speedMultiplier: Float = 1.0f,
    val peekProbability: Float = 0.25f,
    val sleepProbability: Float = 0.20f,
    val climbProbability: Float = 0.30f,
    val opacity: Float = 1.0f,
    val touchPassthrough: Boolean = false,
    val roleAEnabled: Boolean = true,
    val roleBEnabled: Boolean = true,
    val roleCEnabled: Boolean = false,
    val roleDEnabled: Boolean = false,
    val hugProbability: Float = 0.25f,
    val poseLockMode: String = "FREE",
    val perRoleConfigs: Map<String, ShimejiRoleConfig> = emptyMap(),
    val extraEnabledRoles: Set<String> = emptySet(),
) {
    fun isRoleEnabled(roleId: String): Boolean =
        when (roleId) {
            "role_a" -> roleAEnabled
            "role_b" -> roleBEnabled
            "role_c" -> roleCEnabled
            "role_d" -> roleDEnabled
            else -> roleId in extraEnabledRoles
        }

    fun withRoleEnabled(
        roleId: String,
        enabled: Boolean,
    ): ShimejiSettings =
        when (roleId) {
            "role_a" -> copy(roleAEnabled = enabled)
            "role_b" -> copy(roleBEnabled = enabled)
            "role_c" -> copy(roleCEnabled = enabled)
            "role_d" -> copy(roleDEnabled = enabled)
            else -> copy(extraEnabledRoles = if (enabled) extraEnabledRoles + roleId else extraEnabledRoles - roleId)
        }

    fun configFor(roleId: String): ShimejiRoleConfig =
        perRoleConfigs[roleId]
            ?: ShimejiRoleConfig(
                poseLockMode = poseLockMode,
                sizeDp = sizeDp,
                opacity = opacity,
            )

    fun updateRole(
        roleId: String,
        transform: (ShimejiRoleConfig) -> ShimejiRoleConfig,
    ): ShimejiSettings {
        val next = transform(configFor(roleId))
        return copy(perRoleConfigs = perRoleConfigs + (roleId to next))
    }
}

data class SingingPetRoleConfig(
    val syncWithMusic: Boolean = true,
    val useMicLipSync: Boolean = false,
    val autoWander: Boolean = false,
    val bounceStrength: Float = 0.5f,
    val sizeDp: Float = 88f,
    val opacity: Float = 1.0f,
    val sensitivity: Float = 1.0f,
)

data class SingingPetSettings(
    val enabled: Boolean = false,
    val sizeDp: Float = 88f,
    val syncWithMusic: Boolean = true,
    val useMicLipSync: Boolean = false,
    val autoWander: Boolean = false,
    val sensitivity: Float = 1.0f,
    val opacity: Float = 1.0f,
    val touchPassthrough: Boolean = false,
    val roleAEnabled: Boolean = true,
    val roleBEnabled: Boolean = false,
    val roleCEnabled: Boolean = false,
    val roleDEnabled: Boolean = false,
    val perRoleConfigs: Map<String, SingingPetRoleConfig> = emptyMap(),
    val extraEnabledRoles: Set<String> = emptySet(),
) {
    fun isRoleEnabled(roleId: String): Boolean =
        when (roleId) {
            "role_a" -> roleAEnabled
            "role_b" -> roleBEnabled
            "role_c" -> roleCEnabled
            "role_d" -> roleDEnabled
            else -> roleId in extraEnabledRoles
        }

    fun withRoleEnabled(
        roleId: String,
        enabled: Boolean,
    ): SingingPetSettings =
        when (roleId) {
            "role_a" -> copy(roleAEnabled = enabled)
            "role_b" -> copy(roleBEnabled = enabled)
            "role_c" -> copy(roleCEnabled = enabled)
            "role_d" -> copy(roleDEnabled = enabled)
            else -> copy(extraEnabledRoles = if (enabled) extraEnabledRoles + roleId else extraEnabledRoles - roleId)
        }

    fun configFor(roleId: String): SingingPetRoleConfig =
        perRoleConfigs[roleId]
            ?: SingingPetRoleConfig(
                syncWithMusic = if (useMicLipSync) false else syncWithMusic,
                useMicLipSync = useMicLipSync,
                autoWander = autoWander,
                bounceStrength = 0.5f,
                sizeDp = sizeDp,
                opacity = opacity,
                sensitivity = sensitivity,
            )

    fun updateRole(
        roleId: String,
        transform: (SingingPetRoleConfig) -> SingingPetRoleConfig,
    ): SingingPetSettings {
        val next = transform(configFor(roleId))
        return copy(perRoleConfigs = perRoleConfigs + (roleId to next))
    }

    fun anyRoleNeedsLipSync(activeRoles: List<String>): Boolean =
        activeRoles.any { val c = configFor(it); c.syncWithMusic || c.useMicLipSync }

    fun anyRoleNeedsMic(activeRoles: List<String>): Boolean =
        activeRoles.any { configFor(it).useMicLipSync }
}

data class CollectionState(
    val totalPoints: Int = 0,
    val lastPlayedGameId: String? = null,
    val jellyAnimationsEnabled: Boolean = true,
    val defaultElasticity: Float = 1.0f,
    val perGameElasticity: Map<String, Float> = emptyMap(),
    val masterVolume: Float = 0.85f,
    val shimejiSettings: ShimejiSettings = ShimejiSettings(),
    val singingPetSettings: SingingPetSettings = SingingPetSettings(),
    val ocRoomState: OcRoomState = OcRoomState(),
    val scoresByGame: Map<String, GameScoreRecord> = emptyMap(),
    val favorites: List<FavoriteEntry> = emptyList(),
    val unlockedAchievements: Map<String, Long> = emptyMap(),
    val audioConfigsByGame: Map<String, GameAudioConfig> = emptyMap(),
    val audioSchemes: List<AudioSchemePreset> = emptyList(),
    val activeAudioSchemeId: String = "default",
    val userAudioLibrary: List<UserAudioLibraryItem> = emptyList(),
    val resumePayloads: Map<String, String> = emptyMap(),
    val lastAudioWarning: String? = null,
    val customShimejiIdleActions: List<CustomShimejiIdleAction> = emptyList(),
    val customOcRoles: List<CustomOcRoleSpec> = emptyList(),
    val roleCustomNames: Map<String, String> = emptyMap(),
)
