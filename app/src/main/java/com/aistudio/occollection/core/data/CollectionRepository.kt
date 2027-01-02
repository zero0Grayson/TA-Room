package com.aistudio.occollection.core.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.aistudio.occollection.core.model.AudioSchemePreset
import com.aistudio.occollection.core.model.AudioSlotKind
import com.aistudio.occollection.core.model.CollectionState
import com.aistudio.occollection.core.model.FavoriteEntry
import com.aistudio.occollection.core.model.FavoriteType
import com.aistudio.occollection.core.model.GameAudioConfig
import com.aistudio.occollection.core.model.GameScoreRecord
import com.aistudio.occollection.core.model.OcOutfitConfig
import com.aistudio.occollection.core.model.OcRoomState
import com.aistudio.occollection.core.model.RoomFurniturePlacement
import com.aistudio.occollection.core.model.ShimejiRoleConfig
import com.aistudio.occollection.core.model.ShimejiSettings
import com.aistudio.occollection.core.model.SingingPetRoleConfig
import com.aistudio.occollection.core.model.SingingPetSettings
import com.aistudio.occollection.core.model.UserAudioLibraryItem
import com.aistudio.occollection.core.model.CustomOcRoleSpec
import com.aistudio.occollection.core.model.CustomShimejiIdleAction
import com.aistudio.occollection.core.model.defaultRoomFurniture
import com.aistudio.occollection.core.model.defaultUnlockedOutfits
import com.aistudio.occollection.core.registry.GameRegistry
import com.aistudio.occollection.shimeji.ShimejiRoleIds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.collectionDataStore: DataStore<Preferences> by
    preferencesDataStore(name = "oc_collection_prefs")

class CollectionRepository(
    private val context: Context,
) {
    private val stateJsonKey = stringPreferencesKey("collection_state_json")
    private val processedRunIds = LinkedHashSet<String>()

    val stateFlow: Flow<CollectionState> =
        context.collectionDataStore.data
            .map { prefs ->
                decodeState(prefs[stateJsonKey]).also { decoded ->
                    ShimejiRoleIds.syncCustomRoles(
                        names = decoded.roleCustomNames,
                        extraIds = decoded.customOcRoles.map { it.id },
                    )
                }
            }.flowOn(Dispatchers.IO)

    suspend fun recordGameStarted(gameId: String) {
        mutate { state ->
            state.copy(lastPlayedGameId = gameId)
        }
    }

    suspend fun submitGameResult(
        gameId: String,
        runId: String,
        score: Int,
        distance: Int = 0,
        timeSeconds: Int = 0,
        levelCleared: Int = 0,
        pointsEarned: Int = (score / 10).coerceIn(5, 80),
        clearResumePayload: Boolean = false,
    ) {
        if (!processedRunIds.add(runId)) return
        if (processedRunIds.size > 200) {
            processedRunIds.iterator().let {
                it.next()
                it.remove()
            }
        }
        mutate { state ->
            val prev = state.scoresByGame[gameId] ?: GameScoreRecord(gameId)
            val updatedRecord =
                prev.copy(
                    highScore = maxOf(prev.highScore, score),
                    bestDistance = maxOf(prev.bestDistance, distance),
                    bestTimeSeconds =
                        if (timeSeconds > 0 && (prev.bestTimeSeconds == 0 || timeSeconds < prev.bestTimeSeconds)) {
                            timeSeconds
                        } else {
                            prev.bestTimeSeconds
                        },
                    maxLevelCleared = maxOf(prev.maxLevelCleared, levelCleared),
                    playCount = prev.playCount + 1,
                    lastPlayedEpochMs = System.currentTimeMillis(),
                    recentScores = (listOf(score) + prev.recentScores).take(20),
                )
            val newScores = state.scoresByGame + (gameId to updatedRecord)
            val newResume =
                if (clearResumePayload) {
                    state.resumePayloads - gameId
                } else {
                    state.resumePayloads
                }
            val starReward = (pointsEarned / 2).coerceIn(5, 35)
            val nextRoom =
                state.ocRoomState.copy(
                    dailyPlaysCount = state.ocRoomState.dailyPlaysCount + 1,
                    starCount = state.ocRoomState.starCount + starReward,
                )
            evaluateAchievements(
                state.copy(
                    totalPoints = state.totalPoints + pointsEarned,
                    lastPlayedGameId = gameId,
                    scoresByGame = newScores,
                    resumePayloads = newResume,
                    ocRoomState = nextRoom,
                ),
            )
        }
    }

    suspend fun saveResumePayload(
        gameId: String,
        payload: String?,
    ) {
        mutate { state ->
            val updated =
                if (payload == null) {
                    state.resumePayloads - gameId
                } else {
                    state.resumePayloads + (gameId to payload)
                }
            state.copy(resumePayloads = updated)
        }
    }

    suspend fun toggleFavorite(
        type: FavoriteType,
        refId: String,
        title: String,
        subtitle: String,
    ) {
        val entryId = "${type.name}:$refId"
        mutate { state ->
            val exists = state.favorites.any { it.id == entryId }
            val nextFavs =
                if (exists) {
                    state.favorites.filterNot { it.id == entryId }
                } else {
                    listOf(FavoriteEntry(entryId, type, refId, title, subtitle)) + state.favorites
                }
            evaluateAchievements(state.copy(favorites = nextFavs))
        }
    }

    suspend fun updateOcRoom(transform: (OcRoomState) -> OcRoomState) {
        mutate { state ->
            evaluateAchievements(state.copy(ocRoomState = transform(state.ocRoomState)))
        }
    }

    suspend fun setJellyAnimationsEnabled(enabled: Boolean) {
        mutate { it.copy(jellyAnimationsEnabled = enabled) }
    }

    suspend fun setDefaultElasticity(value: Float) {
        mutate { it.copy(defaultElasticity = value.coerceIn(0.6f, 1.4f)) }
    }

    suspend fun setGameElasticity(
        gameId: String,
        value: Float,
    ) {
        mutate { state ->
            state.copy(perGameElasticity = state.perGameElasticity + (gameId to value.coerceIn(0.6f, 1.4f)))
        }
    }

    suspend fun setMasterVolume(volume: Float) {
        mutate { it.copy(masterVolume = volume.coerceIn(0f, 1f)) }
    }

    suspend fun updateShimejiSettings(transform: (ShimejiSettings) -> ShimejiSettings) {
        mutate { state -> state.copy(shimejiSettings = transform(state.shimejiSettings)) }
    }

    suspend fun updateSingingPetSettings(transform: (SingingPetSettings) -> SingingPetSettings) {
        mutate { state -> state.copy(singingPetSettings = transform(state.singingPetSettings)) }
    }

    suspend fun upsertCustomIdleAction(action: CustomShimejiIdleAction) {
        mutate { state ->
            val filtered = state.customShimejiIdleActions.filterNot { it.id == action.id }
            state.copy(customShimejiIdleActions = filtered + action)
        }
    }

    suspend fun deleteCustomIdleAction(actionId: String) {
        mutate { state ->
            state.copy(customShimejiIdleActions = state.customShimejiIdleActions.filterNot { it.id == actionId })
        }
    }

    suspend fun renameCustomIdleAction(actionId: String, newName: String) {
        val clean = newName.trim().ifBlank { return }
        mutate { state ->
            state.copy(
                customShimejiIdleActions =
                    state.customShimejiIdleActions.map { act ->
                        if (act.id == actionId) act.copy(name = clean) else act
                    },
            )
        }
    }

    suspend fun renameRole(roleId: String, newName: String) {
        val clean = newName.trim().take(16).ifBlank { return }
        mutate { state ->
            val nextNames = state.roleCustomNames + (roleId to clean)
            val nextCustoms =
                state.customOcRoles.map { c ->
                    if (c.id == roleId) c.copy(name = clean) else c
                }
            val nextRoom =
                if (state.ocRoomState.activeOcId == roleId) {
                    state.ocRoomState.copy(ocName = clean)
                } else {
                    state.ocRoomState
                }
            state.copy(
                roleCustomNames = nextNames,
                customOcRoles = nextCustoms,
                ocRoomState = nextRoom,
            )
        }
    }

    suspend fun createCustomRole(
        name: String,
        enableShimeji: Boolean = true,
        enableSingingPet: Boolean = true,
        primaryColorHex: Long = 0xFFA5F3FC,
        accentColorHex: Long = 0xFF0EA5E9,
        hairColorHex: Long = 0xFF334155,
    ): CustomOcRoleSpec {
        var createdSpec: CustomOcRoleSpec? = null
        mutate { state ->
            val usedNumbers =
                state.customOcRoles.mapNotNull { it.id.removePrefix("role_").toIntOrNull() }.toSet()
            var nextNum = 5
            while (nextNum in usedNumbers) nextNum++
            val newId = "role_$nextNum"
            val finalName = name.trim().take(16).ifBlank { "角色 $nextNum" }
            val spec =
                CustomOcRoleSpec(
                    id = newId,
                    name = finalName,
                    primaryColorHex = primaryColorHex,
                    accentColorHex = accentColorHex,
                    hairColorHex = hairColorHex,
                    hasShimeji = enableShimeji,
                    hasSingingPet = enableSingingPet,
                )
            createdSpec = spec
            val nextShimeji =
                if (enableShimeji) {
                    state.shimejiSettings.withRoleEnabled(newId, true)
                } else {
                    state.shimejiSettings
                }
            val nextSinging =
                if (enableSingingPet) {
                    state.singingPetSettings.withRoleEnabled(newId, true)
                } else {
                    state.singingPetSettings
                }
            state.copy(
                customOcRoles = state.customOcRoles + spec,
                roleCustomNames = state.roleCustomNames + (newId to finalName),
                shimejiSettings = nextShimeji,
                singingPetSettings = nextSinging,
            )
        }
        return createdSpec ?: CustomOcRoleSpec(id = "role_5", name = name.trim().ifBlank { "角色 5" })
    }

    suspend fun deleteCustomRole(roleId: String) {
        if (roleId in ShimejiRoleIds.defaultOrder) return
        mutate { state ->
            val nextCustom = state.customOcRoles.filterNot { it.id == roleId }
            val nextNames = state.roleCustomNames - roleId
            val nextRoom =
                if (state.ocRoomState.activeOcId == roleId) {
                    val fallbackName = nextNames["role_a"] ?: "角色 1"
                    state.ocRoomState.copy(activeOcId = "role_a", ocName = fallbackName)
                } else {
                    state.ocRoomState
                }
            state.copy(
                customOcRoles = nextCustom,
                roleCustomNames = nextNames,
                shimejiSettings = state.shimejiSettings.withRoleEnabled(roleId, false),
                singingPetSettings = state.singingPetSettings.withRoleEnabled(roleId, false),
                ocRoomState = nextRoom,
            )
        }
    }

    suspend fun updateGameAudioConfig(
        gameId: String,
        transform: (GameAudioConfig) -> GameAudioConfig,
    ) {
        mutate { state ->
            val current = state.audioConfigsByGame[gameId] ?: GameAudioConfig(gameId)
            state.copy(audioConfigsByGame = state.audioConfigsByGame + (gameId to transform(current)))
        }
    }

    suspend fun addUserAudioLibraryItem(item: UserAudioLibraryItem) {
        mutate { state ->
            state.copy(userAudioLibrary = (listOf(item) + state.userAudioLibrary).distinctBy { it.filePath })
        }
    }

    /**
     * Restores ONLY the target game's audio config to default WITHOUT deleting user-imported audio files.
     */
    suspend fun restoreDefaultGameAudio(gameId: String) {
        mutate { state ->
            state.copy(audioConfigsByGame = state.audioConfigsByGame - gameId)
        }
    }

    suspend fun saveAudioSchemePreset(name: String) {
        val clean = name.trim().ifEmpty { "方案 ${System.currentTimeMillis() % 1000}" }
        mutate { state ->
            val id = "scheme_${System.currentTimeMillis()}"
            val preset =
                AudioSchemePreset(
                    id = id,
                    name = clean,
                    masterVolume = state.masterVolume,
                    perGameConfigs = state.audioConfigsByGame,
                )
            state.copy(
                audioSchemes = listOf(preset) + state.audioSchemes.take(8),
                activeAudioSchemeId = id,
            )
        }
    }

    suspend fun applyAudioSchemePreset(presetId: String) {
        mutate { state ->
            if (presetId == "default") {
                return@mutate state.copy(
                    activeAudioSchemeId = "default",
                    masterVolume = 0.85f,
                    audioConfigsByGame = emptyMap(),
                )
            }
            val found = state.audioSchemes.find { it.id == presetId } ?: return@mutate state
            state.copy(
                activeAudioSchemeId = found.id,
                masterVolume = found.masterVolume,
                audioConfigsByGame = found.perGameConfigs,
            )
        }
    }

    private fun evaluateAchievements(state: CollectionState): CollectionState {
        val unlocked = state.unlockedAchievements.toMutableMap()
        var bonusPoints = 0
        val now = System.currentTimeMillis()

        fun unlock(id: String) {
            if (!unlocked.containsKey(id)) {
                unlocked[id] = now
                bonusPoints += GameRegistry.achievements.find { it.id == id }?.pointsReward ?: 0
            }
        }

        val totalPlays = state.scoresByGame.values.sumOf { it.playCount }
        val distinctGamesPlayed = state.scoresByGame.values.count { it.playCount > 0 }
        if (totalPlays >= 1) unlock("ach_first_play")
        if (distinctGamesPlayed >= 3) unlock("ach_multi_3")
        if ((state.scoresByGame[GameRegistry.GAME_SUIKA_MERGE]?.highScore ?: 0) >= 300) unlock("ach_suika_300")
        if ((state.scoresByGame[GameRegistry.GAME_2048]?.highScore ?: 0) >= 128) unlock("ach_2048_128")
        if ((state.scoresByGame[GameRegistry.GAME_WHACK_A_MOLE]?.highScore ?: 0) >= 12) unlock("ach_mole_12")
        if ((state.scoresByGame[GameRegistry.GAME_MEMORY_FLIP]?.playCount ?: 0) >= 1 &&
            (state.scoresByGame[GameRegistry.GAME_MEMORY_FLIP]?.highScore ?: 0) > 0
        ) {
            unlock("ach_memory_win")
        }
        if ((state.scoresByGame[GameRegistry.GAME_NIGHT_PATROL]?.highScore ?: 0) >= 5) unlock("ach_night_patrol")
        if (state.ocRoomState.dailyRoomInteractCount >= 1) unlock("ach_room_stylist")
        if (state.favorites.size >= 3) unlock("ach_collector")

        return state.copy(
            totalPoints = state.totalPoints + bonusPoints,
            unlockedAchievements = unlocked,
        )
    }

    private suspend fun mutate(block: (CollectionState) -> CollectionState) {
        context.collectionDataStore.edit { prefs ->
            val current = decodeState(prefs[stateJsonKey])
            val next = block(current)
            ShimejiRoleIds.syncCustomRoles(
                names = next.roleCustomNames,
                extraIds = next.customOcRoles.map { it.id },
            )
            prefs[stateJsonKey] = encodeState(next)
        }
    }

    private fun decodeState(raw: String?): CollectionState {
        if (raw.isNullOrBlank()) return CollectionState()
        return runCatching {
            val root = JSONObject(raw)
            val scoresObj = root.optJSONObject("scoresByGame") ?: JSONObject()
            val scoresMap = mutableMapOf<String, GameScoreRecord>()
            scoresObj.keys().forEach { gid ->
                val obj = scoresObj.getJSONObject(gid)
                val recentArr = obj.optJSONArray("recentScores") ?: JSONArray()
                val recent = List(recentArr.length()) { idx -> recentArr.optInt(idx, 0) }
                scoresMap[gid] =
                    GameScoreRecord(
                        gameId = gid,
                        highScore = obj.optInt("highScore", 0),
                        bestDistance = obj.optInt("bestDistance", 0),
                        bestTimeSeconds = obj.optInt("bestTimeSeconds", 0),
                        maxLevelCleared = obj.optInt("maxLevelCleared", 0),
                        playCount = obj.optInt("playCount", 0),
                        lastPlayedEpochMs = obj.optLong("lastPlayedEpochMs", 0L),
                        recentScores = recent,
                    )
            }

            val favArr = root.optJSONArray("favorites") ?: JSONArray()
            val favs =
                List(favArr.length()) { idx ->
                    val f = favArr.getJSONObject(idx)
                    val type = runCatching { FavoriteType.valueOf(f.optString("type")) }.getOrDefault(FavoriteType.GAME)
                    FavoriteEntry(
                        id = f.optString("id"),
                        type = type,
                        refId = f.optString("refId"),
                        title = f.optString("title"),
                        subtitle = f.optString("subtitle"),
                    )
                }

            val achObj = root.optJSONObject("unlockedAchievements") ?: JSONObject()
            val achMap = mutableMapOf<String, Long>()
            achObj.keys().forEach { k -> achMap[k] = achObj.optLong(k, 0L) }

            val shimejiObj = root.optJSONObject("shimejiSettings")
            val shimeji =
                if (shimejiObj != null) {
                    val defSize = shimejiObj.optDouble("sizeDp", 84.0).toFloat()
                    val defOpacity = shimejiObj.optDouble("opacity", 1.0).toFloat().coerceIn(0.15f, 1.0f)
                    val defLock = shimejiObj.optString("poseLockMode", "FREE").ifBlank { "FREE" }
                    val roleMap = mutableMapOf<String, ShimejiRoleConfig>()
                    shimejiObj.optJSONObject("perRoleConfigs")?.let { perObj ->
                        perObj.keys().forEach { rid ->
                            val r = perObj.optJSONObject(rid) ?: return@forEach
                            roleMap[rid] =
                                ShimejiRoleConfig(
                                    poseLockMode = r.optString("poseLockMode", defLock).ifBlank { "FREE" },
                                    sizeDp = r.optDouble("sizeDp", defSize.toDouble()).toFloat().coerceIn(52f, 180f),
                                    opacity = r.optDouble("opacity", defOpacity.toDouble()).toFloat().coerceIn(0.15f, 1.0f),
                                )
                        }
                    }
                    ShimejiSettings(
                        enabled = shimejiObj.optBoolean("enabled", true),
                        sizeDp = defSize,
                        speedMultiplier = shimejiObj.optDouble("speedMultiplier", 1.0).toFloat(),
                        peekProbability = shimejiObj.optDouble("peekProbability", 0.25).toFloat(),
                        sleepProbability = shimejiObj.optDouble("sleepProbability", 0.20).toFloat(),
                        climbProbability = shimejiObj.optDouble("climbProbability", 0.30).toFloat(),
                        opacity = defOpacity,
                        touchPassthrough = shimejiObj.optBoolean("touchPassthrough", false),
                        roleAEnabled = shimejiObj.optBoolean("roleAEnabled", true),
                        roleBEnabled = shimejiObj.optBoolean("roleBEnabled", true),
                        roleCEnabled = shimejiObj.optBoolean("roleCEnabled", false),
                        roleDEnabled = shimejiObj.optBoolean("roleDEnabled", false),
                        hugProbability = shimejiObj.optDouble("hugProbability", 0.25).toFloat().coerceIn(0f, 1.0f),
                        poseLockMode = defLock,
                        perRoleConfigs = roleMap,
                        extraEnabledRoles =
                            shimejiObj.optJSONArray("extraEnabledRoles")?.let { arr ->
                                List(arr.length()) { arr.optString(it) }.filter { it.isNotBlank() }.toSet()
                            } ?: emptySet(),
                    )
                } else {
                    ShimejiSettings()
                }

            val singingObj = root.optJSONObject("singingPetSettings")
            val singingPet =
                if (singingObj != null) {
                    val defSize = singingObj.optDouble("sizeDp", 88.0).toFloat()
                    val defMic = singingObj.optBoolean("useMicLipSync", false)
                    val defSync = if (defMic) false else singingObj.optBoolean("syncWithMusic", true)
                    val defWander = singingObj.optBoolean("autoWander", false)
                    val defSens = singingObj.optDouble("sensitivity", 1.0).toFloat()
                    val defOpacity = singingObj.optDouble("opacity", 1.0).toFloat().coerceIn(0.15f, 1.0f)
                    val roleMap = mutableMapOf<String, SingingPetRoleConfig>()
                    singingObj.optJSONObject("perRoleConfigs")?.let { perObj ->
                        perObj.keys().forEach { rid ->
                            val r = perObj.optJSONObject(rid) ?: return@forEach
                            val rMic = r.optBoolean("useMicLipSync", defMic)
                            val rSync = if (rMic) false else r.optBoolean("syncWithMusic", defSync)
                            roleMap[rid] =
                                SingingPetRoleConfig(
                                    syncWithMusic = rSync,
                                    useMicLipSync = rMic,
                                    autoWander = r.optBoolean("autoWander", defWander),
                                    bounceStrength = r.optDouble("bounceStrength", 0.5).toFloat().coerceIn(0f, 1.0f),
                                    sizeDp = r.optDouble("sizeDp", defSize.toDouble()).toFloat().coerceIn(52f, 180f),
                                    opacity = r.optDouble("opacity", defOpacity.toDouble()).toFloat().coerceIn(0.15f, 1.0f),
                                    sensitivity = r.optDouble("sensitivity", defSens.toDouble()).toFloat().coerceIn(0.5f, 2.0f),
                                )
                        }
                    }
                    SingingPetSettings(
                        enabled = singingObj.optBoolean("enabled", false),
                        sizeDp = defSize,
                        syncWithMusic = defSync,
                        useMicLipSync = defMic,
                        autoWander = defWander,
                        sensitivity = defSens,
                        opacity = defOpacity,
                        touchPassthrough = singingObj.optBoolean("touchPassthrough", false),
                        roleAEnabled = singingObj.optBoolean("roleAEnabled", true),
                        roleBEnabled = singingObj.optBoolean("roleBEnabled", false),
                        roleCEnabled = singingObj.optBoolean("roleCEnabled", false),
                        roleDEnabled = singingObj.optBoolean("roleDEnabled", false),
                        perRoleConfigs = roleMap,
                        extraEnabledRoles =
                            singingObj.optJSONArray("extraEnabledRoles")?.let { arr ->
                                List(arr.length()) { arr.optString(it) }.filter { it.isNotBlank() }.toSet()
                            } ?: emptySet(),
                    )
                } else {
                    SingingPetSettings()
                }

            val roomObj = root.optJSONObject("ocRoomState")
            val room =
                if (roomObj != null) {
                    val outfitObj = roomObj.optJSONObject("outfit") ?: JSONObject()
                    val furnArr = roomObj.optJSONArray("furniture")
                    val furnList =
                        if (furnArr != null) {
                            List(furnArr.length()) { idx ->
                                val item = furnArr.getJSONObject(idx)
                                RoomFurniturePlacement(
                                    id = item.optString("id"),
                                    kindId = item.optString("kindId"),
                                    label = item.optString("label"),
                                    xFraction = item.optDouble("xFraction", 0.5).toFloat(),
                                    yFraction = item.optDouble("yFraction", 0.7).toFloat(),
                                    colorHex = item.optLong("colorHex", 0xFFFFB5C5),
                                )
                            }
                        } else {
                            defaultRoomFurniture()
                        }
                    val albumArr = roomObj.optJSONArray("albumNotes") ?: JSONArray()
                    val albumList = List(albumArr.length()) { idx -> albumArr.optString(idx) }
                    val customRolesArr = root.optJSONArray("customOcRoles") ?: JSONArray()
                    val customRoleIds =
                        List(customRolesArr.length()) { idx ->
                            customRolesArr.optJSONObject(idx)?.optString("id", "").orEmpty()
                        }.filter { it.isNotBlank() }.toSet()

                    val extraShimeji =
                        shimejiObj?.optJSONArray("extraEnabledRoles")?.let { arr ->
                            List(arr.length()) { arr.optString(it) }.filter { it.isNotBlank() }.toSet()
                        } ?: emptySet()
                    val extraSinging =
                        singingObj?.optJSONArray("extraEnabledRoles")?.let { arr ->
                            List(arr.length()) { arr.optString(it) }.filter { it.isNotBlank() }.toSet()
                        } ?: emptySet()

                    val rawOcId = roomObj.optString("activeOcId", "role_a")
                    val migratedOcId =
                        when (rawOcId) {
                            "oc_fish_snack", "oc_nightwing" -> "role_a"
                            "oc_mint" -> "role_b"
                            "oc_taro" -> "role_c"
                            "oc_mochi" -> "role_d"
                            "role_a", "role_b", "role_c", "role_d" -> rawOcId
                            else -> if (rawOcId in customRoleIds) rawOcId else "role_a"
                        }
                    val rawOcName = roomObj.optString("ocName", "角色 1")
                    val migratedName =
                        if (rawOcName == "小鱼干" || rawOcName.isBlank()) "角色 1" else rawOcName
                    val _unusedExtraShimeji = extraShimeji
                    val _unusedExtraSinging = extraSinging
                    val unlockedOutfits =
                        roomObj.optJSONArray("unlockedOutfitIds")?.let { arr ->
                            List(arr.length()) { arr.optString(it) }.filter { it.isNotBlank() }.toSet()
                        } ?: defaultUnlockedOutfits()
                    val unlockedSnacks =
                        roomObj.optJSONArray("unlockedSnackIds")?.let { arr ->
                            List(arr.length()) { arr.optString(it) }.filter { it.isNotBlank() }.toSet()
                        } ?: setOf("snack_pudding", "snack_strawberry")
                    val tableSnacks =
                        roomObj.optJSONArray("activeTableSnackIds")?.let { arr ->
                            List(arr.length()) { arr.optString(it) }.filter { it.isNotBlank() }
                        } ?: listOf("snack_pudding", "snack_strawberry")
                    val quotesMap = mutableMapOf<String, List<String>>()
                    roomObj.optJSONObject("customQuotesByRole")?.let { qObj ->
                        qObj.keys().forEach { rid ->
                            val qArr = qObj.optJSONArray(rid) ?: return@forEach
                            val list = List(qArr.length()) { qArr.optString(it) }.filter { it.isNotBlank() }
                            if (list.isNotEmpty()) quotesMap[rid] = list
                        }
                    }
                    OcRoomState(
                        activeOcId = migratedOcId,
                        ocName = migratedName,
                        starCount = roomObj.optInt("starCount", 60),
                        level = roomObj.optInt("level", 5),
                        currentXp = roomObj.optInt("currentXp", 120),
                        maxXp = roomObj.optInt("maxXp", 300),
                        expressionId = roomObj.optString("expressionId", "happy"),
                        actionId = roomObj.optString("actionId", "idle_bounce"),
                        affinity = roomObj.optInt("affinity", 120),
                        mood = roomObj.optInt("mood", 90),
                        satiety = roomObj.optInt("satiety", 85),
                        wallpaperId = roomObj.optString("wallpaperId", "wall_night_city"),
                        floorId = roomObj.optString("floorId", "floor_cozy_carpet"),
                        outfit =
                            OcOutfitConfig(
                                hairId = outfitObj.optString("hairId", "hair_jelly_bob"),
                                topId = outfitObj.optString("topId", "top_hoodie_mint"),
                                bottomId = outfitObj.optString("bottomId", "bottom_shorts_cream"),
                                shoesId = outfitObj.optString("shoesId", "shoes_sneaker_berry"),
                                accessoryId = outfitObj.optString("accessoryId", "acc_star_clip"),
                            ),
                        furniture = furnList,
                        albumNotes = albumList.ifEmpty { listOf("初到温馨小屋的第一张纪念照") },
                        dailyCheckInDone = roomObj.optBoolean("dailyCheckInDone", false),
                        dailyPlaysCount = roomObj.optInt("dailyPlaysCount", 0),
                        dailyRoomInteractCount = roomObj.optInt("dailyRoomInteractCount", 0),
                        unlockedOutfitIds = unlockedOutfits + defaultUnlockedOutfits(),
                        unlockedSnackIds = unlockedSnacks + setOf("snack_pudding", "snack_strawberry"),
                        activeTableSnackIds = tableSnacks.ifEmpty { listOf("snack_pudding", "snack_strawberry") },
                        customQuotesByRole = quotesMap,
                        roomSingingEnabled = roomObj.optBoolean("roomSingingEnabled", false),
                        roomMicLipSyncEnabled = roomObj.optBoolean("roomMicLipSyncEnabled", false) && !roomObj.optBoolean("roomSingingEnabled", false),
                        earStyleId = roomObj.optString("earStyleId", "ears_none"),
                        roomMascotStyle = roomObj.optString("roomMascotStyle", "shimeji").ifBlank { "shimeji" },
                    )
                } else {
                    OcRoomState()
                }

            val audioMap = decodeAudioConfigs(root.optJSONObject("audioConfigsByGame"))
            val schemesArr = root.optJSONArray("audioSchemes") ?: JSONArray()
            val schemes =
                List(schemesArr.length()) { idx ->
                    val s = schemesArr.getJSONObject(idx)
                    AudioSchemePreset(
                        id = s.optString("id"),
                        name = s.optString("name"),
                        masterVolume = s.optDouble("masterVolume", 0.85).toFloat(),
                        perGameConfigs = decodeAudioConfigs(s.optJSONObject("perGameConfigs")),
                    )
                }

            val libArr = root.optJSONArray("userAudioLibrary") ?: JSONArray()
            val lib =
                List(libArr.length()) { idx ->
                    val l = libArr.getJSONObject(idx)
                    UserAudioLibraryItem(
                        id = l.optString("id"),
                        fileName = l.optString("fileName"),
                        filePath = l.optString("filePath"),
                        isSfx = l.optBoolean("isSfx", false),
                    )
                }

            val resumeObj = root.optJSONObject("resumePayloads") ?: JSONObject()
            val resumeMap = mutableMapOf<String, String>()
            resumeObj.keys().forEach { k -> resumeMap[k] = resumeObj.optString(k) }

            val elastObj = root.optJSONObject("perGameElasticity") ?: JSONObject()
            val elastMap = mutableMapOf<String, Float>()
            elastObj.keys().forEach { k -> elastMap[k] = elastObj.optDouble(k, 1.0).toFloat() }

            val customIdleArr = root.optJSONArray("customShimejiIdleActions") ?: JSONArray()
            val customIdles =
                List(customIdleArr.length()) { idx ->
                    val o = customIdleArr.getJSONObject(idx)
                    CustomShimejiIdleAction(
                        id = o.optString("id"),
                        name = o.optString("name", "自定义动作"),
                        roleId = o.optString("roleId", "role_a"),
                        frameCount = o.optInt("frameCount", 0),
                    )
                }.filter { it.id.isNotBlank() }

            val customRolesArr = root.optJSONArray("customOcRoles") ?: JSONArray()
            val customRoles =
                List(customRolesArr.length()) { idx ->
                    val o = customRolesArr.getJSONObject(idx)
                    CustomOcRoleSpec(
                        id = o.optString("id"),
                        name = o.optString("name", "新角色"),
                        primaryColorHex = o.optLong("primaryColorHex", 0xFFA5F3FC),
                        accentColorHex = o.optLong("accentColorHex", 0xFF0EA5E9),
                        hairColorHex = o.optLong("hairColorHex", 0xFF334155),
                        hasShimeji = o.optBoolean("hasShimeji", true),
                        hasSingingPet = o.optBoolean("hasSingingPet", true),
                    )
                }.filter { it.id.isNotBlank() }

            val roleNamesObj = root.optJSONObject("roleCustomNames") ?: JSONObject()
            val roleNamesMap = mutableMapOf<String, String>()
            roleNamesObj.keys().forEach { rid ->
                val v = roleNamesObj.optString(rid).trim()
                if (v.isNotBlank()) roleNamesMap[rid] = v
            }

            CollectionState(
                totalPoints = root.optInt("totalPoints", 0),
                lastPlayedGameId = root.optString("lastPlayedGameId", "").ifBlank { null },
                jellyAnimationsEnabled = root.optBoolean("jellyAnimationsEnabled", true),
                defaultElasticity = root.optDouble("defaultElasticity", 1.0).toFloat(),
                perGameElasticity = elastMap,
                masterVolume = root.optDouble("masterVolume", 0.85).toFloat(),
                shimejiSettings = shimeji,
                singingPetSettings = singingPet,
                ocRoomState = room,
                scoresByGame = scoresMap,
                favorites = favs,
                unlockedAchievements = achMap,
                audioConfigsByGame = audioMap,
                audioSchemes = schemes,
                activeAudioSchemeId = root.optString("activeAudioSchemeId", "default"),
                userAudioLibrary = lib,
                resumePayloads = resumeMap,
                customShimejiIdleActions = customIdles,
                customOcRoles = customRoles,
                roleCustomNames = roleNamesMap,
            )
        }.getOrElse { CollectionState() }
    }

    private fun decodeAudioConfigs(obj: JSONObject?): Map<String, GameAudioConfig> {
        if (obj == null) return emptyMap()
        val result = mutableMapOf<String, GameAudioConfig>()
        obj.keys().forEach { gid ->
            val g = obj.getJSONObject(gid)
            val pathsObj = g.optJSONObject("customPaths") ?: JSONObject()
            val namesObj = g.optJSONObject("customDisplayNames") ?: JSONObject()
            val paths = mutableMapOf<AudioSlotKind, String>()
            val names = mutableMapOf<AudioSlotKind, String>()
            pathsObj.keys().forEach { k ->
                runCatching { AudioSlotKind.valueOf(k) }.getOrNull()?.let { slot ->
                    paths[slot] = pathsObj.optString(k)
                }
            }
            namesObj.keys().forEach { k ->
                runCatching { AudioSlotKind.valueOf(k) }.getOrNull()?.let { slot ->
                    names[slot] = namesObj.optString(k)
                }
            }
            result[gid] =
                GameAudioConfig(
                    gameId = gid,
                    bgmEnabled = g.optBoolean("bgmEnabled", true),
                    sfxEnabled = g.optBoolean("sfxEnabled", true),
                    bgmVolume = g.optDouble("bgmVolume", 0.75).toFloat(),
                    sfxVolume = g.optDouble("sfxVolume", 0.85).toFloat(),
                    customPaths = paths,
                    customDisplayNames = names,
                )
        }
        return result
    }

    private fun encodeState(state: CollectionState): String {
        val root = JSONObject()
        root.put("totalPoints", state.totalPoints)
        root.put("lastPlayedGameId", state.lastPlayedGameId ?: "")
        root.put("jellyAnimationsEnabled", state.jellyAnimationsEnabled)
        root.put("defaultElasticity", state.defaultElasticity.toDouble())
        root.put("masterVolume", state.masterVolume.toDouble())
        root.put("activeAudioSchemeId", state.activeAudioSchemeId)

        val elastObj = JSONObject()
        state.perGameElasticity.forEach { (k, v) -> elastObj.put(k, v.toDouble()) }
        root.put("perGameElasticity", elastObj)

        val scoresObj = JSONObject()
        state.scoresByGame.forEach { (gid, rec) ->
            scoresObj.put(
                gid,
                JSONObject().apply {
                    put("highScore", rec.highScore)
                    put("bestDistance", rec.bestDistance)
                    put("bestTimeSeconds", rec.bestTimeSeconds)
                    put("maxLevelCleared", rec.maxLevelCleared)
                    put("playCount", rec.playCount)
                    put("lastPlayedEpochMs", rec.lastPlayedEpochMs)
                    put("recentScores", JSONArray(rec.recentScores))
                },
            )
        }
        root.put("scoresByGame", scoresObj)

        val favArr = JSONArray()
        state.favorites.forEach { f ->
            favArr.put(
                JSONObject().apply {
                    put("id", f.id)
                    put("type", f.type.name)
                    put("refId", f.refId)
                    put("title", f.title)
                    put("subtitle", f.subtitle)
                },
            )
        }
        root.put("favorites", favArr)

        val achObj = JSONObject()
        state.unlockedAchievements.forEach { (k, v) -> achObj.put(k, v) }
        root.put("unlockedAchievements", achObj)

        root.put(
            "shimejiSettings",
            JSONObject().apply {
                put("enabled", state.shimejiSettings.enabled)
                put("sizeDp", state.shimejiSettings.sizeDp.toDouble())
                put("speedMultiplier", state.shimejiSettings.speedMultiplier.toDouble())
                put("peekProbability", state.shimejiSettings.peekProbability.toDouble())
                put("sleepProbability", state.shimejiSettings.sleepProbability.toDouble())
                put("climbProbability", state.shimejiSettings.climbProbability.toDouble())
                put("opacity", state.shimejiSettings.opacity.toDouble())
                put("touchPassthrough", state.shimejiSettings.touchPassthrough)
                put("roleAEnabled", state.shimejiSettings.roleAEnabled)
                put("roleBEnabled", state.shimejiSettings.roleBEnabled)
                put("roleCEnabled", state.shimejiSettings.roleCEnabled)
                put("roleDEnabled", state.shimejiSettings.roleDEnabled)
                put("hugProbability", state.shimejiSettings.hugProbability.toDouble())
                put("poseLockMode", state.shimejiSettings.poseLockMode)
                val perObj = JSONObject()
                state.shimejiSettings.perRoleConfigs.forEach { (rid, rc) ->
                    perObj.put(
                        rid,
                        JSONObject().apply {
                            put("poseLockMode", rc.poseLockMode)
                            put("sizeDp", rc.sizeDp.toDouble())
                            put("opacity", rc.opacity.toDouble())
                        },
                    )
                }
                put("perRoleConfigs", perObj)
                put("extraEnabledRoles", JSONArray(state.shimejiSettings.extraEnabledRoles.toList()))
            },
        )

        root.put(
            "singingPetSettings",
            JSONObject().apply {
                put("enabled", state.singingPetSettings.enabled)
                put("sizeDp", state.singingPetSettings.sizeDp.toDouble())
                put("syncWithMusic", state.singingPetSettings.syncWithMusic)
                put("useMicLipSync", state.singingPetSettings.useMicLipSync)
                put("autoWander", state.singingPetSettings.autoWander)
                put("sensitivity", state.singingPetSettings.sensitivity.toDouble())
                put("opacity", state.singingPetSettings.opacity.toDouble())
                put("touchPassthrough", state.singingPetSettings.touchPassthrough)
                put("roleAEnabled", state.singingPetSettings.roleAEnabled)
                put("roleBEnabled", state.singingPetSettings.roleBEnabled)
                put("roleCEnabled", state.singingPetSettings.roleCEnabled)
                put("roleDEnabled", state.singingPetSettings.roleDEnabled)
                val perObj = JSONObject()
                state.singingPetSettings.perRoleConfigs.forEach { (rid, rc) ->
                    perObj.put(
                        rid,
                        JSONObject().apply {
                            put("syncWithMusic", rc.syncWithMusic)
                            put("useMicLipSync", rc.useMicLipSync)
                            put("autoWander", rc.autoWander)
                            put("bounceStrength", rc.bounceStrength.toDouble())
                            put("sizeDp", rc.sizeDp.toDouble())
                            put("opacity", rc.opacity.toDouble())
                            put("sensitivity", rc.sensitivity.toDouble())
                        },
                    )
                }
                put("perRoleConfigs", perObj)
                put("extraEnabledRoles", JSONArray(state.singingPetSettings.extraEnabledRoles.toList()))
            },
        )

        val room = state.ocRoomState
        root.put(
            "ocRoomState",
            JSONObject().apply {
                put("activeOcId", room.activeOcId)
                put("ocName", room.ocName)
                put("starCount", room.starCount)
                put("level", room.level)
                put("currentXp", room.currentXp)
                put("maxXp", room.maxXp)
                put("expressionId", room.expressionId)
                put("actionId", room.actionId)
                put("affinity", room.affinity)
                put("mood", room.mood)
                put("satiety", room.satiety)
                put("wallpaperId", room.wallpaperId)
                put("floorId", room.floorId)
                put(
                    "outfit",
                    JSONObject().apply {
                        put("hairId", room.outfit.hairId)
                        put("topId", room.outfit.topId)
                        put("bottomId", room.outfit.bottomId)
                        put("shoesId", room.outfit.shoesId)
                        put("accessoryId", room.outfit.accessoryId)
                    },
                )
                put(
                    "furniture",
                    JSONArray().apply {
                        room.furniture.forEach { item ->
                            put(
                                JSONObject().apply {
                                    put("id", item.id)
                                    put("kindId", item.kindId)
                                    put("label", item.label)
                                    put("xFraction", item.xFraction.toDouble())
                                    put("yFraction", item.yFraction.toDouble())
                                    put("colorHex", item.colorHex)
                                },
                            )
                        }
                    },
                )
                put("albumNotes", JSONArray(room.albumNotes))
                put("dailyCheckInDone", room.dailyCheckInDone)
                put("dailyPlaysCount", room.dailyPlaysCount)
                put("dailyRoomInteractCount", room.dailyRoomInteractCount)
                put("unlockedOutfitIds", JSONArray(room.unlockedOutfitIds.toList()))
                put("unlockedSnackIds", JSONArray(room.unlockedSnackIds.toList()))
                put("activeTableSnackIds", JSONArray(room.activeTableSnackIds))
                put("roomSingingEnabled", room.roomSingingEnabled)
                put("roomMicLipSyncEnabled", room.roomMicLipSyncEnabled)
                put("earStyleId", room.earStyleId)
                put("roomMascotStyle", room.roomMascotStyle)
                put(
                    "customQuotesByRole",
                    JSONObject().apply {
                        room.customQuotesByRole.forEach { (rid, list) ->
                            put(rid, JSONArray(list))
                        }
                    },
                )
            },
        )

        root.put("audioConfigsByGame", encodeAudioConfigs(state.audioConfigsByGame))

        val schemesArr = JSONArray()
        state.audioSchemes.forEach { s ->
            schemesArr.put(
                JSONObject().apply {
                    put("id", s.id)
                    put("name", s.name)
                    put("masterVolume", s.masterVolume.toDouble())
                    put("perGameConfigs", encodeAudioConfigs(s.perGameConfigs))
                },
            )
        }
        root.put("audioSchemes", schemesArr)

        val libArr = JSONArray()
        state.userAudioLibrary.forEach { item ->
            libArr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("fileName", item.fileName)
                    put("filePath", item.filePath)
                    put("isSfx", item.isSfx)
                },
            )
        }
        root.put("userAudioLibrary", libArr)

        val resumeObj = JSONObject()
        state.resumePayloads.forEach { (k, v) -> resumeObj.put(k, v) }
        root.put("resumePayloads", resumeObj)

        val customIdleArr = JSONArray()
        state.customShimejiIdleActions.forEach { act ->
            customIdleArr.put(
                JSONObject().apply {
                    put("id", act.id)
                    put("name", act.name)
                    put("roleId", act.roleId)
                    put("frameCount", act.frameCount)
                },
            )
        }
        root.put("customShimejiIdleActions", customIdleArr)

        val customRolesJson = JSONArray()
        state.customOcRoles.forEach { r ->
            customRolesJson.put(
                JSONObject().apply {
                    put("id", r.id)
                    put("name", r.name)
                    put("primaryColorHex", r.primaryColorHex)
                    put("accentColorHex", r.accentColorHex)
                    put("hairColorHex", r.hairColorHex)
                    put("hasShimeji", r.hasShimeji)
                    put("hasSingingPet", r.hasSingingPet)
                },
            )
        }
        root.put("customOcRoles", customRolesJson)

        val roleNamesJson = JSONObject()
        state.roleCustomNames.forEach { (rid, rName) -> roleNamesJson.put(rid, rName) }
        root.put("roleCustomNames", roleNamesJson)

        return root.toString()
    }

    private fun encodeAudioConfigs(map: Map<String, GameAudioConfig>): JSONObject {
        val obj = JSONObject()
        map.forEach { (gid, cfg) ->
            obj.put(
                gid,
                JSONObject().apply {
                    put("bgmEnabled", cfg.bgmEnabled)
                    put("sfxEnabled", cfg.sfxEnabled)
                    put("bgmVolume", cfg.bgmVolume.toDouble())
                    put("sfxVolume", cfg.sfxVolume.toDouble())
                    put(
                        "customPaths",
                        JSONObject().apply {
                            cfg.customPaths.forEach { (slot, path) -> put(slot.name, path) }
                        },
                    )
                    put(
                        "customDisplayNames",
                        JSONObject().apply {
                            cfg.customDisplayNames.forEach { (slot, name) -> put(slot.name, name) }
                        },
                    )
                },
            )
        }
        return obj
    }
}
