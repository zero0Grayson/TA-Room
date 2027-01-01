/* 启动入口：读取容器存档 → 初始化解锁状态 / 音频 / 资源 → 渲染实时界面 */
(function () {
  "use strict";

  var M = window.NPModels;
  var app = { state: M.defaultState() };

  function showBanner(message) {
    if (!message) return;
    var bar = document.getElementById("np-storage-warning");
    if (!bar) {
      bar = document.createElement("div");
      bar.className = "np-storage-warning";
      bar.style.cssText = "position:fixed;left:0;right:0;bottom:0;z-index:200;background:#3A280A;border-top:1px solid #F3CA62;color:#F3CA62;font-size:12px;line-height:18px;padding:10px 14px;";
      document.body.appendChild(bar);
    }
    bar.textContent = message + "（本次仍可游玩，但改动可能无法保存）";
    var status = document.getElementById("np-startup-status");
    if (status) status.textContent = message;
  }

  function boot() {
    window.NPStorage.onStorageError(showBanner);
    window.NPStorage.loadState().then(function (saved) {
      app.state = M.mergeState(saved);
      window.NPCreatorUnlock.init(app.state);
      app.state.creatorFeaturesUnlocked = window.NPCreatorUnlock.isUnlocked();
      window.NPAudio.configure(app.state);
      window.NPAssets.preloadBuiltIns();
      return window.NPLeaderboard.checkAvailability().then(function (res) {
        app.leaderboardAvailable = res.ok === true;
        window.NPUI.init(app);
      });
    }).catch(function () {
      showBanner("本地存档读取异常，已使用默认设置启动。");
      window.NPUI.init(app);
    });
  }

  if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", boot);
  } else {
    boot();
  }
}());
