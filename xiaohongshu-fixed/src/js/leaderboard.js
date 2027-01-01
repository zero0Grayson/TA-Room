/* 小红书官方排行榜（客户端 9.51+）
 * board 1 为默认总榜，四个难度分别对应榜位：2=简单 3=普通 4=中等 5=困难
 * 未授权 1005/1006 或版本不足时自动隐藏/降级，核心离线玩法不受影响。
 */
(function () {
  "use strict";

  var MIN_CLIENT_VERSION = 9510;
  var CACHE_MS = 45000;
  var BOARD_BY_DIFFICULTY = { easy: 2, normal: 3, medium: 4, hard: 5 };
  var RETRY_DELAYS_MS = [500, 1000, 2000];
  var cache = {};
  var unauthorized = false;

  function boardOf(difficultyId) {
    return BOARD_BY_DIFFICULTY[difficultyId] || 2;
  }

  function getApi() {
    var mini = window.xhs && window.xhs.miniTool;
    if (!mini || typeof mini.getRankList !== "function" ||
        typeof mini.getMyRank !== "function" || typeof mini.submitScore !== "function") {
      return Promise.resolve(null);
    }
    return window.NPStorage.getBuildVersion().then(function (version) {
      if (version === null || version < MIN_CLIENT_VERSION) return null;
      return mini;
    });
  }

  function errCodeOf(err) {
    return err && typeof err.errCode === "number" ? err.errCode : 0;
  }

  function isAuthError(err) {
    var code = errCodeOf(err);
    return code === 1005 || code === 1006;
  }

  function wait(ms) {
    return new Promise(function (resolve) { setTimeout(resolve, ms); });
  }

  function checkAvailability() {
    if (unauthorized) return Promise.resolve({ ok: false, reason: "noauth" });
    return getApi().then(function (api) {
      if (!api) return { ok: false, reason: "unsupported" };
      return { ok: true, api: api };
    });
  }

  /* 每局结束调用一次；提交失败不影响本地存档与结算 */
  function submitScore(difficultyId, score) {
    if (!isFinite(score) || score < -1000000 || score > 1000000) return Promise.resolve(false);
    return checkAvailability().then(function (res) {
      if (!res.ok) return false;
      return res.api.submitScore({ board: boardOf(difficultyId), score: score })
        .then(function () { return true; })
        .catch(function (err) {
          if (isAuthError(err)) unauthorized = true;
          return false;
        });
    }).catch(function () { return false; });
  }

  function loadBoard(difficultyId, force) {
    var board = boardOf(difficultyId);
    var now = Date.now();
    if (!force && cache[board] && now - cache[board].ts < CACHE_MS) {
      return Promise.resolve({ ok: true, data: cache[board].data, my: cache[board].my, cached: true });
    }
    return checkAvailability().then(function (res) {
      if (!res.ok) return { ok: false, reason: res.reason };
      var api = res.api;
      function attempt(index) {
        return Promise.all([
          api.getRankList({ board: board, period: "all" }),
          api.getMyRank({ board: board, period: "all" })
        ]).then(function (results) {
          var listRes = results[0];
          var myRes = results[1];
          var data = listRes && Array.isArray(listRes.data) ? listRes.data : [];
          var my = myRes && typeof myRes === "object" ? myRes : { status: "NOT_PARTICIPATING" };
          cache[board] = { ts: Date.now(), data: data, my: my };
          return { ok: true, data: data, my: my, cached: false };
        }).catch(function (err) {
          if (isAuthError(err)) {
            unauthorized = true;
            return { ok: false, reason: "noauth" };
          }
          var code = errCodeOf(err);
          if (code === 2002 && index < RETRY_DELAYS_MS.length) {
            return wait(RETRY_DELAYS_MS[index]).then(function () { return attempt(index + 1); });
          }
          if (code === 2002) return { ok: false, reason: "notready" };
          return { ok: false, reason: "failed" };
        });
      }
      return attempt(0);
    }).catch(function () {
      return { ok: false, reason: "failed" };
    });
  }

  window.NPLeaderboard = {
    boardOf: boardOf,
    checkAvailability: checkAvailability,
    submitScore: submitScore,
    loadBoard: loadBoard,
    isAuthError: isAuthError
  };
}());
