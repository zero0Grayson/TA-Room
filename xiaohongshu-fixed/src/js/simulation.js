/* FlappyGameSimulation.kt 1:1 JavaScript 移植
 * 所有参数与 GameConstants / Difficulty 完全一致；random 可注入以便测试 */
(function () {
  "use strict";

  var C = {
    VIRTUAL_WIDTH: 360,
    VIRTUAL_HEIGHT: 640,
    FRAME_MS: 16.666666,
    MIN_DT_FRAMES: 0.05,
    MAX_DT_FRAMES: 2.5,
    PIPE_WIDTH: 64,
    PIPE_SPAWN_SPACING: 210,
    PIPE_SPAWN_AHEAD_DISTANCE: 80,
    PIPE_FIRST_OFFSET: 60,
    PIPE_OFFSCREEN_MARGIN: 16,
    BIRD_DRAW_SIZE: 54,
    BIRD_HITBOX_HALF: 14,
    DEATH_FALL_GRAVITY_MULTIPLIER: 3.5,
    MAX_FALL_SPEED: 12,
    FLAP_TILT_DEGREES: -28,
    FALLING_TILT_DEGREES: 78,
    DEATH_TILT_DEGREES: 90,
    TILT_DEGREES_PER_FRAME: 2.4,
    DEATH_TILT_DEGREES_PER_FRAME: 5.5,
    GAP_MARGIN_TOP: 84,
    GAP_MARGIN_BOTTOM: 84,
    SCREEN_SHAKE_DURATION_MS: 260,
    BACKGROUND_SCROLL_FACTOR: 0.45,
    BIRD_START_WIDTH_RATIO: 0.28,
    BIRD_START_MIN_X: 72,
    BIRD_START_MAX_X: 140,
    SPAWN_HEIGHT_RATIO: 0.45,
    COMFORT_TAP_INTERVAL_FRAMES: 12,
    GAP_DELTA_SAFETY_FACTOR: 0.55
  };
  C.BIRD_FLOOR_Y = C.VIRTUAL_HEIGHT - C.BIRD_HITBOX_HALF;

  function clamp(value, min, max) {
    return value < min ? min : (value > max ? max : value);
  }

  function moveTowards(current, target, maxDelta) {
    if (current < target) return Math.min(current + maxDelta, target);
    if (current > target) return Math.max(current - maxDelta, target);
    return target;
  }

  function Simulation(difficulty, random) {
    this.difficulty = difficulty;
    this.random = random || Math.random;
    this.reset(C.VIRTUAL_WIDTH);
    var framesBetweenPipes = C.PIPE_SPAWN_SPACING / difficulty.obstacleSpeed;
    var climbPerFrame = -difficulty.flapForce -
      difficulty.gravity * C.COMFORT_TAP_INTERVAL_FRAMES / 2;
    this.maxGapCenterDelta = framesBetweenPipes * climbPerFrame * C.GAP_DELTA_SAFETY_FACTOR;
  }

  Simulation.prototype.reset = function (virtualWidth) {
    this.phase = "READY";
    this.score = 0;
    this.birdX = clamp(
      virtualWidth * C.BIRD_START_WIDTH_RATIO,
      C.BIRD_START_MIN_X,
      C.BIRD_START_MAX_X
    );
    this.birdY = C.VIRTUAL_HEIGHT * C.SPAWN_HEIGHT_RATIO;
    this.velocityY = 0;
    this.birdTiltDegrees = 0;
    this.bgScrollVirtualPx = 0;
    this.pipes = [];
    this.nextPipeId = 1;
    this.shakeElapsedMs = C.SCREEN_SHAKE_DURATION_MS;
  };

  Simulation.prototype.onTap = function (virtualWidth) {
    if (this.phase === "READY") {
      this.phase = "PLAYING";
      this.velocityY = this.difficulty.flapForce;
      this.birdTiltDegrees = C.FLAP_TILT_DEGREES;
      this.spawnInitialPipes(virtualWidth);
      return "FLAPPED";
    }
    if (this.phase === "PLAYING") {
      this.velocityY = this.difficulty.flapForce;
      this.birdTiltDegrees = C.FLAP_TILT_DEGREES;
      return "FLAPPED";
    }
    return "IGNORED";
  };

  Simulation.prototype.spawnInitialPipes = function (virtualWidth) {
    this.pipes = [];
    var firstX = virtualWidth + C.PIPE_FIRST_OFFSET;
    this.pipes.push(this.createPipeAt(firstX));
    this.pipes.push(this.createPipeAt(firstX + C.PIPE_SPAWN_SPACING));
  };

  Simulation.prototype.createPipeAt = function (x) {
    var gap = this.difficulty.gapHeightPx;
    var minCenter = C.GAP_MARGIN_TOP + gap / 2;
    var maxCenter = C.VIRTUAL_HEIGHT - C.GAP_MARGIN_BOTTOM - gap / 2;
    var center = maxCenter > minCenter
      ? minCenter + this.random() * (maxCenter - minCenter)
      : C.VIRTUAL_HEIGHT / 2;
    if (this.pipes.length > 0) {
      var prev = this.pipes[this.pipes.length - 1];
      var previousCenter = (prev.gapTopY + prev.gapBottomY) / 2;
      center = clamp(
        clamp(center, previousCenter - this.maxGapCenterDelta, previousCenter + this.maxGapCenterDelta),
        minCenter,
        maxCenter
      );
    }
    return {
      id: this.nextPipeId++,
      x: x,
      gapTopY: center - gap / 2,
      gapBottomY: center + gap / 2,
      scored: false
    };
  };

  Simulation.prototype.step = function (dtMs, virtualWidth) {
    var dtFrames = clamp(dtMs / C.FRAME_MS, C.MIN_DT_FRAMES, C.MAX_DT_FRAMES);
    var scoredNow = false;
    var collidedNow = false;
    var d = this.difficulty;

    if (this.shakeElapsedMs < C.SCREEN_SHAKE_DURATION_MS) {
      this.shakeElapsedMs = Math.min(this.shakeElapsedMs + dtMs, C.SCREEN_SHAKE_DURATION_MS);
    }

    if (this.phase === "READY") {
      this.bgScrollVirtualPx = (this.bgScrollVirtualPx || 0) + this.backgroundScrollStep(dtFrames);
    } else if (this.phase === "PLAYING") {
      this.bgScrollVirtualPx = (this.bgScrollVirtualPx || 0) + this.backgroundScrollStep(dtFrames);
      this.velocityY = Math.min(this.velocityY + d.gravity * dtFrames, C.MAX_FALL_SPEED);
      this.birdY += this.velocityY * dtFrames;
      if (this.birdY < C.BIRD_HITBOX_HALF) {
        this.birdY = C.BIRD_HITBOX_HALF;
        if (this.velocityY < 0) this.velocityY = 0;
      }
      this.birdTiltDegrees = this.pitchTowards(this.birdTiltDegrees, this.velocityY, dtFrames);

      scoredNow = this.advancePipes(dtFrames);
      this.trimAndSpawnPipes(virtualWidth);

      if (this.checkCollision()) {
        this.phase = "GAME_OVER";
        this.birdY = clamp(this.birdY, C.BIRD_HITBOX_HALF, C.BIRD_FLOOR_Y);
        this.shakeElapsedMs = 0;
        collidedNow = true;
      }
    } else if (this.phase === "GAME_OVER") {
      if (this.birdY < C.BIRD_FLOOR_Y) {
        this.velocityY = Math.min(
          this.velocityY + d.gravity * C.DEATH_FALL_GRAVITY_MULTIPLIER * dtFrames,
          C.MAX_FALL_SPEED
        );
        this.birdY = Math.min(this.birdY + this.velocityY * dtFrames, C.BIRD_FLOOR_Y);
      }
      if (this.birdY >= C.BIRD_FLOOR_Y) {
        this.birdY = C.BIRD_FLOOR_Y;
        this.velocityY = 0;
      }
      this.birdTiltDegrees = moveTowards(
        this.birdTiltDegrees,
        C.DEATH_TILT_DEGREES,
        C.DEATH_TILT_DEGREES_PER_FRAME * dtFrames
      );
    }

    return { scored: scoredNow, collided: collidedNow };
  };

  Simulation.prototype.backgroundScrollStep = function (dtFrames) {
    return this.difficulty.obstacleSpeed * C.BACKGROUND_SCROLL_FACTOR * dtFrames;
  };

  Simulation.prototype.pitchTowards = function (current, velocityY, dtFrames) {
    var target;
    if (velocityY <= 0) {
      target = C.FLAP_TILT_DEGREES;
    } else {
      var fall = clamp(velocityY / C.MAX_FALL_SPEED, 0, 1);
      target = C.FLAP_TILT_DEGREES +
        (C.FALLING_TILT_DEGREES - C.FLAP_TILT_DEGREES) * fall;
    }
    return moveTowards(current, target, C.TILT_DEGREES_PER_FRAME * dtFrames);
  };

  Simulation.prototype.advancePipes = function (dtFrames) {
    var step = this.difficulty.obstacleSpeed * dtFrames;
    var scoredNow = false;
    for (var i = 0; i < this.pipes.length; i++) {
      var pipe = this.pipes[i];
      var movedX = pipe.x - step;
      var justCleared = !pipe.scored && movedX + C.PIPE_WIDTH / 2 < this.birdX;
      pipe.x = movedX;
      if (justCleared) {
        pipe.scored = true;
        this.score += 1;
        scoredNow = true;
      }
    }
    return scoredNow;
  };

  Simulation.prototype.trimAndSpawnPipes = function (virtualWidth) {
    while (this.pipes.length > 0 &&
      this.pipes[0].x + C.PIPE_WIDTH < -C.PIPE_OFFSCREEN_MARGIN) {
      this.pipes.shift();
    }
    var lastX = this.pipes.length > 0
      ? this.pipes[this.pipes.length - 1].x
      : (virtualWidth + C.PIPE_FIRST_OFFSET);
    if (lastX < virtualWidth + C.PIPE_SPAWN_AHEAD_DISTANCE) {
      this.pipes.push(this.createPipeAt(lastX + C.PIPE_SPAWN_SPACING));
    }
  };

  Simulation.prototype.checkCollision = function () {
    var radius = C.BIRD_HITBOX_HALF;
    var left = this.birdX - radius;
    var right = this.birdX + radius;
    var top = this.birdY - radius;
    var bottom = this.birdY + radius;
    if (bottom >= C.VIRTUAL_HEIGHT) return true;
    for (var i = 0; i < this.pipes.length; i++) {
      var pipe = this.pipes[i];
      var overlapsHorizontally = right > pipe.x && left < pipe.x + C.PIPE_WIDTH;
      if (overlapsHorizontally && (top < pipe.gapTopY || bottom > pipe.gapBottomY)) {
        return true;
      }
    }
    return false;
  };

  window.NPSimulation = {
    Constants: C,
    Simulation: Simulation
  };
}());
