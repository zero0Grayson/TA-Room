/* 容器 Storage 封装：按在线文档 3.6 / 3.7 实现
 * - 最低客户端 9.46.0（9460）
 * - 版本未知 / SDK 缺失 / 调用失败一律不回退到 localStorage / IndexedDB / Cookie
 * - 内存缓存仅加速当前会话，持久化完全依赖容器 Storage
 */
(function () {
  "use strict";

  var STORAGE_MIN_CLIENT_VERSION = 9460;
  var STORAGE_KEY = "night_patrol_minitool_state_v1";
  var memoryState = null;
  var lastError = "";
  var listeners = [];

  function onStorageError(fn) {
    if (typeof fn === "function") listeners.push(fn);
  }

  function notifyError(message) {
    lastError = message;
    for (var i = 0; i < listeners.length; i++) {
      try { listeners[i](message); } catch (e) { /* ignore listener error */ }
    }
  }

  function getBuildVersion() {
    var miniTool = window.xhs && window.xhs.miniTool;
    if (!miniTool || typeof miniTool.getLaunchOptions !== "function") {
      return Promise.resolve(null);
    }
    return miniTool.getLaunchOptions().then(function (options) {
      var env = options && options.miniToolEnv;
      var version = env && env.buildVersion;
      if (version === null || version === undefined || version === "") return null;
      var parsed = parseInt(String(version), 10);
      return isNaN(parsed) ? null : parsed;
    }).catch(function () {
      return null;
    });
  }

  function isClientVersionAtLeast(buildVersion, minVersion) {
    return typeof buildVersion === "number" && buildVersion >= minVersion;
  }

  function getStorageApi() {
    return getBuildVersion().then(function (buildVersion) {
      var miniTool = window.xhs && window.xhs.miniTool;
      if (buildVersion === null) {
        return { ok: false, error: "无法读取客户端版本，本地存档不可用（需要小红书 9.46.0 及以上）。" };
      }
      if (!isClientVersionAtLeast(buildVersion, STORAGE_MIN_CLIENT_VERSION)) {
        return { ok: false, error: "当前小红书版本过低，本地存档需要 9.46.0 及以上。" };
      }
      if (!miniTool || typeof miniTool.getStorage !== "function" ||
          typeof miniTool.setStorage !== "function") {
        return { ok: false, error: "当前容器未提供本地存储能力，存档与解锁状态无法保存。" };
      }
      return { ok: true, api: miniTool };
    });
  }

  function loadState() {
    return getStorageApi().then(function (result) {
      if (!result.ok) {
        notifyError(result.error);
        return memoryState || {};
      }
      return result.api.getStorage({ key: STORAGE_KEY }).then(function (res) {
        var raw = res && res.data;
        if (raw === null || raw === undefined || raw === "") return {};
        var parsed;
        try {
          parsed = JSON.parse(raw);
        } catch (e) {
          notifyError("本地存档解析失败，已保留当前会话数据，未覆盖存储。");
          return memoryState || {};
        }
        if (!parsed || typeof parsed !== "object") return {};
        memoryState = parsed;
        return parsed;
      }).catch(function () {
        notifyError("读取本地存档失败，本次改动可能无法保存。");
        return memoryState || {};
      });
    });
  }

  function saveState(state) {
    memoryState = state;
    var serialized;
    try {
      serialized = JSON.stringify(state);
    } catch (e) {
      notifyError("存档序列化失败，未能保存。");
      return Promise.resolve(false);
    }
    if (typeof serialized !== "string") {
      notifyError("存档序列化失败，未能保存。");
      return Promise.resolve(false);
    }
    if (serialized.length > 1024 * 1024) {
      notifyError("自定义素材过大，超出本地存储单键 1 MB 上限，未保存。请改用更小的图片或音频。");
      return Promise.resolve(false);
    }
    return getStorageApi().then(function (result) {
      if (!result.ok) {
        notifyError(result.error);
        return false;
      }
      return result.api.setStorage({ key: STORAGE_KEY, data: serialized }).then(function (res) {
        var saved = !!res && res.errMsg === "setStorage:ok";
        if (!saved) notifyError("本地存档未确认写入成功，内容仅保留在当前会话。");
        return saved;
      }).catch(function () {
        notifyError("本地存档写入失败（可能是空间不足），内容仅保留在当前会话。");
        return false;
      });
    });
  }

  window.NPStorage = {
    loadState: loadState,
    saveState: saveState,
    getLastError: function () { return lastError; },
    onStorageError: onStorageError,
    getBuildVersion: getBuildVersion
  };
}());
