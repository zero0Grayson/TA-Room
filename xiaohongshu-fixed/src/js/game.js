/* 游戏舞台：Canvas 2D 渲染 + 帧循环，与 GameStageCanvas.kt / GameScreen.kt 对齐 */
(function () {
  "use strict";

  var C = window.NPSimulation.Constants;
  var state = null;
  var sim = null;
  var sceneImages = null;
  var imageLoadToken = 0;
  var canvas = null;
  var ctx = null;
  var stageBox = null;
  var stageWrap = null;
  var scoreEl = null;
  var hintEl = null;
  var pauseOverlayEl = null;
  var hudBestEl = null;
  var rafId = 0;
  var lastFrameMs = 0;
  var animationElapsedMs = 0;
  var uiPhase = "READY";
  var isPaused = false;
  var hitFlashElapsedMs = 999;
  var landingWaitMs = 0;
  var landingHoldMs = 0;
  var gameOverTriggered = false;
  var callbacks = {};

  function setCallbacks(cb) { callbacks = cb || {}; }

  function vibrateCollision() {
    if (state && state.vibrationEnabled === false) return;
    var miniTool = window.xhs && window.xhs.miniTool;
    if (!miniTool || typeof miniTool.vibrateShort !== "function") return;
    try {
      miniTool.vibrateShort({ type: "heavy" }).catch(function () {});
    } catch (e) {}
  }

  function updateHud() {
    if (hudBestEl && state) {
      var diff = window.NPModels.difficultyById(state.selectedDifficulty);
      var best = state.scoresByDifficulty[diff.id] ? state.scoresByDifficulty[diff.id].highScore : 0;
      hudBestEl.innerHTML = "BEST " + diff.name + " <b>" + best + "</b>";
    }
    if (scoreEl && sim) scoreEl.textContent = String(sim.score);
    if (hintEl) {
      if (uiPhase === "READY" && !isPaused) hintEl.classList.remove("np-hidden");
      else hintEl.classList.add("np-hidden");
    }
    if (pauseOverlayEl) {
      if (isPaused && uiPhase !== "GAME_OVER") pauseOverlayEl.classList.remove("np-hidden");
      else pauseOverlayEl.classList.add("np-hidden");
    }
  }

  function popScore() {
    if (!scoreEl) return;
    scoreEl.classList.remove("pop");
    void scoreEl.offsetWidth;
    scoreEl.classList.add("pop");
    setTimeout(function () { if (scoreEl) scoreEl.classList.remove("pop"); }, 190);
  }

  function resizeStage() {
    if (!stageWrap || !stageBox || !canvas) return;
    var maxW = stageWrap.clientWidth - 6;
    var maxH = stageWrap.clientHeight - 6;
    if (maxW <= 0 || maxH <= 0) return;
    var w = Math.min(maxW, maxH * 9 / 16);
    var h = w * 16 / 9;
    var dpr = Math.min(window.devicePixelRatio || 1, 2);
    stageBox.style.width = Math.round(w) + "px";
    stageBox.style.height = Math.round(h) + "px";
    var pxW = Math.max(1, Math.round(w * dpr));
    var pxH = Math.max(1, Math.round(h * dpr));
    if (canvas.width !== pxW || canvas.height !== pxH) {
      canvas.width = pxW;
      canvas.height = pxH;
    }
  }

  function drawBackground(img) {
    if (!img) {
      ctx.fillStyle = "#101A29";
      ctx.fillRect(0, 0, C.VIRTUAL_WIDTH, C.VIRTUAL_HEIGHT);
      return;
    }
    var aspect = img.naturalWidth / img.naturalHeight;
    var tileH = C.VIRTUAL_HEIGHT;
    var tileW = tileH * aspect;
    var scroll = ((sim.bgScrollVirtualPx || 0) % tileW + tileW) % tileW;
    var x = -scroll;
    while (x < C.VIRTUAL_WIDTH) {
      ctx.drawImage(img, x, 0, tileW, tileH);
      x += tileW;
    }
  }

  function drawPipePair(pipe, capImg, bodyImg) {
    var pipeW = C.PIPE_WIDTH;
    var capH = capImg ? pipeW * (capImg.naturalHeight / capImg.naturalWidth) : pipeW * 2;
    var bodyH = bodyImg ? pipeW * (bodyImg.naturalHeight / bodyImg.naturalWidth) : pipeW;
    var x = pipe.x;
    var gapTop = pipe.gapTopY;
    var gapBottom = pipe.gapBottomY;
    var overlap = 1 / (canvas.height / C.VIRTUAL_HEIGHT); // ~1 screen px in virtual units

    // Top pipe (mirrored cap + upward body tiles)
    ctx.save();
    ctx.beginPath();
    ctx.rect(x, 0, pipeW, gapTop);
    ctx.clip();
    if (capImg) {
      ctx.save();
      ctx.translate(x, gapTop);
      ctx.scale(1, -1);
      ctx.drawImage(capImg, 0, 0, pipeW, capH);
      ctx.restore();
    }
    if (bodyImg) {
      var capTop = gapTop - capH;
      var y = capTop + overlap;
      while (y > 0) {
        y -= bodyH;
        ctx.drawImage(bodyImg, x, y, pipeW, bodyH + overlap);
      }
    }
    ctx.restore();

    // Bottom pipe (upright cap + downward body tiles)
    ctx.save();
    ctx.beginPath();
    ctx.rect(x, gapBottom, pipeW, C.VIRTUAL_HEIGHT - gapBottom);
    ctx.clip();
    if (capImg) ctx.drawImage(capImg, x, gapBottom, pipeW, capH);
    if (bodyImg) {
      var startY = gapBottom + capH - overlap;
      for (var by = startY; by < C.VIRTUAL_HEIGHT; by += bodyH) {
        ctx.drawImage(bodyImg, x, by, pipeW, bodyH + overlap);
      }
    }
    ctx.restore();
  }

  function drawBird(img) {
    if (!img) return;
    var drawH = C.BIRD_DRAW_SIZE;
    var drawW = drawH * (img.naturalWidth / img.naturalHeight);
    var bob = 0;
    var tilt = sim.birdTiltDegrees;
    if (sim.phase === "READY") {
      var t = animationElapsedMs / 1400 * Math.PI * 2;
      bob = Math.sin(t) * 5;
      tilt = Math.cos(t) * 4;
    }
    var cx = sim.birdX;
    var cy = sim.birdY + bob;
    ctx.save();
    ctx.translate(cx, cy);
    ctx.rotate(tilt * Math.PI / 180);
    ctx.drawImage(img, -drawW / 2, -drawH / 2, drawW, drawH);
    ctx.restore();
  }

  function render(images) {
    if (!ctx || !sim || !canvas || !canvas.height) return;
    var scale = canvas.height / C.VIRTUAL_HEIGHT;
    ctx.setTransform(1, 0, 0, 1, 0, 0);
    ctx.clearRect(0, 0, canvas.width, canvas.height);
    ctx.setTransform(scale, 0, 0, scale, 0, 0);
    ctx.imageSmoothingEnabled = false;

    var progress = sim.shakeElapsedMs / C.SCREEN_SHAKE_DURATION_MS;
    var shakeX = 0, shakeY = 0;
    var shakeAllowed = !state || state.vibrationEnabled !== false;
    if (progress < 1 && shakeAllowed) {
      var decay = (1 - progress) * (1 - progress);
      var amp = 8; // virtual units, aligned to Android dp amplitude
      var freq = progress * 10 * Math.PI;
      shakeX = Math.sin(freq) * amp * decay;
      shakeY = Math.sin(freq * 1.37) * amp * 0.6 * decay;
    }

    ctx.save();
    ctx.translate(shakeX, shakeY);
    drawBackground(images.bg);
    for (var i = 0; i < sim.pipes.length; i++) {
      drawPipePair(sim.pipes[i], images.cap, images.body);
    }
    drawBird(images.bird);
    ctx.restore();

    // Crash flash drawn outside the shaken scene
    if (hitFlashElapsedMs < 110 && shakeAllowed) {
      var remaining = 1 - hitFlashElapsedMs / 110;
      ctx.setTransform(scale, 0, 0, scale, 0, 0);
      ctx.fillStyle = "rgba(255,255,255," + (remaining * remaining * 0.55) + ")";
      ctx.fillRect(0, 0, C.VIRTUAL_WIDTH, C.VIRTUAL_HEIGHT);
    }
  }

  function loadImages() {
    var paths = window.NPAssets;
    var pipe = paths.pipePaths(state);
    return Promise.all([
      paths.loadImage(paths.characterPath(state)),
      paths.loadImage(pipe.cap),
      paths.loadImage(pipe.body),
      paths.loadImage(paths.backgroundPath(state))
    ]).then(function (arr) {
      return Promise.all([
        arr[0] || paths.loadImage("./assets/bird_01.webp"),
        arr[1] || paths.loadImage("./assets/pipe_01_cap.webp"),
        arr[2] || paths.loadImage("./assets/pipe_01_body.webp"),
        arr[3] || paths.loadImage("./assets/bg_01.webp")
      ]).then(function (images) {
        if (!images[0] || !images[1] || !images[2]) throw new Error("required-game-image-load-failed");
        return { bird: images[0], cap: images[1], body: images[2], bg: images[3] };
      });
    });
  }

  function frame(now) {
    if (!sim) return;
    if (!sceneImages) {
      rafId = requestAnimationFrame(frame);
      return;
    }
    if (!lastFrameMs) lastFrameMs = now;
    var rawDt = now - lastFrameMs;
    lastFrameMs = now;
    var dtMs = Math.max(1, Math.min(50, rawDt));
    animationElapsedMs = (animationElapsedMs + Math.round(dtMs)) % 600000;
    hitFlashElapsedMs += dtMs;

    if (!isPaused) {
      var events = sim.step(dtMs, C.VIRTUAL_WIDTH);
      if (events.scored) {
        popScore();
        scoreEl.textContent = String(sim.score);
      }
      if (events.collided) {
        uiPhase = "GAME_OVER";
        hitFlashElapsedMs = 0;
        landingWaitMs = 0;
        landingHoldMs = 0;
        gameOverTriggered = false;
        window.NPAudio.playSfx("HIT");
        vibrateCollision();
        updateHud();
      }
      if (uiPhase === "GAME_OVER" && !gameOverTriggered) {
        if (sim.birdY < C.BIRD_FLOOR_Y) {
          landingWaitMs += dtMs;
          if (landingWaitMs > 1500) landingWaitMs = 1500;
        } else {
          landingHoldMs += dtMs;
          if (landingHoldMs >= 240) {
            gameOverTriggered = true;
            window.NPAudio.playSfx("GAME_OVER");
            if (callbacks.onGameFinished) callbacks.onGameFinished(sim.score);
          }
        }
      }
    }

    render(sceneImages);
    rafId = requestAnimationFrame(frame);
  }

  function bindTapInput() {
    if (!stageBox || stageBox.__npTapBound) return;
    stageBox.__npTapBound = true;
    if (window.PointerEvent) {
      stageBox.addEventListener("pointerdown", function (e) {
        if (e.target && e.target.closest && e.target.closest("button")) return;
        e.preventDefault();
        tap();
      });
      return;
    }
    var lastTouchMs = 0;
    stageBox.addEventListener("touchstart", function (e) {
      if (e.target && e.target.closest && e.target.closest("button")) return;
      lastTouchMs = Date.now();
      e.preventDefault();
      tap();
    }, { passive: false });
    stageBox.addEventListener("mousedown", function (e) {
      if (Date.now() - lastTouchMs < 500) return;
      if (e.target && e.target.closest && e.target.closest("button")) return;
      e.preventDefault();
      tap();
    });
  }

  function start(gameState) {
    state = gameState;
    canvas = document.getElementById("np-game-canvas");
    ctx = canvas.getContext("2d");
    stageBox = document.getElementById("np-stage-box");
    stageWrap = document.getElementById("np-stage-wrap");
    scoreEl = document.getElementById("np-game-score");
    hintEl = document.getElementById("np-game-hint");
    pauseOverlayEl = document.getElementById("np-game-pause-overlay");
    hudBestEl = document.getElementById("np-game-best");
    bindTapInput();

    var diff = window.NPModels.difficultyById(state.selectedDifficulty);
    sim = new window.NPSimulation.Simulation(diff);
    sceneImages = null;
    var loadToken = ++imageLoadToken;
    uiPhase = "READY";
    isPaused = false;
    animationElapsedMs = 0;
    hitFlashElapsedMs = 999;
    lastFrameMs = 0;
    landingWaitMs = 0;
    landingHoldMs = 0;
    gameOverTriggered = false;
    resizeStage();
    updateHud();
    loadImages().then(function (images) {
      if (!sim || loadToken !== imageLoadToken) return;
      sceneImages = images;
      lastFrameMs = 0;
    }).catch(function () {
      if (!sim || loadToken !== imageLoadToken) return;
      sceneImages = { bird: null, cap: null, body: null, bg: null };
      if (hintEl) hintEl.textContent = "游戏素材加载失败，请退出后重新打开";
    });
    if (rafId) cancelAnimationFrame(rafId);
    rafId = requestAnimationFrame(frame);
  }

  function stop() {
    if (rafId) cancelAnimationFrame(rafId);
    rafId = 0;
    sim = null;
    sceneImages = null;
    imageLoadToken++;
  }

  function tap() {
    if (!sim || !sceneImages || isPaused || uiPhase === "GAME_OVER") return;
    var outcome = sim.onTap(C.VIRTUAL_WIDTH);
    if (outcome === "FLAPPED") {
      uiPhase = "PLAYING";
      window.NPAudio.unlockAudio();
      window.NPAudio.playSfx("FLAP");
      updateHud();
    }
  }

  function setPaused(paused) {
    if (!sim || uiPhase === "GAME_OVER") return;
    isPaused = paused;
    lastFrameMs = 0;
    updateHud();
  }

  function isPausedNow() { return isPaused; }
  function getPhase() { return uiPhase; }

  function restart() {
    if (!sim || !state) return;
    var diff = window.NPModels.difficultyById(state.selectedDifficulty);
    sim = new window.NPSimulation.Simulation(diff);
    sceneImages = null;
    var loadToken = ++imageLoadToken;
    uiPhase = "READY";
    isPaused = false;
    animationElapsedMs = 0;
    hitFlashElapsedMs = 999;
    lastFrameMs = 0;
    landingWaitMs = 0;
    landingHoldMs = 0;
    gameOverTriggered = false;
    updateHud();
    loadImages().then(function (images) {
      if (!sim || loadToken !== imageLoadToken) return;
      sceneImages = images;
      lastFrameMs = 0;
    }).catch(function () {
      if (!sim || loadToken !== imageLoadToken) return;
      sceneImages = { bird: null, cap: null, body: null, bg: null };
      if (hintEl) hintEl.textContent = "游戏素材加载失败，请退出后重新打开";
    });
  }

  window.NPGame = {
    start: start,
    stop: stop,
    tap: tap,
    setPaused: setPaused,
    isPaused: isPausedNow,
    getPhase: getPhase,
    restart: restart,
    resizeStage: resizeStage,
    setCallbacks: setCallbacks
  };
}());
