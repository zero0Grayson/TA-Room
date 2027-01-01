/* 音频管理：与 GameAudioManager.kt 等价的音量与播放规则
 * 自定义音频保存在容器文件系统时，按在线文档用 readFile 分片读出后转成 data URL 播放。
 */
(function () {
  "use strict";

  var AUDIBLE_THRESHOLD = 0.001;
  var DEFAULT_BGM = "./assets/bgm_main.mp3";
  var SFX_FILES = {
    FLAP: "./assets/sfx_flap.wav",
    HIT: "./assets/sfx_hit.mp3",
    GAME_OVER: "./assets/sfx_gameover.wav",
    BUTTON: "./assets/sfx_button.wav"
  };
  var bgm = null;
  var bgmKey = "";
  var resolvedCache = {};
  var sfxCache = {};
  var config = null;
  var unlockedAudio = false;

  function clamp01(v) { return v < 0 ? 0 : (v > 1 ? 1 : v); }

  function resolveAudioSrc(path) {
    if (!path) return Promise.resolve(DEFAULT_BGM);
    if (path.indexOf("data:") === 0 || path.indexOf("./assets/") === 0 || path.indexOf("http://") === 0 || path.indexOf("https://") === 0) {
      return Promise.resolve(path);
    }
    if (resolvedCache[path]) return resolvedCache[path];
    var miniTool = window.xhs && window.xhs.miniTool;
    if (!miniTool || typeof miniTool.readFile !== "function" || typeof miniTool.getFileStorageInfo !== "function") {
      return Promise.resolve(path);
    }
    var task = miniTool.getFileStorageInfo().then(function (info) {
      var chunkSize = (info && info.readChunkMaxBytes) || 64 * 1024;
      var parts = [];
      var pos = 0;
      function readNext() {
        return miniTool.readFile({ filePath: path, encoding: "base64", position: pos, length: chunkSize })
          .then(function (res) {
            if (res && res.data) parts.push(res.data);
            var read = (res && res.bytesRead) || 0;
            pos += read;
            if (res && !res.eof && read > 0) return readNext();
            return true;
          });
      }
      return readNext().then(function () {
        var ext = path.split(".").pop().toLowerCase();
        var mime = ext === "wav" ? "audio/wav" : (ext === "ogg" ? "audio/ogg" : "audio/mpeg");
        return "data:" + mime + ";base64," + parts.join("");
      });
    }).catch(function () {
      return path;
    });
    resolvedCache[path] = task;
    return task;
  }

  function rebuildBgm(src) {
    if (bgm) {
      try { bgm.pause(); bgm.removeAttribute("src"); bgm.load(); } catch (e) {}
    }
    bgm = new Audio();
    bgm.src = src;
    bgm.loop = true;
    bgm.preload = "auto";
    applyBgmState();
  }

  function configure(state) {
    config = state;
    if (bgm) bgm.volume = clamp01(state.bgmVolume * state.masterVolume);
    var desiredKey = (state.customBgmPath && state.bgmEnabled) ? state.customBgmPath : DEFAULT_BGM;
    if (desiredKey !== bgmKey || !bgm) {
      bgmKey = desiredKey;
      resolveAudioSrc(desiredKey).then(function (src) {
        if (bgmKey !== desiredKey || config !== state) return;
        rebuildBgm(src);
      });
    } else {
      applyBgmState();
    }
    var customKeys = [state.customJumpSfxPath, state.customCrashSfxPath];
    for (var i = 0; i < customKeys.length; i++) {
      if (customKeys[i] && !resolvedCache[customKeys[i]] && !sfxCache[customKeys[i]]) {
        resolveAudioSrc(customKeys[i]);
      }
    }
  }

  function applyBgmState() {
    if (!bgm || !config) return;
    bgm.volume = clamp01(config.bgmVolume * config.masterVolume);
    var shouldPlay = config.bgmEnabled && config.masterVolume > AUDIBLE_THRESHOLD && unlockedAudio;
    if (shouldPlay) {
      if (bgm.paused) {
        var p = bgm.play();
        if (p && typeof p.catch === "function") p.catch(function () {});
      }
    } else if (!bgm.paused) {
      bgm.pause();
    }
  }

  function unlockAudio() {
    unlockedAudio = true;
    applyBgmState();
  }

  function setForeground(active) {
    unlockedAudio = !!active;
    applyBgmState();
  }

  function sfxPath(type) {
    if (type === "FLAP" && config && config.customJumpSfxPath) return config.customJumpSfxPath;
    if (type === "HIT" && config && config.customCrashSfxPath) return config.customCrashSfxPath;
    return SFX_FILES[type] || SFX_FILES.BUTTON;
  }

  function playResolved(path, src, expectedSnapshot) {
    if (config !== expectedSnapshot) return;
    var base = sfxCache[path];
    if (!base) {
      base = new Audio();
      base.preload = "auto";
      base.src = src;
      sfxCache[path] = base;
    }
    var player;
    try {
      player = base.cloneNode(true);
    } catch (e) {
      player = base;
    }
    player.volume = clamp01(config.sfxVolume * config.masterVolume);
    try { player.currentTime = 0; } catch (e) {}
    var p = player.play();
    if (p && typeof p.catch === "function") p.catch(function () {});
    if (player !== base) {
      player.onended = function () { player.removeAttribute("src"); };
    }
  }

  function playSfx(type) {
    if (!config) return;
    var isCore = type === "FLAP" || type === "HIT";
    if (!config.sfxEnabled && !isCore) return;
    if (config.masterVolume <= AUDIBLE_THRESHOLD || config.sfxVolume <= AUDIBLE_THRESHOLD) return;
    var path = sfxPath(type);
    var snapshot = config;
    resolveAudioSrc(path).then(function (src) {
      playResolved(path, src, snapshot);
    });
  }

  window.NPAudio = {
    configure: configure,
    unlockAudio: unlockAudio,
    setForeground: setForeground,
    playSfx: playSfx,
    applyBgmState: applyBgmState
  };
}());
