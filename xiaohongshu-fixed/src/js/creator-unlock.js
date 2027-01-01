/* 创作者专属解锁状态模块（独立）
 * 五项自定义功能（自定义角色贴图 / 障碍物贴图 / 背景贴图 / 背景音乐 / 游戏音效）
 * 统一读取 window.NPCreatorUnlock.isUnlocked()，不存在部分解锁。
 */
(function () {
  "use strict";

  var state = {
    creatorFeaturesUnlocked: false,
    unlockVersion: 0,
    unlockedAt: null
  };

  function normalizeCode(value) {
    return String(value === null || value === undefined ? "" : value)
      .replace(/^\s+|\s+$/g, "")
      .toLowerCase();
  }

  function init(savedState) {
    if (!savedState || typeof savedState !== "object") return;
    state.creatorFeaturesUnlocked = savedState.creatorFeaturesUnlocked === true;
    state.unlockVersion = typeof savedState.unlockVersion === "number" ? savedState.unlockVersion : 0;
    state.unlockedAt = savedState.unlockedAt || null;
  }

  function isUnlocked() {
    return state.creatorFeaturesUnlocked === true;
  }

  function verifyCode(input) {
    var cfg = window.CREATOR_UNLOCK_CONFIG;
    var trimmed = String(input === null || input === undefined ? "" : input).replace(/^\s+|\s+$/g, "");
    if (trimmed === "") {
      return { ok: false, message: cfg.EMPTY_CODE_TEXT };
    }
    var expected = normalizeCode(cfg.CREATOR_UNLOCK_CODE);
    if (!expected || expected === "replace_with_your_code") {
      return { ok: false, message: "创作者尚未配置解锁码，请稍后再试。" };
    }
    if (normalizeCode(trimmed) !== expected) {
      return { ok: false, message: cfg.WRONG_CODE_TEXT };
    }
    state.creatorFeaturesUnlocked = true;
    state.unlockVersion = cfg.UNLOCK_VERSION || 1;
    state.unlockedAt = new Date().toISOString();
    return { ok: true, message: cfg.SUCCESS_TEXT };
  }

  function getState() {
    return {
      creatorFeaturesUnlocked: state.creatorFeaturesUnlocked,
      unlockVersion: state.unlockVersion,
      unlockedAt: state.unlockedAt
    };
  }

  window.NPCreatorUnlock = {
    init: init,
    isUnlocked: isUnlocked,
    verifyCode: verifyCode,
    getState: getState,
    normalizeCode: normalizeCode
  };
}());
