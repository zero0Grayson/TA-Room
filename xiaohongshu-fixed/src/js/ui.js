/* 单页视图路由、全部原有界面、创作者解锁弹窗与素材导入弹窗 */
(function () {
  "use strict";

  var M = window.NPModels;
  var S = M.S;
  var A = window.NPAssets;
  var U = window.NPCreatorUnlock;
  var CFG = window.CREATOR_UNLOCK_CONFIG;
  var app = null;
  var route = "home";
  var routeParams = {};
  var modalRoot = null;
  var pendingSlot = null;
  var fileInput = null;
  var skinPreviewId = null;
  var recordDifficultyId = null;
  var leaderboardDifficultyId = null;
  var leaderboardResult = null;
  var leaderboardLoading = false;
  var sourceSheetFor = null;

  function el(tag, cls, text) {
    var node = document.createElement(tag);
    if (cls) node.className = cls;
    if (text !== undefined && text !== null) node.textContent = String(text);
    return node;
  }

  function button(cls, text, onClick) {
    var b = el("button", cls, text);
    b.type = "button";
    b.addEventListener("click", function (e) {
      window.NPAudio.unlockAudio();
      onClick(e);
    });
    return b;
  }

  function clickSfx() { window.NPAudio.playSfx("BUTTON"); }

  function save() {
    var saved = window.NPStorage.saveState(app.state);
    if (saved && typeof saved.then === "function") {
      saved.then(function (ok) {
        if (ok === false && window.NPStorage.getLastError()) {
          showStorageWarning(window.NPStorage.getLastError());
        }
      });
    }
  }

  function showStorageWarning(message) {
    if (!message) return;
    var bar = document.getElementById("np-storage-warning");
    if (!bar) {
      bar = el("div", "np-storage-warning");
      bar.style.cssText = "position:fixed;left:0;right:0;bottom:0;z-index:200;background:#3A280A;border-top:1px solid #F3CA62;color:#F3CA62;font-size:12px;line-height:18px;padding:10px 14px;";
      document.body.appendChild(bar);
    }
    bar.textContent = message;
  }

  function closeModal() {
    if (modalRoot && modalRoot.parentNode) modalRoot.parentNode.removeChild(modalRoot);
    modalRoot = null;
    sourceSheetFor = null;
  }

  function showModal(build) {
    closeModal();
    modalRoot = el("div", "np-modal-root");
    modalRoot.addEventListener("click", function (e) {
      if (e.target === modalRoot) closeModal();
    });
    var dialog = build();
    modalRoot.appendChild(dialog);
    document.body.appendChild(modalRoot);
    return dialog;
  }

  /* ---------- 创作者专属解锁弹窗 ---------- */
  function showUnlockModal() {
    var dialog = showModal(function () {
      var box = el("div", "np-modal");
      box.appendChild(el("div", "np-modal-title", CFG.MODAL_TITLE));

      var desc = el("div", "np-modal-body");
      var lines = CFG.MODAL_DESCRIPTION.split("\n");
      for (var i = 0; i < lines.length; i++) {
        if (i > 0) desc.appendChild(el("br"));
        desc.appendChild(document.createTextNode(lines[i]));
      }
      box.appendChild(desc);

      var follow = el("div", "np-modal-note", CFG.FOLLOW_HINT);
      box.appendChild(follow);

      var input = el("input", "np-modal-input");
      input.type = "text";
      input.placeholder = "请输入专属解锁码";
      input.autocomplete = "off";
      input.autocapitalize = "characters";
      input.spellcheck = false;
      box.appendChild(input);

      var err = el("div", "np-modal-error");
      box.appendChild(err);

      var limitation = el("div", "np-modal-note", CFG.LIMITATION_TEXT);
      box.appendChild(limitation);

      var actions = el("div", "np-modal-actions");
      var confirmBtn = button("np-btn np-btn-primary", "确认解锁", function () {
        clickSfx();
        var res = U.verifyCode(input.value);
        if (!res.ok) {
          err.textContent = res.message;
          input.value = "";
          input.focus();
          return;
        }
        err.textContent = "";
        app.state.creatorFeaturesUnlocked = true;
        app.state.unlockVersion = U.getState().unlockVersion;
        app.state.unlockedAt = U.getState().unlockedAt;
        save();
        closeModal();
        showModal(function () {
          var okBox = el("div", "np-modal");
          okBox.appendChild(el("div", "np-modal-title", CFG.MODAL_TITLE));
          okBox.appendChild(el("div", "np-modal-success", CFG.SUCCESS_TEXT));
          var act = el("div", "np-modal-actions");
          act.appendChild(button("np-btn np-btn-primary", S.gotIt, function () {
            clickSfx();
            closeModal();
            rerender();
          }));
          okBox.appendChild(act);
          return okBox;
        });
      });
      actions.appendChild(confirmBtn);
      actions.appendChild(button("np-btn np-btn-secondary", "返回", function () {
        clickSfx();
        closeModal();
      }));
      box.appendChild(actions);
      input.addEventListener("keydown", function (e) {
        if (e.key === "Enter") confirmBtn.click();
      });
      setTimeout(function () { input.focus(); }, 30);
      return box;
    });
  }

  /* 五项自定义功能统一权限判断 */
  function requireCreatorUnlock(action) {
    if (U.isUnlocked()) return true;
    clickSfx();
    showUnlockModal();
    return false;
  }

  function showStorageErrorModal(title, message, suggestion, keptText) {
    showModal(function () {
      var box = el("div", "np-modal");
      box.appendChild(el("div", "np-modal-title danger", title));
      box.appendChild(el("div", "np-modal-detail", message));
      if (suggestion) box.appendChild(el("div", "np-modal-note", suggestion));
      if (keptText) box.appendChild(el("div", "np-modal-note", keptText));
      var act = el("div", "np-modal-actions");
      act.appendChild(button("np-btn np-btn-primary", S.gotIt, function () {
        clickSfx(); closeModal();
      }));
      box.appendChild(act);
      return box;
    });
  }

  /* ---------- 路由 ---------- */
  function navigate(next, params) {
    clickSfx();
    window.NPGame.stop();
    route = next;
    routeParams = params || {};
    if (next === "leaderboard") {
      var diffId = app.state.selectedDifficulty;
      if (!leaderboardDifficultyId) leaderboardDifficultyId = diffId;
      if (!leaderboardResult && !leaderboardLoading) {
        leaderboardResult = null;
        loadLeaderboardData(leaderboardDifficultyId, false);
        return;
      }
    }
    rerender();
  }

  function goHome() {
    clickSfx();
    window.NPGame.stop();
    route = "home";
    routeParams = {};
    rerender();
  }

  function headerRule() {
    return el("div", "np-header-rule");
  }

  function subHeader(backLabel, kicker, title, subtitle, onBack) {
    var wrap = el("div", "np-subheader");
    wrap.appendChild(button("np-back-row", "‹ " + backLabel, function () {
      clickSfx(); onBack();
    }));
    wrap.appendChild(el("div", "np-sub-kicker", kicker));
    wrap.appendChild(el("div", "np-sub-title", title));
    wrap.appendChild(el("div", "np-sub-subtitle", subtitle));
    wrap.appendChild(el("div", "np-sub-spacer"));
    return wrap;
  }

  function renderHome() {
    var view = el("div", "np-view");
    var scroll = el("div", "np-home-scroll");

    var hero = el("section", "np-hero");
    var cv = el("canvas", "np-hero-canvas");
    cv.id = "np-hero-canvas";
    hero.appendChild(cv);
    hero.appendChild(el("div", "np-hero-moon"));
    hero.appendChild(el("div", "np-hero-veil"));
    hero.appendChild(el("div", "np-hero-inner-frame"));

    var copy = el("div", "np-hero-copy");
    copy.appendChild(el("div", "np-kicker", S.heroKicker));
    var title = el("div", "np-hero-title");
    title.appendChild(document.createTextNode(S.heroTitle1));
    title.appendChild(el("br"));
    title.appendChild(el("span", "np-gold", S.heroTitle2));
    copy.appendChild(title);
    copy.appendChild(el("div", "np-hero-subtitle", S.heroSubtitle));
    hero.appendChild(copy);

    var birdCol = el("div", "np-hero-bird");
    var birdBox = el("div", "np-bird-preview");
    birdBox.id = "np-home-bird";
    birdCol.appendChild(birdBox);
    birdCol.appendChild(el("div", "np-nameplate", M.activeCharacterName(app.state)));
    hero.appendChild(birdCol);
    scroll.appendChild(hero);

    var play = el("section", "np-play-card");
    var top = el("div", "np-play-top");
    top.appendChild(el("span", "np-ready-label", S.readyLabel));
    var diff = M.difficultyById(app.state.selectedDifficulty);
    var best = app.state.scoresByDifficulty[diff.id] ? app.state.scoresByDifficulty[diff.id].highScore : 0;
    top.appendChild(el("span", "np-best-mini", "🏆 " + diff.name + "最高分 " + best));
    play.appendChild(top);
    play.appendChild(button("np-btn np-btn-primary np-start-btn", "▶ " + S.startButton, function () {
      navigate("game");
    }));
    var cur = el("div", "np-current-row");
    cur.appendChild(el("span", "np-current-label", S.currentCharLabel));
    cur.appendChild(el("span", "np-current-name", M.activeCharacterName(app.state)));
    cur.appendChild(button("np-change-link", S.changeAction + " ›", function () {
      navigate("skins", { category: "vigilante" });
    }));
    play.appendChild(cur);
    var link = button("np-leaderboard-link", "", function () { navigate("leaderboard"); });
    link.appendChild(el("span", "", "🏅 " + S.leaderboard));
    link.appendChild(el("span", "", "›"));
    play.appendChild(link);
    scroll.appendChild(play);

    var menu = el("section", "np-menu-grid");
    var rows = [
      [{ icon: "🏆", label: S.highScores, nav: "records" }, { icon: "🕘", label: S.recentScores, nav: "records" }],
      [{ icon: "🎨", label: S.skinsTitle, nav: "category" }, { icon: "⚙", label: S.settingsTitle, nav: "settings" }]
    ];
    for (var r = 0; r < rows.length; r++) {
      var row = el("div", "np-menu-row");
      for (var c = 0; c < rows[r].length; c++) {
        (function (item) {
          var tile = button("np-menu-tile", "", function () { navigate(item.nav); });
          tile.appendChild(el("span", "np-tile-icon", item.icon));
          tile.appendChild(el("span", "np-tile-title", item.label));
          tile.appendChild(el("span", "np-chevron", "›"));
          row.appendChild(tile);
        })(rows[r][c]);
      }
      menu.appendChild(row);
    }
    scroll.appendChild(menu);
    scroll.appendChild(el("div", "np-footer", S.footer + "  " + S.star + "  " + S.footerHint));
    view.appendChild(scroll);

    A.loadImage(A.characterPath(app.state)).then(function (img) {
      var box = document.getElementById("np-home-bird");
      if (!box) return;
      box.innerHTML = "";
      if (img) box.appendChild(img);
    });
    paintHeroSkyline(cv);
    return view;
  }

  function paintHeroSkyline(canvas) {
    var w = canvas.clientWidth || 340;
    var h = canvas.clientHeight || 272;
    var dpr = Math.min(window.devicePixelRatio || 1, 2);
    canvas.width = Math.round(w * dpr);
    canvas.height = Math.round(h * dpr);
    var ctx = canvas.getContext("2d");
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    var skyH = 92;
    var bands = [
      [0.00, 0.06, "#0E192A", 0.72], [0.08, 0.15, "#111D30", 0.88],
      [0.18, 0.26, "#0E192A", 0.65], [0.29, 0.42, "#111D30", 0.94],
      [0.45, 0.56, "#0E192A", 0.78], [0.59, 0.71, "#111D30", 0.84],
      [0.74, 0.86, "#0E192A", 0.92], [0.89, 1.00, "#111D30", 0.76]
    ];
    ctx.globalAlpha = 0.95;
    for (var i = 0; i < bands.length; i++) {
      var b = bands[i];
      var bh = skyH * b[3];
      ctx.fillStyle = b[2];
      ctx.fillRect(w * b[0], h - bh, w * (b[1] - b[0]), bh);
    }
    ctx.globalAlpha = 1;
  }

  function difficultyRow(prefix, activeId, onSelect) {
    var row = el("div", "np-diff-row");
    for (var i = 0; i < M.DIFFICULTIES.length; i++) {
      (function (diff) {
        var b = button("np-diff-btn" + (diff.id === activeId ? " active" : ""), diff.name, function () {
          onSelect(diff.id);
        });
        row.appendChild(b);
      })(M.DIFFICULTIES[i]);
    }
    return row;
  }

  function renderRecords() {
    var view = el("div", "np-view");
    var scroll = el("div", "np-scroll");
    var page = el("div", "np-page");
    page.appendChild(subHeader(S.backToMainMenu, S.recordsKicker, S.recordsTitle, S.recordsSubtitle, goHome));
    if (!recordDifficultyId) recordDifficultyId = app.state.selectedDifficulty;
    page.appendChild(difficultyRow("records", recordDifficultyId, function (id) {
      recordDifficultyId = id; rerender();
    }));
    var bucket = app.state.scoresByDifficulty[recordDifficultyId] || { highScore: 0, recentRecords: [] };
    var diff = M.difficultyById(recordDifficultyId);
    var bestCard = el("div", "np-stat-card np-rec-best");
    bestCard.appendChild(el("div", "np-stat-label", "🏆 " + diff.name + " · 历史最高分"));
    bestCard.appendChild(el("div", "np-stat-value", String(bucket.highScore)));
    page.appendChild(bestCard);

    var list = el("div", "np-section-card np-rec-list");
    if (!bucket.recentRecords.length) {
      list.appendChild(el("div", "np-rec-empty", S.recordsEmpty));
    } else {
      for (var i = 0; i < bucket.recentRecords.length; i++) {
        var rec = bucket.recentRecords[i];
        if (i > 0) list.appendChild(el("div", "np-divider"));
        var row = el("div", "np-rec-row");
        row.appendChild(el("span", "np-rec-index", "#" + ("0" + (i + 1)).slice(-2)));
        row.appendChild(el("span", "np-rec-score", rec.score + " 分"));
        row.appendChild(el("span", "np-rec-date", rec.date || ""));
        list.appendChild(row);
      }
    }
    page.appendChild(list);
    scroll.appendChild(page);
    view.appendChild(scroll);
    return view;
  }

  function loadLeaderboardData(diffId, force) {
    leaderboardDifficultyId = diffId;
    leaderboardLoading = true;
    rerender();
    window.NPLeaderboard.loadBoard(diffId, !!force).then(function (res) {
      if (leaderboardDifficultyId !== diffId) return;
      leaderboardLoading = false;
      leaderboardResult = res;
      if (res && res.reason === "noauth") app.leaderboardAvailable = false;
      if (route === "leaderboard") rerender();
    });
  }

  function myRankText(my) {
    if (!my || !my.status) return S.leaderboardUnknownUser;
    if (my.status === "EXACT" && typeof my.rank === "number") {
      return S.leaderboardMyRank.replace("%1$s", String(my.rank));
    }
    if (my.status === "OVER_LIMIT") return S.leaderboardMyRank.replace("%1$s", "500+");
    if (my.status === "NO_SCORE") return S.leaderboardMyRank.replace("%1$s", "—");
    return S.leaderboardMyRank.replace("%1$s", "—");
  }

  function renderLeaderboard() {
    var view = el("div", "np-view");
    var scroll = el("div", "np-scroll");
    var page = el("div", "np-page");
    page.appendChild(subHeader(S.backToMainMenu, S.leaderboardKicker, S.leaderboardTitle, S.leaderboardSubtitle, goHome));
    if (!leaderboardDifficultyId) leaderboardDifficultyId = app.state.selectedDifficulty;
    page.appendChild(difficultyRow("leaderboard", leaderboardDifficultyId, function (id) {
      if (id === leaderboardDifficultyId && leaderboardResult && leaderboardResult.ok) return;
      leaderboardResult = null;
      loadLeaderboardData(id, false);
    }));

    if (leaderboardLoading) {
      page.appendChild(el("div", "np-section-card np-lb-state", S.leaderboardLoading));
      scroll.appendChild(page);
      view.appendChild(scroll);
      return view;
    }
    var res = leaderboardResult;
    if (!res || !res.ok) {
      var reasonText = S.leaderboardFailed;
      if (res && res.reason === "noauth") reasonText = S.leaderboardNoAuth;
      else if (res && res.reason === "notready") reasonText = S.leaderboardNotReady;
      else if (res && res.reason === "unsupported") reasonText = S.leaderboardUnavailable;
      var errCard = el("div", "np-section-card np-lb-state");
      errCard.appendChild(el("div", "", reasonText));
      if (res && res.reason === "unsupported") {
        errCard.appendChild(el("div", "np-modal-note", "排行榜需小红书 9.51+，且在平台开通排行榜能力并勾选「用户头像和昵称」权限；未开通时不影响离线玩法。"));
      }
      errCard.appendChild(button("np-btn np-btn-secondary np-lb-retry", S.leaderboardRetry, function () {
        loadLeaderboardData(leaderboardDifficultyId, true);
      }));
      page.appendChild(errCard);
      scroll.appendChild(page);
      view.appendChild(scroll);
      return view;
    }

    var my = res.my || {};
    var diff = M.difficultyById(leaderboardDifficultyId);
    var myCard = el("div", "np-stat-card np-lb-my");
    var myRow = el("div", "np-lb-my-row");
    var left = el("div");
    left.appendChild(el("div", "np-stat-label", "🏅 " + diff.name + " · " + S.leaderboardMyTitle));
    left.appendChild(el("div", "np-lb-my-rank", myRankText(my)));
    myRow.appendChild(left);
    if (typeof my.score === "number") {
      myRow.appendChild(el("div", "np-lb-my-score", S.leaderboardMyScore.replace("%1$s", String(my.score))));
    }
    myCard.appendChild(myRow);
    page.appendChild(myCard);

    var list = el("div", "np-section-card np-lb-list");
    if (!res.data || !res.data.length) {
      list.appendChild(el("div", "np-lb-state", S.leaderboardEmpty));
    } else {
      for (var i = 0; i < res.data.length; i++) {
        var entry = res.data[i];
        if (i > 0) list.appendChild(el("div", "np-divider"));
        var row = el("div", "np-lb-row");
        row.appendChild(el("span", "np-lb-rank" + (entry.rank <= 3 ? " top" : ""),
          entry.rank <= 3 ? String(entry.rank) : ("#" + entry.rank)));
        row.appendChild(el("span", "np-lb-name", entry.nickname || S.leaderboardUnknownUser));
        row.appendChild(el("span", "np-lb-score", S.leaderboardScoreUnit.replace("%1$s", String(entry.score))));
        list.appendChild(row);
      }
    }
    page.appendChild(list);
    scroll.appendChild(page);
    view.appendChild(scroll);
    return view;
  }

  function renderResult() {
    var view = el("div", "np-view");
    var wrap = el("div", "np-result-wrap");
    wrap.appendChild(el("div", "np-result-star", S.star));
    wrap.appendChild(el("div", "np-result-kicker", S.resultKicker));
    var score = routeParams.score || 0;
    var isNewRecord = !!routeParams.isNewRecord;
    wrap.appendChild(el("div", "np-result-title", isNewRecord ? S.newBest : S.resultFinished));
    wrap.appendChild(el("div", "np-result-sub", isNewRecord ? S.resultNewBestSub : S.resultTryAgainSub));
    var diff = M.difficultyById(app.state.selectedDifficulty);
    var best = app.state.scoresByDifficulty[diff.id] ? app.state.scoresByDifficulty[diff.id].highScore : 0;
    var stats = el("div", "np-result-stats");
    var s1 = el("div", "np-stat-card");
    s1.appendChild(el("div", "np-stat-label", S.gameOverScoreLabel));
    s1.appendChild(el("div", "np-stat-value", String(score)));
    var s2 = el("div", "np-stat-card");
    s2.appendChild(el("div", "np-stat-label", diff.name + "历史最高分"));
    s2.appendChild(el("div", "np-stat-value", String(Math.max(best, score))));
    stats.appendChild(s1);
    stats.appendChild(s2);
    wrap.appendChild(stats);
    var actions = el("div", "np-result-actions");
    actions.appendChild(button("np-btn np-btn-primary np-btn-full", "↻ " + S.retry, function () {
      navigate("game");
    }));
    actions.appendChild(button("np-btn np-btn-secondary np-btn-full np-result-lb-btn", "🏅 " + S.viewLeaderboard, function () {
      leaderboardResult = null;
      navigate("leaderboard", { from: "result" });
    }));
    actions.appendChild(button("np-btn np-btn-secondary np-btn-full", "⌂ " + S.backToMainMenu, goHome));
    if (routeParams.submitFailed) {
      wrap.appendChild(el("div", "np-result-note", S.leaderboardSubmitFailed));
    }
    wrap.appendChild(actions);
    view.appendChild(wrap);
    return view;
  }

  function buildGame(view) {
    var hud = el("div", "np-hud");
    var best = el("div", "np-hud-best");
    best.id = "np-game-best";
    hud.appendChild(best);
    hud.appendChild(button("np-pause-btn", "❚❚ " + S.pause, function () {
      window.NPGame.setPaused(true);
    }));
    view.appendChild(hud);

    var stageWrap = el("div", "np-stage-wrap");
    stageWrap.id = "np-stage-wrap";
    var stageBox = el("div", "np-stage-box");
    stageBox.id = "np-stage-box";
    var cv = el("canvas", "np-stage-canvas");
    cv.id = "np-game-canvas";
    stageBox.appendChild(cv);
    var score = el("div", "np-score-overlay", "0");
    score.id = "np-game-score";
    stageBox.appendChild(score);
    var hint = el("div", "np-tap-hint", S.tapToStart);
    hint.id = "np-game-hint";
    stageBox.appendChild(hint);

    var overlay = el("div", "np-pause-overlay np-hidden");
    overlay.id = "np-game-pause-overlay";
    overlay.appendChild(el("div", "np-pause-title", S.pausedTitle));
    var btns = el("div", "np-pause-btns");
    btns.appendChild(button("np-btn np-btn-primary", "▶ " + S.resume, function () {
      window.NPGame.setPaused(false);
    }));
    btns.appendChild(button("np-btn np-btn-secondary", "↻ " + S.restart, function () {
      window.NPGame.restart();
    }));
    btns.appendChild(button("np-btn np-btn-secondary", S.backToMainMenu, goHome));
    overlay.appendChild(btns);
    stageBox.appendChild(overlay);
    stageWrap.appendChild(stageBox);
    view.appendChild(stageWrap);
    view.appendChild(el("div", "np-game-footer", S.gameFooterHint));

    window.NPGame.setCallbacks({
      onGameFinished: function (finalScore) {
        var isNew = M.recordScore(app.state, finalScore);
        save();
        navigate("result", { score: finalScore, isNewRecord: isNew });
        window.NPLeaderboard.submitScore(app.state.selectedDifficulty, finalScore)
          .then(function (ok) {
            if (!ok && route === "result" && routeParams.score === finalScore) {
              routeParams.submitFailed = true;
              rerender();
            }
          });
      }
    });
    window.NPGame.start(app.state);
  }

  function renderCategory() {
    var view = el("div", "np-view");
    var scroll = el("div", "np-scroll");
    var page = el("div", "np-page");
    page.appendChild(subHeader(S.backToMainMenu, S.categoryKicker, S.skinsTitle, S.categorySubtitle, goHome));
    for (var i = 0; i < M.CATEGORIES.length; i++) {
      (function (cat) {
        var card = button("np-box np-cat-card", "", function () {
          navigate("skins", { category: cat.id });
        });
        var thumb = el("div", "np-cat-thumb");
        var thumbImg = el("img");
        thumbImg.alt = "";
        if (cat.id === "vigilante") thumbImg.src = A.characterPath(app.state);
        else if (cat.id === "obstacle") thumbImg.src = A.pipePaths(app.state).cap;
        else thumbImg.src = A.backgroundPath(app.state);
        thumb.appendChild(thumbImg);
        card.appendChild(thumb);
        var info = el("div", "np-cat-info");
        info.appendChild(el("div", "np-cat-title", cat.title));
        info.appendChild(el("div", "np-cat-desc", cat.desc));
        info.appendChild(el("div", "np-tag np-cat-tag", S.selectedFormat.replace("%1$s", M.activeCategoryName(app.state, cat.id))));
        card.appendChild(info);
        card.appendChild(el("span", "np-chevron", "›"));
        page.appendChild(card);
      })(M.CATEGORIES[i]);
    }
    scroll.appendChild(page);
    view.appendChild(scroll);
    return view;
  }

  function skinCard(id, name, imagePath, isSelected, onSelect, tagClass) {
    var card = button("np-skin-card" + (isSelected ? " selected" : ""), "", onSelect);
    if (tagClass) card.setAttribute("data-tag", tagClass);
    var art = el("div", "np-skin-art");
    if (imagePath) {
      var img = el("img");
      img.alt = "";
      img.src = imagePath;
      art.appendChild(img);
    } else {
      art.appendChild(el("span", "np-hint", S.notUploaded));
    }
    card.appendChild(art);
    card.appendChild(el("div", "np-skin-badge", isSelected ? "✓" : ""));
    card.appendChild(el("div", "np-skin-name", name));
    return card;
  }

  function uploadTile(title, subtitle, onClick) {
    var tile = button("np-upload-tile", "", onClick);
    tile.appendChild(el("div", "np-upload-icon", "⬆"));
    tile.appendChild(el("div", "np-upload-title", title));
    tile.appendChild(el("div", "np-upload-sub", subtitle));
    return tile;
  }

  function nicknameCard(label, key, maxLen) {
    var card = el("div", "np-nickname-card");
    card.appendChild(el("div", "np-nickname-label", label));
    var row = el("div", "np-nickname-row");
    var input = el("input", "np-nickname-input");
    input.type = "text";
    input.placeholder = S.nicknamePlaceholder;
    input.maxLength = maxLen;
    input.value = app.state[key] || "";
    input.addEventListener("input", function () {
      app.state[key] = input.value.slice(0, maxLen);
      counter.textContent = app.state[key].length + "/" + maxLen;
      save();
      rerenderPreviewBar();
    });
    var counter = el("span", "np-nickname-counter", input.value.length + "/" + maxLen);
    row.appendChild(input);
    row.appendChild(counter);
    card.appendChild(row);
    return card;
  }

  function columns() {
    var w = window.innerWidth || 360;
    if (w >= 620) return 4;
    if (w >= 460) return 3;
    return 2;
  }

  function chunkRows(items, cols, rowBuilder) {
    var rows = [];
    for (var i = 0; i < items.length; i += cols) {
      rows.push(rowBuilder(items.slice(i, i + cols)));
    }
    return rows;
  }

  function renderSkinPicker() {
    var catId = routeParams.category || "vigilante";
    var cat = M.CATEGORIES[0];
    for (var i = 0; i < M.CATEGORIES.length; i++) if (M.CATEGORIES[i].id === catId) cat = M.CATEGORIES[i];
    if (!skinPreviewId) {
      skinPreviewId = catId === "vigilante" ? app.state.selectedCharacterId
        : (catId === "obstacle" ? app.state.selectedObstacleId : app.state.selectedBackgroundId);
    }
    var view = el("div", "np-view");
    var scroll = el("div", "np-scroll");
    var page = el("div", "np-skin-page");
    page.appendChild(subHeader(S.backToCategory, S.skinsPickerKicker, S.skinsPickerTitle.replace("%1$s", cat.title), S.skinsPickerSubtitle, function () {
      skinPreviewId = null;
      navigate("category");
    }));
    var cols = columns();
    var rows = [];

    if (catId === "vigilante") {
      rows = chunkRows(M.CHARACTERS, cols, function (group) {
        var row = el("div", "np-skin-grid-row");
        for (var j = 0; j < group.length; j++) {
          (function (item) {
            row.appendChild(skinCard(item.id, item.name, "./assets/" + item.id + ".webp",
              skinPreviewId === item.id, function () { skinPreviewId = item.id; rerender(); }, "char_card_" + item.id));
          })(group[j]);
        }
        return row;
      });
      page.appendChild(rows.length ? rows.reduce(function (acc, r) { acc.appendChild(r); return acc; }, document.createDocumentFragment()) : "");

      page.appendChild(nicknameCard(S.customPngNicknameLabel, "customPngName", 8));
      var rowPng = el("div", "np-skin-grid-row");
      rowPng.appendChild(uploadTile(S.uploadStaticTitle, S.uploadStaticSub, function () {
        if (requireCreatorUnlock()) launchImagePicker("CHARACTER_PNG");
      }));
      if (app.state.customPngPath) {
        rowPng.appendChild(skinCard("custom_png", (app.state.customPngName || "").trim() || S.customPngNameDefault,
          app.state.customPngPath, skinPreviewId === "custom_png", function () {
            skinPreviewId = "custom_png"; rerender();
          }, "char_card_custom_png"));
      }
      page.appendChild(rowPng);

      page.appendChild(nicknameCard(S.customGifNicknameLabel, "customGifName", 8));
      var rowGif = el("div", "np-skin-grid-row");
      rowGif.appendChild(uploadTile(S.uploadGifTitle, S.uploadGifSub, function () {
        if (requireCreatorUnlock()) launchImagePicker("CHARACTER_GIF");
      }));
      if (app.state.customGifPath) {
        rowGif.appendChild(skinCard("custom_gif", (app.state.customGifName || "").trim() || S.customGifNameDefault,
          app.state.customGifPath, skinPreviewId === "custom_gif", function () {
            skinPreviewId = "custom_gif"; rerender();
          }, "char_card_custom_gif"));
      }
      page.appendChild(rowGif);
    } else if (catId === "obstacle") {
      var obsRows = chunkRows(M.OBSTACLES, cols, function (group) {
        var row = el("div", "np-skin-grid-row");
        for (var j = 0; j < group.length; j++) {
          (function (item) {
            row.appendChild(skinCard(item.id, item.name, "./assets/" + item.id + "_cap.webp",
              skinPreviewId === item.id, function () { skinPreviewId = item.id; rerender(); }, "obstacle_card_" + item.id));
          })(group[j]);
        }
        return row;
      });
      for (var k = 0; k < obsRows.length; k++) page.appendChild(obsRows[k]);
      var rowUp = el("div", "np-skin-grid-row");
      rowUp.appendChild(uploadTile(S.uploadCapTitle,
        S.uploadCapSub.replace("%1$s", app.state.customPipeCapPath ? S.uploaded : S.notUploaded),
        function () { if (requireCreatorUnlock()) launchImagePicker("PIPE_CAP"); }));
      rowUp.appendChild(uploadTile(S.uploadBodyTitle,
        S.uploadBodySub.replace("%1$s", app.state.customPipeBodyPath ? S.uploaded : S.notUploaded),
        function () { if (requireCreatorUnlock()) launchImagePicker("PIPE_BODY"); }));
      page.appendChild(rowUp);
      if (app.state.customPipeCapPath && app.state.customPipeBodyPath) {
        var customRow = el("div", "np-skin-grid-row");
        customRow.appendChild(skinCard("custom_pipe", S.customObstacleName, app.state.customPipeCapPath,
          skinPreviewId === "custom_pipe", function () { skinPreviewId = "custom_pipe"; rerender(); }, "obstacle_card_custom_pipe"));
        page.appendChild(customRow);
      }
    } else {
      var bgRows = chunkRows(M.BACKGROUNDS, cols, function (group) {
        var row = el("div", "np-skin-grid-row");
        for (var j = 0; j < group.length; j++) {
          (function (item) {
            row.appendChild(skinCard(item.id, item.name, "./assets/" + item.id + ".webp",
              skinPreviewId === item.id, function () { skinPreviewId = item.id; rerender(); }, "bg_card_" + item.id));
          })(group[j]);
        }
        return row;
      });
      for (var b = 0; b < bgRows.length; b++) page.appendChild(bgRows[b]);
      var bgRow = el("div", "np-skin-grid-row");
      bgRow.appendChild(uploadTile(S.uploadBackgroundTitle, S.uploadBackgroundSub, function () {
        if (requireCreatorUnlock()) launchImagePicker("BACKGROUND_PNG");
      }));
      if (app.state.customBgPath) {
        bgRow.appendChild(skinCard("custom_bg", S.customBackgroundName, app.state.customBgPath,
          skinPreviewId === "custom_bg", function () { skinPreviewId = "custom_bg"; rerender(); }, "bg_card_custom_bg"));
      }
      page.appendChild(bgRow);
      if (skinPreviewId === "custom_bg" && app.state.customBgPath) {
        var previewRow = el("div", "np-bg-preview-row");
        var thumb = el("div", "np-bg-thumb");
        thumb.style.backgroundImage = "url('" + app.state.customBgPath.replace(/'/g, "\\'") + "')";
        previewRow.appendChild(thumb);
        previewRow.appendChild(el("div", "np-bg-preview-label", S.backgroundPreviewLabel));
        page.appendChild(previewRow);
      }
    }

    scroll.appendChild(page);
    view.appendChild(scroll);
    view.appendChild(buildPreviewBar(catId));
    return view;
  }

  function previewName(catId) {
    if (catId === "vigilante") {
      if (skinPreviewId === "custom_png") return (app.state.customPngName || "").trim() || S.customPngNameDefault;
      if (skinPreviewId === "custom_gif") return (app.state.customGifName || "").trim() || S.customGifNameDefault;
      for (var i = 0; i < M.CHARACTERS.length; i++) if (M.CHARACTERS[i].id === skinPreviewId) return M.CHARACTERS[i].name;
    } else if (catId === "obstacle") {
      if (skinPreviewId === "custom_pipe") return S.customObstacleName;
      for (var j = 0; j < M.OBSTACLES.length; j++) if (M.OBSTACLES[j].id === skinPreviewId) return M.OBSTACLES[j].name;
    } else {
      if (skinPreviewId === "custom_bg") return S.customBackgroundName;
      for (var k = 0; k < M.BACKGROUNDS.length; k++) if (M.BACKGROUNDS[k].id === skinPreviewId) return M.BACKGROUNDS[k].name;
    }
    return "";
  }

  function canConfirmSkin(catId) {
    if (catId === "vigilante") {
      if (skinPreviewId === "custom_png") return !!app.state.customPngPath;
      if (skinPreviewId === "custom_gif") return !!app.state.customGifPath;
    } else if (catId === "obstacle") {
      if (skinPreviewId === "custom_pipe") return !!(app.state.customPipeCapPath && app.state.customPipeBodyPath);
    } else {
      if (skinPreviewId === "custom_bg") return !!app.state.customBgPath;
    }
    return true;
  }

  function buildPreviewBar(catId) {
    var bar = el("div", "np-preview-bar");
    bar.id = "np-preview-bar";
    var info = el("div", "np-preview-info");
    info.appendChild(el("div", "np-preview-label", S.currentPreview));
    info.appendChild(el("div", "np-preview-name", previewName(catId)));
    bar.appendChild(info);
    var actions = el("div", "np-preview-actions");
    actions.appendChild(button("np-btn np-btn-secondary", S.cancel, function () {
      skinPreviewId = catId === "vigilante" ? app.state.selectedCharacterId
        : (catId === "obstacle" ? app.state.selectedObstacleId : app.state.selectedBackgroundId);
      rerender();
    }));
    var ok = button("np-btn np-btn-primary", "✓ " + S.confirmUse, function () {
      if (!canConfirmSkin(catId)) return;
      if (catId === "vigilante") app.state.selectedCharacterId = skinPreviewId;
      else if (catId === "obstacle") app.state.selectedObstacleId = skinPreviewId;
      else app.state.selectedBackgroundId = skinPreviewId;
      save();
      skinPreviewId = null;
      navigate("category");
    });
    if (!canConfirmSkin(catId)) ok.disabled = true;
    actions.appendChild(ok);
    bar.appendChild(actions);
    return bar;
  }

  function rerenderPreviewBar() {
    if (route !== "skins") return;
    var old = document.getElementById("np-preview-bar");
    if (!old || !old.parentNode) return;
    var next = buildPreviewBar(routeParams.category || "vigilante");
    old.parentNode.replaceChild(next, old);
  }

  /* ---------- 图片导入（来源弹窗 + file input + 校验预览） ---------- */
  function launchImagePicker(slot) {
    pendingSlot = slot;
    showModal(function () {
      var sheet = el("div", "np-sheet");
      var handle = el("div", "np-sheet-handle");
      handle.appendChild(el("div", "np-sheet-bar"));
      sheet.appendChild(handle);
      sheet.appendChild(el("div", "np-sheet-title", S.assetSourceTitle));
      sheet.appendChild(el("div", "np-sheet-sub", S.assetSourceSub));
      var g = button("np-sheet-row", "", function () {
        closeModal();
        triggerFileInput(slot, false);
      });
      g.appendChild(el("span", "np-sheet-icon", "🖼"));
      var gt = el("span", "np-sheet-rtext");
      gt.appendChild(el("div", "np-sheet-rtitle", S.sourceGallery));
      gt.appendChild(el("div", "np-sheet-rsub", S.sourceGallerySub));
      g.appendChild(gt);
      sheet.appendChild(g);
      var f = button("np-sheet-row", "", function () {
        closeModal();
        triggerFileInput(slot, true);
      });
      f.appendChild(el("span", "np-sheet-icon", "📁"));
      var ft = el("span", "np-sheet-rtext");
      ft.appendChild(el("div", "np-sheet-rtitle", S.sourceFiles));
      ft.appendChild(el("div", "np-sheet-rsub", S.sourceFilesSub));
      f.appendChild(ft);
      sheet.appendChild(f);
      var cancel = el("div", "np-sheet-cancel");
      cancel.appendChild(button("np-btn np-btn-secondary np-btn-full", S.assetSourceCancel, function () {
        clickSfx(); closeModal();
      }));
      sheet.appendChild(cancel);
      return sheet;
    });
  }

  function triggerFileInput(slot, allowAny) {
    if (!fileInput) {
      fileInput = document.getElementById("np-file-input");
      if (!fileInput) {
        fileInput = document.createElement("input");
        fileInput.type = "file";
        fileInput.style.cssText = "position:fixed;top:0;left:0;width:1px;height:1px;opacity:0.01;pointer-events:none;";
        document.body.appendChild(fileInput);
      }
      fileInput.addEventListener("change", function () {
        var file = fileInput.files && fileInput.files[0];
        var s = pendingSlot;
        fileInput.value = "";
        if (!file || !s) return;
        handlePickedFile(file, s);
      });
    }
    pendingSlot = slot;
    fileInput.accept = allowAny ? "" : (slot === "CHARACTER_GIF" ? "image/gif" : "image/png,image/jpeg,image/webp,image/gif");
    fileInput.click();
  }

  function handlePickedFile(file, slot) {
    A.readFileBytes(file).then(function (bytes) {
      if (slot === "BGM_AUDIO" || slot === "JUMP_SFX" || slot === "CRASH_SFX") {
        var isSfx = slot !== "BGM_AUDIO";
        var v = A.validateAudioBytes(bytes, file.name, isSfx);
        showAudioConfirmDialog(slot, v);
      } else {
        return A.validateImageBytes(bytes, slot).then(function (res) {
          showImageConfirmDialog(slot, res);
        });
      }
    }).catch(function () {
      showStorageErrorModal(S.validationFailedTitle, S.assetErrorImageUnreadableShortMessage || "无法读取所选文件。",
        "请重新选择本地存储中的有效文件。", S.existingAssetsKept);
    });
  }

  function showImageConfirmDialog(slot, result) {
    var slotTitles = {
      CHARACTER_PNG: S.slotCharacterPng, CHARACTER_GIF: S.slotCharacterGif,
      PIPE_CAP: S.slotPipeCap, PIPE_BODY: S.slotPipeBody, BACKGROUND_PNG: S.slotBackground
    };
    showModal(function () {
      var box = el("div", "np-modal");
      box.appendChild(el("div", "np-modal-title" + (result.ok ? "" : " danger"),
        result.ok ? S.confirmImagePrefix.replace("%1$s", slotTitles[slot] || "") : S.validationFailedTitle));
      if (!result.ok) {
        box.appendChild(el("div", "np-modal-detail", result.detectedSize || ""));
        box.appendChild(el("div", "np-modal-error-line", result.message));
        box.appendChild(el("div", "np-modal-note", S.suggestText ? S.suggestText : (result.suggestion || "")));
        box.appendChild(el("div", "np-modal-note", S.existingAssetsKept));
        var actBad = el("div", "np-modal-actions");
        actBad.appendChild(button("np-btn np-btn-primary", S.gotIt, function () {
          clickSfx(); closeModal();
        }));
        box.appendChild(actBad);
        return box;
      }
      var preview = el("div", "np-preview-box");
      var img = el("img");
      img.src = result.dataUrl;
      img.alt = "";
      preview.appendChild(img);
      box.appendChild(preview);
      box.appendChild(el("div", "np-modal-detail", result.actualSizeAndRatio));
      if (result.gifFramesText) box.appendChild(el("div", "np-modal-note", result.gifFramesText));
      if (result.conversionNote) box.appendChild(el("div", "np-modal-gold-note", result.conversionNote));
      if (result.warning) box.appendChild(el("div", "np-modal-warn", result.warning));
      var actions = el("div", "np-modal-actions");
      actions.appendChild(button("np-btn np-btn-primary", S.confirmReplace, function () {
        clickSfx();
        var raw = atob(result.dataUrl.split(",")[1]);
        var arr = new Uint8Array(raw.length);
        for (var i = 0; i < raw.length; i++) arr[i] = raw.charCodeAt(i);
        A.storeAsset(slot, arr, result.ext, app.state).then(function (stored) {
          if (!stored.ok) {
            showStorageErrorModal(S.validationFailedTitle, stored.message, "", S.existingAssetsKept);
            return;
          }
          var oldPath = null;
          if (slot === "CHARACTER_PNG") { oldPath = app.state.customPngPath; app.state.customPngPath = stored.path; }
          else if (slot === "CHARACTER_GIF") { oldPath = app.state.customGifPath; app.state.customGifPath = stored.path; }
          else if (slot === "PIPE_CAP") { oldPath = app.state.customPipeCapPath; app.state.customPipeCapPath = stored.path; }
          else if (slot === "PIPE_BODY") { oldPath = app.state.customPipeBodyPath; app.state.customPipeBodyPath = stored.path; }
          else if (slot === "BACKGROUND_PNG") { oldPath = app.state.customBgPath; app.state.customBgPath = stored.path; }
          if (slot === "CHARACTER_PNG") skinPreviewId = "custom_png";
          else if (slot === "CHARACTER_GIF") skinPreviewId = "custom_gif";
          else if (slot === "PIPE_CAP" || slot === "PIPE_BODY") {
            if (app.state.customPipeCapPath && app.state.customPipeBodyPath) skinPreviewId = "custom_pipe";
          } else if (slot === "BACKGROUND_PNG") skinPreviewId = "custom_bg";
          closeModal();
          save();
          if (oldPath && oldPath !== stored.path) A.deleteAssetFile(oldPath);
          rerender();
        });
      }));
      actions.appendChild(button("np-btn np-btn-secondary", S.cancel, function () {
        clickSfx(); closeModal();
      }));
      box.appendChild(actions);
      return box;
    });
  }

  function showAudioConfirmDialog(slot, result) {
    var titles = { BGM_AUDIO: S.confirmAudioBgm, JUMP_SFX: S.confirmAudioJump, CRASH_SFX: S.confirmAudioCrash };
    showModal(function () {
      var box = el("div", "np-modal");
      box.appendChild(el("div", "np-modal-title" + (result.ok ? "" : " danger"),
        result.ok ? (titles[slot] || S.audioConfirmTitleDefault) : S.audioValidationFailedTitle));
      if (!result.ok) {
        box.appendChild(el("div", "np-modal-detail", result.message));
        box.appendChild(el("div", "np-modal-note", result.suggestion));
        box.appendChild(el("div", "np-modal-note", S.audioExistingKept));
        var badAct = el("div", "np-modal-actions");
        badAct.appendChild(button("np-btn np-btn-primary", S.gotIt, function () {
          clickSfx(); closeModal();
        }));
        box.appendChild(badAct);
        return box;
      }
      box.appendChild(el("div", "np-modal-body", S.audioStatusCurrent.replace("%1$s", result.fileName || "")));
      box.appendChild(el("div", "np-modal-note", "格式：" + result.format + "  ·  时长：" + result.durationText));
      box.appendChild(el("div", "np-modal-note", S.audioConfirmHint));
      var actions = el("div", "np-modal-actions");
      actions.appendChild(button("np-btn np-btn-primary", S.confirmUse, function () {
        clickSfx();
        var raw = atob(result.dataUrl.split(",")[1]);
        var arr = new Uint8Array(raw.length);
        for (var i = 0; i < raw.length; i++) arr[i] = raw.charCodeAt(i);
        A.storeAsset(slot, arr, result.ext, app.state).then(function (stored) {
          if (!stored.ok) {
            showStorageErrorModal(S.audioValidationFailedTitle, stored.message, "", S.audioExistingKept);
            return;
          }
          var oldPath = null;
          if (slot === "BGM_AUDIO") {
            oldPath = app.state.customBgmPath;
            app.state.customBgmPath = stored.path;
            app.state.customBgmFileName = result.fileName;
          } else if (slot === "JUMP_SFX") {
            oldPath = app.state.customJumpSfxPath;
            app.state.customJumpSfxPath = stored.path;
            app.state.customJumpSfxName = result.fileName;
          } else {
            oldPath = app.state.customCrashSfxPath;
            app.state.customCrashSfxPath = stored.path;
            app.state.customCrashSfxName = result.fileName;
          }
          closeModal();
          save();
          window.NPAudio.configure(app.state);
          if (oldPath && oldPath !== stored.path) A.deleteAssetFile(oldPath);
          rerender();
        });
      }));
      actions.appendChild(button("np-btn np-btn-secondary", S.cancel, function () {
        clickSfx(); closeModal();
      }));
      box.appendChild(actions);
      return box;
    });
  }

  /* ---------- 设置 ---------- */
  function volumeBlock(label, key, onCommit) {
    var block = el("div", "np-slider-block");
    var head = el("div", "np-slider-head");
    head.appendChild(el("span", "np-slider-label", label));
    var pct = el("span", "np-slider-pct", Math.round(app.state[key] * 100) + "%");
    head.appendChild(pct);
    block.appendChild(head);
    var hit = el("div", "np-slider-hit");
    var track = el("div", "np-slider-track");
    var fill = el("div", "np-slider-fill");
    var thumb = el("div", "np-slider-thumb");
    track.appendChild(fill);
    track.appendChild(thumb);
    hit.appendChild(track);
    function paint(v) {
      fill.style.width = (v * 100) + "%";
      thumb.style.left = (v * 100) + "%";
      pct.textContent = Math.round(v * 100) + "%";
    }
    paint(app.state[key]);
    function update(clientX) {
      var rect = track.getBoundingClientRect();
      var v = Math.max(0, Math.min(1, (clientX - rect.left) / (rect.width || 1)));
      app.state[key] = v;
      paint(v);
    }
    hit.addEventListener("touchstart", function (e) {
      if (e.touches[0]) update(e.touches[0].clientX);
    }, { passive: true });
    hit.addEventListener("touchmove", function (e) {
      if (e.touches[0]) update(e.touches[0].clientX);
    }, { passive: true });
    hit.addEventListener("touchend", function () { onCommit(); });
    hit.addEventListener("mousedown", function (e) {
      update(e.clientX);
      function move(ev) { update(ev.clientX); }
      function up() {
        document.removeEventListener("mousemove", move);
        document.removeEventListener("mouseup", up);
        onCommit();
      }
      document.addEventListener("mousemove", move);
      document.addEventListener("mouseup", up);
    });
    block.appendChild(hit);
    return block;
  }

  function toggleRow(label, icon, key, extraOnCommit) {
    var row = el("div", "np-setting-row");
    var title = el("div", "np-setting-title");
    title.appendChild(el("span", "np-setting-icon", icon));
    title.appendChild(document.createTextNode(label));
    row.appendChild(title);
    var chip = button("np-toggle-chip" + (app.state[key] ? " on" : ""),
      app.state[key] ? S.switchOn : S.switchOff, function () {
        app.state[key] = !app.state[key];
        save();
        window.NPAudio.configure(app.state);
        if (extraOnCommit) extraOnCommit();
        rerender();
      });
    row.appendChild(chip);
    return row;
  }

  function audioBlock(title, kind, statusText, spec, restoreLabel, restoreKey, uploadTag) {
    var block = el("div", "np-audio-block");
    var head = el("div", "np-audio-head");
    head.appendChild(el("div", "np-audio-title", title));
    var up = button("np-btn-mini", "⬆ " + S.upload, function () {
      if (!requireCreatorUnlock()) return;
      showModal(function () {
        var box = el("div", "np-modal");
        box.appendChild(el("div", "np-modal-title", S.assetSourceTitle));
        box.appendChild(el("div", "np-modal-body", "小红书容器当前仅允许选择图片和视频，无法从手机文件或相册导入音频，因此自定义 BGM / 音效暂不可用；仍可使用内置音频和音量设置。"));
        box.appendChild(el("div", "np-modal-note", S.audioExistingKept));
        var act = el("div", "np-modal-actions");
        act.appendChild(button("np-btn np-btn-secondary", S.cancel, function () {
          clickSfx(); closeModal();
        }));
        box.appendChild(act);
        return box;
      });
    });
    up.setAttribute("data-tag", uploadTag);
    head.appendChild(up);
    block.appendChild(head);
    var info = el("div", "np-audio-info");
    info.appendChild(el("div", "np-audio-status", statusText));
    info.appendChild(el("div", "np-audio-spec", spec));
    if (app.state[restoreKey]) {
      info.appendChild(button("np-btn-ghost", restoreLabel, function () {
        clickSfx();
        var old = app.state[restoreKey];
        app.state[restoreKey] = null;
        if (kind === "BGM_AUDIO") app.state.customBgmFileName = null;
        if (kind === "JUMP_SFX") app.state.customJumpSfxName = null;
        if (kind === "CRASH_SFX") app.state.customCrashSfxName = null;
        save();
        window.NPAudio.configure(app.state);
        A.deleteAssetFile(old);
        rerender();
      }));
    }
    block.appendChild(info);
    return block;
  }

  function renderSettings() {
    var view = el("div", "np-view");
    var scroll = el("div", "np-scroll");
    var page = el("div", "np-page");
    page.appendChild(subHeader(S.backToMainMenu, S.settingsKicker, S.settingsTitle, S.settingsSubtitle, goHome));

    var credit = el("div", "np-credit");
    credit.appendChild(el("div", "np-credit-line", S.attributionArt));
    credit.appendChild(el("div", "np-credit-line np-credit-dev", S.attributionDev));
    page.appendChild(credit);

    var diffCard = el("div", "np-section-card np-settings-card");
    diffCard.appendChild(el("div", "np-section-label", S.settingsDifficultySection));
    var grid = difficultyRow("settings", app.state.selectedDifficulty, function (id) {
      app.state.selectedDifficulty = id;
      save();
      rerender();
    });
    grid.style.marginTop = "14px";
    diffCard.appendChild(grid);
    page.appendChild(diffCard);

    var audioCard = el("div", "np-section-card np-settings-card");
    audioCard.appendChild(el("div", "np-section-label", S.settingsAudioSection));
    audioCard.appendChild(toggleRow(S.bgmToggle, "♪", "bgmEnabled"));
    audioCard.appendChild(volumeBlock(S.bgmVolume, "bgmVolume", function () {
      save(); window.NPAudio.configure(app.state);
    }));
    audioCard.appendChild(el("div", "np-divider"));

    audioCard.appendChild(audioBlock(S.slotBgm, "BGM_AUDIO",
      app.state.customBgmFileName
        ? S.audioStatusCurrent.replace("%1$s", app.state.customBgmFileName)
        : S.bgmStatusDefault,
      S.bgmSpecHint, S.restoreDefaultBgm, "customBgmPath", "upload_custom_bgm_button"));
    audioCard.appendChild(el("div", "np-divider"));

    audioCard.appendChild(audioBlock(S.jumpSfxTitle, "JUMP_SFX",
      app.state.customJumpSfxName
        ? S.audioStatusCurrent.replace("%1$s", app.state.customJumpSfxName)
        : S.jumpSfxDefault,
      S.sfxSpecHint, S.restoreDefaultJumpSfx, "customJumpSfxPath", "upload_custom_jump_sfx_button"));
    audioCard.appendChild(el("div", "np-divider"));

    audioCard.appendChild(audioBlock(S.crashSfxTitle, "CRASH_SFX",
      app.state.customCrashSfxName
        ? S.audioStatusCurrent.replace("%1$s", app.state.customCrashSfxName)
        : S.crashSfxDefault,
      S.sfxSpecHint, S.restoreDefaultCrashSfx, "customCrashSfxPath", "upload_custom_crash_sfx_button"));
    audioCard.appendChild(el("div", "np-divider"));

    audioCard.appendChild(toggleRow(S.sfxToggle, "🔊", "sfxEnabled", function () {
      if (app.state.sfxEnabled) window.NPAudio.playSfx("BUTTON");
    }));
    audioCard.appendChild(volumeBlock(S.sfxVolume, "sfxVolume", function () {
      save(); window.NPAudio.configure(app.state);
    }));
    audioCard.appendChild(volumeBlock(S.masterVolume, "masterVolume", function () {
      save(); window.NPAudio.configure(app.state);
    }));
    audioCard.appendChild(el("div", "np-divider"));
    audioCard.appendChild(toggleRow(S.vibrationToggle, "📳", "vibrationEnabled"));
    page.appendChild(audioCard);
    scroll.appendChild(page);
    view.appendChild(scroll);
    return view;
  }

  function rerender() {
    var appEl = document.getElementById("app");
    var header = document.getElementById("np-header");
    if (header && header.parentNode) header.parentNode.removeChild(header);
    appEl.innerHTML = "";
    var shell = el("div", "np-shell");
    if (header) shell.appendChild(header);
    else {
      var h = el("div", "np-header");
      h.id = "np-header";
      h.appendChild(el("div", "np-brand-title", S.appName));
      shell.appendChild(h);
    }
    shell.appendChild(headerRule());
    var view;
    var isGame = route === "game";
    if (route === "home") view = renderHome();
    else if (route === "records") view = renderRecords();
    else if (route === "leaderboard") view = renderLeaderboard();
    else if (route === "result") view = renderResult();
    else if (isGame) view = el("div", "np-view np-game-view");
    else if (route === "category") view = renderCategory();
    else if (route === "skins") view = renderSkinPicker();
    else if (route === "settings") view = renderSettings();
    else view = renderHome();
    shell.appendChild(view);
    appEl.appendChild(shell);
    if (isGame) buildGame(view);
  }

  function handleBack() {
    if (modalRoot) { closeModal(); return; }
    if (route === "game") {
      if (window.NPGame.getPhase() === "GAME_OVER") { goHome(); return; }
      if (window.NPGame.isPaused()) { window.NPGame.setPaused(false); return; }
      window.NPGame.setPaused(true); return;
    }
    if (route === "skins") { skinPreviewId = null; navigate("category"); return; }
    goHome();
  }

  function init(appObject) {
    app = appObject;
    var staticHeader = document.getElementById("np-header");
    if (staticHeader) {
      staticHeader.addEventListener("click", function () {
        window.NPAudio.unlockAudio();
        clickSfx();
        if (route !== "home") goHome();
      });
    }
    document.addEventListener("keydown", function (e) {
      if (e.key === "Escape" || e.key === "Backspace") handleBack();
    });
    window.addEventListener("resize", function () { window.NPGame.resizeStage(); });
    document.addEventListener("visibilitychange", function () {
      window.NPAudio.setForeground(!document.hidden);
    });
    window.NPBack = handleBack;
    rerender();
  }

  window.NPUI = {
    init: init,
    rerender: rerender,
    showUnlockModal: showUnlockModal,
    requireCreatorUnlock: requireCreatorUnlock
  };
}());
