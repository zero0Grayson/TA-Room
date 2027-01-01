package com.aistudio.occollection.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.aistudio.occollection.core.assets.AssetImportOutcome
import com.aistudio.occollection.core.assets.AssetPipeline
import com.aistudio.occollection.core.audio.CollectionAudioManager
import com.aistudio.occollection.core.data.CollectionRepository
import com.aistudio.occollection.core.model.AssetSlotSpec
import com.aistudio.occollection.core.model.AudioSlotKind
import com.aistudio.occollection.core.model.CollectionState
import com.aistudio.occollection.core.model.FavoriteType
import com.aistudio.occollection.core.model.OcRoomState
import com.aistudio.occollection.core.model.ResolvedAssetEntry
import com.aistudio.occollection.core.model.ShimejiSettings
import com.aistudio.occollection.core.model.SingingPetSettings
import com.aistudio.occollection.core.model.UserAudioLibraryItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CollectionViewModel(
    application: Application,
) : AndroidViewModel(application) {
    private val repository = CollectionRepository(application)
    val assetPipeline = AssetPipeline(application)
    val audioManager = CollectionAudioManager(application)

    val state: StateFlow<CollectionState> =
        repository.stateFlow.stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = CollectionState(),
        )

    private val _roleBPresent = MutableStateFlow(assetPipeline.hasShimejiRoleAssets("role_b"))
    val roleBPresent: StateFlow<Boolean> = _roleBPresent.asStateFlow()

    private val _roleCPresent = MutableStateFlow(assetPipeline.hasShimejiRoleAssets("role_c"))
    val roleCPresent: StateFlow<Boolean> = _roleCPresent.asStateFlow()

    private val _roleDPresent = MutableStateFlow(assetPipeline.hasShimejiRoleAssets("role_d"))
    val roleDPresent: StateFlow<Boolean> = _roleDPresent.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _assetRefreshTick = MutableStateFlow(0)
    val assetRefreshTick: StateFlow<Int> = _assetRefreshTick.asStateFlow()

    fun dismissStatusBanner() {
        _statusBanner.value = null
    }

    fun onForegroundChanged(foreground: Boolean) {
        audioManager.onForegroundChanged(foreground)
    }

    fun playJellyClick(gameId: String = "collection_ui") {
        val s = state.value
        audioManager.playGameSfx(
            masterVolume = s.masterVolume,
            config = s.audioConfigsByGame[gameId],
            slot = AudioSlotKind.CLICK_SFX,
            onAudioError = { _statusBanner.value = it },
        )
    }

    fun playJellySuccess(gameId: String) {
        val s = state.value
        audioManager.playGameSfx(
            masterVolume = s.masterVolume,
            config = s.audioConfigsByGame[gameId],
            slot = AudioSlotKind.SUCCESS_SFX,
            onAudioError = { _statusBanner.value = it },
        )
    }

    fun playJellyCollision(gameId: String) {
        val s = state.value
        audioManager.playGameSfx(
            masterVolume = s.masterVolume,
            config = s.audioConfigsByGame[gameId],
            slot = AudioSlotKind.COLLISION_SFX,
            onAudioError = { _statusBanner.value = it },
        )
    }

    fun playJellyFail(gameId: String) {
        val s = state.value
        audioManager.playGameSfx(
            masterVolume = s.masterVolume,
            config = s.audioConfigsByGame[gameId],
            slot = AudioSlotKind.FAIL_SFX,
            onAudioError = { _statusBanner.value = it },
        )
    }

    fun syncActiveGameBgm(gameId: String?) {
        val s = state.value
        if (gameId == null) {
            audioManager.syncGameBgm(s.masterVolume, null)
        } else {
            audioManager.syncGameBgm(
                masterVolume = s.masterVolume,
                config = s.audioConfigsByGame[gameId],
                onAudioError = { _statusBanner.value = it },
            )
        }
    }

    fun recordGameStarted(gameId: String) {
        viewModelScope.launch { repository.recordGameStarted(gameId) }
    }

    fun submitGameResult(
        gameId: String,
        runId: String,
        score: Int,
        timeSeconds: Int = 0,
        clearResume: Boolean = false,
    ) {
        viewModelScope.launch {
            repository.submitGameResult(
                gameId = gameId,
                runId = runId,
                score = score,
                timeSeconds = timeSeconds,
                clearResumePayload = clearResume,
            )
        }
    }

    fun saveResumePayload(
        gameId: String,
        payload: String?,
    ) {
        viewModelScope.launch { repository.saveResumePayload(gameId, payload) }
    }

    fun toggleFavorite(
        type: FavoriteType,
        refId: String,
        title: String,
        subtitle: String,
    ) {
        viewModelScope.launch { repository.toggleFavorite(type, refId, title, subtitle) }
    }

    fun updateOcRoom(transform: (OcRoomState) -> OcRoomState) {
        viewModelScope.launch { repository.updateOcRoom(transform) }
    }

    fun setJellyAnimationsEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setJellyAnimationsEnabled(enabled) }
    }

    fun setDefaultElasticity(value: Float) {
        viewModelScope.launch { repository.setDefaultElasticity(value) }
    }

    fun setGameElasticity(
        gameId: String,
        value: Float,
    ) {
        viewModelScope.launch { repository.setGameElasticity(gameId, value) }
    }

    fun setMasterVolume(volume: Float) {
        viewModelScope.launch { repository.setMasterVolume(volume) }
    }

    fun updateShimejiSettings(transform: (ShimejiSettings) -> ShimejiSettings) {
        viewModelScope.launch { repository.updateShimejiSettings(transform) }
    }

    fun updateSingingPetSettings(transform: (SingingPetSettings) -> SingingPetSettings) {
        viewModelScope.launch { repository.updateSingingPetSettings(transform) }
    }

    fun setGameBgmEnabled(
        gameId: String,
        enabled: Boolean,
    ) {
        viewModelScope.launch {
            repository.updateGameAudioConfig(gameId) { it.copy(bgmEnabled = enabled) }
        }
    }

    fun setGameSfxEnabled(
        gameId: String,
        enabled: Boolean,
    ) {
        viewModelScope.launch {
            repository.updateGameAudioConfig(gameId) { it.copy(sfxEnabled = enabled) }
        }
    }

    fun setGameBgmVolume(
        gameId: String,
        volume: Float,
    ) {
        viewModelScope.launch {
            repository.updateGameAudioConfig(gameId) { it.copy(bgmVolume = volume.coerceIn(0f, 1f)) }
        }
    }

    fun setGameSfxVolume(
        gameId: String,
        volume: Float,
    ) {
        viewModelScope.launch {
            repository.updateGameAudioConfig(gameId) { it.copy(sfxVolume = volume.coerceIn(0f, 1f)) }
        }
    }

    fun importGameAudio(
        uri: Uri,
        gameId: String,
        slot: AudioSlotKind,
    ) {
        viewModelScope.launch {
            when (val outcome = assetPipeline.importAudioFileToLibrary(uri)) {
                is AssetImportOutcome.Success -> {
                    repository.addUserAudioLibraryItem(
                        UserAudioLibraryItem(
                            id = "ua_${System.currentTimeMillis()}",
                            fileName = outcome.displayName,
                            filePath = outcome.filePath,
                            isSfx = slot.isSfx,
                        ),
                    )
                    repository.updateGameAudioConfig(gameId) { cfg ->
                        cfg.copy(
                            customPaths = cfg.customPaths + (slot to outcome.filePath),
                            customDisplayNames = cfg.customDisplayNames + (slot to outcome.displayName),
                        )
                    }
                    _statusBanner.value = "已为该游戏导入 ${slot.label}：${outcome.displayName}"
                }
                is AssetImportOutcome.Failure -> {
                    _statusBanner.value = outcome.message
                }
            }
        }
    }

    fun previewAudioSlot(
        gameId: String,
        slot: AudioSlotKind,
    ) {
        val s = state.value
        val path = s.audioConfigsByGame[gameId]?.customPaths?.get(slot)
        audioManager.previewAudioFile(
            path = path,
            volume = s.masterVolume,
            fallbackSlot = slot,
            onAudioError = { _statusBanner.value = it },
        )
    }

    fun restoreDefaultGameAudio(gameId: String) {
        viewModelScope.launch {
            repository.restoreDefaultGameAudio(gameId)
            _statusBanner.value = "已恢复该游戏默认音频配置（您导入的音频文件均已保留）"
        }
    }

    fun saveAudioSchemePreset(name: String) {
        viewModelScope.launch {
            repository.saveAudioSchemePreset(name)
            _statusBanner.value = "已保存音乐方案：$name"
        }
    }

    fun applyAudioSchemePreset(id: String) {
        viewModelScope.launch {
            repository.applyAudioSchemePreset(id)
            _statusBanner.value = "已切换音乐方案"
        }
    }

    fun getResolvedAssets(gameId: String): List<ResolvedAssetEntry> = assetPipeline.resolveGameAssets(gameId)

    fun importAssetSlot(
        uri: Uri,
        spec: AssetSlotSpec,
    ) {
        viewModelScope.launch {
            when (val outcome = assetPipeline.importSlotAsset(uri, spec)) {
                is AssetImportOutcome.Success -> {
                    _assetRefreshTick.value++
                    _statusBanner.value = "已导入正式素材：${spec.displayName}（${outcome.displayName}）"
                }
                is AssetImportOutcome.Failure -> {
                    _statusBanner.value = outcome.message
                }
            }
        }
    }

    fun resetAssetSlotToPlaceholder(spec: AssetSlotSpec) {
        viewModelScope.launch {
            assetPipeline.resetSlotToPlaceholder(spec)
            _assetRefreshTick.value++
            _statusBanner.value = "已恢复几何占位：${spec.displayName}"
        }
    }

    fun importShimejiFrames(
        uris: List<Uri>,
        folderKey: String,
        displayLabel: String,
        roleId: String = "role_a",
    ) {
        viewModelScope.launch {
            when (val outcome = assetPipeline.importShimejiFrames(uris, folderKey, roleId)) {
                is AssetImportOutcome.Success -> {
                    _assetRefreshTick.value++
                    refreshRolePresenceFlags()
                    _statusBanner.value = "桌宠「$displayLabel」${outcome.displayName}"
                }
                is AssetImportOutcome.Failure -> {
                    _statusBanner.value = outcome.message
                }
            }
        }
    }

    fun clearShimejiFrames(
        folderKey: String,
        displayLabel: String,
        roleId: String = "role_a",
    ) {
        viewModelScope.launch {
            assetPipeline.clearShimejiFrames(folderKey, roleId)
            com.aistudio.occollection.shimeji.ShimejiFrameRepositoryCache.reloadRole(roleId)
            _assetRefreshTick.value++
            refreshRolePresenceFlags()
            _statusBanner.value = "已清空「$displayLabel」自定义帧"
        }
    }

    fun autoImportShimejiFramesByFilename(
        roleId: String,
        uris: List<Uri>,
    ) {
        viewModelScope.launch {
            when (val outcome = assetPipeline.autoImportShimejiFramesByFilename(roleId, uris)) {
                is AssetImportOutcome.Success -> {
                    com.aistudio.occollection.shimeji.ShimejiFrameRepositoryCache.reloadRole(roleId)
                    _assetRefreshTick.value++
                    refreshRolePresenceFlags()
                    _statusBanner.value = outcome.displayName
                }
                is AssetImportOutcome.Failure -> {
                    _statusBanner.value = outcome.message
                }
            }
        }
    }

    fun exportRoleAssetsZip(
        roleId: String,
        roleName: String,
        outputUri: Uri,
    ) {
        viewModelScope.launch {
            _statusBanner.value = "正在打包「$roleName」素材压缩包…"
            when (val outcome = assetPipeline.exportRoleAssetsZip(roleId, roleName, outputUri)) {
                is AssetImportOutcome.Success -> _statusBanner.value = outcome.displayName
                is AssetImportOutcome.Failure -> _statusBanner.value = outcome.message
            }
        }
    }

    fun notifyAssetsUpdated(message: String? = null) {
        com.aistudio.occollection.shimeji.SingingPetSpriteRepository.reloadAll()
        _assetRefreshTick.value++
        refreshRolePresenceFlags()
        if (!message.isNullOrBlank()) _statusBanner.value = message
    }

    fun refreshRolePresenceFlags() {
        _roleBPresent.value = assetPipeline.hasShimejiRoleAssets("role_b")
        _roleCPresent.value = assetPipeline.hasShimejiRoleAssets("role_c")
        _roleDPresent.value = assetPipeline.hasShimejiRoleAssets("role_d")
    }

    fun upsertCustomIdleAction(action: com.aistudio.occollection.core.model.CustomShimejiIdleAction) {
        viewModelScope.launch {
            repository.upsertCustomIdleAction(action)
            _assetRefreshTick.value++
        }
    }

    fun deleteCustomIdleAction(action: com.aistudio.occollection.core.model.CustomShimejiIdleAction) {
        viewModelScope.launch {
            assetPipeline.clearDirFrames(assetPipeline.shimejiFrameDir(action.roleId, "custom_${action.id}"))
            repository.deleteCustomIdleAction(action.id)
            _assetRefreshTick.value++
            _statusBanner.value = "已删除动作「${action.name}」"
        }
    }

    fun renameCustomIdleAction(actionId: String, newName: String) {
        viewModelScope.launch {
            repository.renameCustomIdleAction(actionId, newName)
            _statusBanner.value = "已重命名动作"
        }
    }

    fun renameRole(roleId: String, newName: String) {
        val clean = newName.trim().take(16)
        if (clean.isEmpty()) return
        viewModelScope.launch {
            repository.renameRole(roleId, clean)
            _assetRefreshTick.value++
            _statusBanner.value = "已将角色更名为「$clean」"
        }
    }

    fun createCustomRole(
        name: String,
        enableShimeji: Boolean,
        enableSingingPet: Boolean,
        primaryColorHex: Long,
        accentColorHex: Long,
        hairColorHex: Long,
        onCreated: ((com.aistudio.occollection.core.model.CustomOcRoleSpec) -> Unit)? = null,
    ) {
        viewModelScope.launch {
            val spec =
                repository.createCustomRole(
                    name = name,
                    enableShimeji = enableShimeji,
                    enableSingingPet = enableSingingPet,
                    primaryColorHex = primaryColorHex,
                    accentColorHex = accentColorHex,
                    hairColorHex = hairColorHex,
                )
            _assetRefreshTick.value++
            refreshRolePresenceFlags()
            _statusBanner.value = "已新增角色「${spec.name}」，可随时上传 Shimeji 与唱歌桌宠素材"
            onCreated?.invoke(spec)
        }
    }

    fun deleteCustomRole(roleId: String, roleName: String) {
        viewModelScope.launch {
            assetPipeline.clearDirFrames(assetPipeline.shimejiFrameDir(roleId, "stand").parentFile ?: assetPipeline.shimejiFrameDir(roleId, "stand"))
            repository.deleteCustomRole(roleId)
            com.aistudio.occollection.shimeji.SingingPetSpriteRepository.reloadRole(roleId)
            _assetRefreshTick.value++
            refreshRolePresenceFlags()
            _statusBanner.value = "已删除自定义角色「$roleName」"
        }
    }

    fun postBanner(message: String) {
        _statusBanner.value = message
    }

    override fun onCleared() {
        audioManager.release()
    }
}
