/* 游戏常量、难度、皮肤目录、存档模型 —— 与 Android 原版一一对应 */
(function () {
  "use strict";

  var DIFFICULTIES = [
    { id: "easy",   name: "简单", gravity: 0.13, obstacleSpeed: 1.45, gapHeightPx: 225, flapForce: -4.2 },
    { id: "normal", name: "普通", gravity: 0.15, obstacleSpeed: 1.70, gapHeightPx: 210, flapForce: -4.4 },
    { id: "medium", name: "中等", gravity: 0.17, obstacleSpeed: 1.90, gapHeightPx: 195, flapForce: -4.6 },
    { id: "hard",   name: "困难", gravity: 0.19, obstacleSpeed: 2.15, gapHeightPx: 160, flapForce: -4.8 }
  ];

  var CHARACTERS = [
    { id: "bird_01", name: "蝙蝠侠" },
    { id: "bird_02", name: "夜翼" },
    { id: "bird_03", name: "红头罩" },
    { id: "bird_04", name: "红罗宾" },
    { id: "bird_05", name: "罗宾" },
    { id: "bird_06", name: "小乔" },
    { id: "bird_07", name: "康纳" },
    { id: "bird_08", name: "超人" }
  ];

  var OBSTACLES = [
    { id: "pipe_01", name: "障碍物一" },
    { id: "pipe_02", name: "障碍物二" },
    { id: "pipe_03", name: "障碍物三" },
    { id: "pipe_04", name: "障碍物四" }
  ];

  var BACKGROUNDS = [
    { id: "bg_01", name: "背景一" },
    { id: "bg_02", name: "背景二" },
    { id: "bg_03", name: "背景三" },
    { id: "bg_04", name: "背景四" },
    { id: "bg_05", name: "背景五" },
    { id: "bg_06", name: "背景六" },
    { id: "bg_07", name: "背景七" },
    { id: "bg_08", name: "背景八" }
  ];

  var CATEGORIES = [
    { id: "vigilante", title: "义警", desc: "选择你的飞行搭档" },
    { id: "obstacle", title: "障碍", desc: "更换飞行途中遇到的障碍" },
    { id: "background", title: "背景", desc: "选择你的夜巡场景" }
  ];

  var S = {
    appName: "夜巡模拟器",
    subtitle: "NIGHT PATROL SIMULATOR",
    heroKicker: "GOTHAM CITY · NIGHT WATCH",
    heroTitle1: "夜巡小游戏，",
    heroTitle2: "开始夜巡吧！",
    heroSubtitle: "选择你的义警，穿越哥谭夜空。",
    readyLabel: "READY, VIGILANTE?",
    startButton: "开始游戏",
    currentCharLabel: "当前义警：",
    changeAction: "更换",
    footer: "GOTHAM IS WATCHING",
    footerHint: "TAP TO FLY",
    star: "✦",
    highScores: "历史最高分",
    recentScores: "最近20次记录",
    skinsTitle: "选择皮肤",
    settingsTitle: "设置",
    backToMainMenu: "返回主菜单",
    backToCategory: "返回分类",
    cancel: "取消",
    gotIt: "知道了",
    confirmUse: "确认使用",
    confirmReplace: "确认替换",
    uploaded: "已上传",
    notUploaded: "未上传",
    unknown: "未知",
    pipeUploadBoth: "需上传端头与柱身",
    tapToStart: "轻点屏幕开始飞行",
    gameFooterHint: "轻点屏幕，让义警向上飞",
    pause: "暂停",
    pausedTitle: "游戏暂停",
    resume: "继续游戏",
    restart: "重新开始",
    gameOverScoreLabel: "本局得分",
    newBest: "新纪录！",
    resultKicker: "PATROL COMPLETE",
    resultFinished: "本次巡逻结束",
    resultNewBestSub: "你刷新了自己的最佳成绩。",
    resultTryAgainSub: "再试一次，向100分进发。",
    retry: "重新挑战",
    recordsKicker: "FLIGHT LOG",
    recordsTitle: "巡逻记录",
    recordsSubtitle: "最近20次挑战成绩",
    recordsEmpty: "这个难度还没有记录，开始第一次挑战吧。",
    categoryKicker: "PERSONALIZE",
    categorySubtitle: "选择想要更换的游戏元素",
    selectedFormat: "已选择：%1$s",
    skinsPickerKicker: "CHOOSE YOUR STYLE",
    skinsPickerTitle: "选择%1$s",
    skinsPickerSubtitle: "点选项目进行预览，确认后才会应用",
    currentPreview: "当前预览",
    customPngNameDefault: "静态自定义角色",
    customGifNameDefault: "动态自定义角色",
    customObstacleName: "自定义障碍",
    customBackgroundName: "自定义背景",
    customPngNicknameLabel: "静态自定义角色昵称（最多8字）",
    customGifNicknameLabel: "动态自定义角色昵称（最多8字）",
    nicknamePlaceholder: "先填写昵称，也可以稍后修改",
    uploadStaticTitle: "上传静态自定义角色",
    uploadStaticSub: "256×256 · PNG / JPG（自动适配）",
    uploadGifTitle: "上传动态自定义角色",
    uploadGifSub: "256×256 · GIF · 最大5 MB · 循环播放",
    uploadCapTitle: "上传障碍端头",
    uploadCapSub: "128×256 · PNG / JPG · %1$s",
    uploadBodyTitle: "上传障碍柱身",
    uploadBodySub: "128×128 · PNG / JPG · %1$s",
    uploadBackgroundTitle: "上传自定义背景",
    uploadBackgroundSub: "PNG / JPG · 自动裁切为 9:8\n导出宽度 1080～1620 px",
    backgroundPreviewLabel: "自定义背景 · 预览",
    attributionArt: "小红书/画加：零度制作",
    attributionDev: "游戏制作：GPT（AI 仅协助制作代码，美术资源人画的，音效免费的）",
    settingsKicker: "PREFERENCES",
    settingsSubtitle: "调整背景音乐与各类游戏音效",
    settingsDifficultySection: "游戏难度",
    settingsAudioSection: "声音",
    bgmToggle: "背景音乐",
    bgmVolume: "背景音乐音量",
    sfxToggle: "其他游戏音效（按钮、结束）",
    sfxVolume: "游戏音效音量",
    masterVolume: "总音量",
    vibrationToggle: "死亡震动",
    switchOn: "开启",
    switchOff: "关闭",
    upload: "上传",
    bgmStatusDefault: "当前使用游戏默认音乐",
    bgmSpecHint: "MP3 / WAV / OGG · 10 秒～5 分钟",
    restoreDefaultBgm: "恢复默认音乐",
    jumpSfxTitle: "跳跃音效（全局）",
    jumpSfxDefault: "当前使用默认跳跃音效",
    crashSfxTitle: "撞墙音效（全局）",
    crashSfxDefault: "当前使用默认撞墙音效",
    sfxSpecHint: "MP3 / WAV / OGG · 0.1～3 秒；替换后对所有角色生效",
    restoreDefaultJumpSfx: "恢复默认跳跃音效",
    restoreDefaultCrashSfx: "恢复默认撞墙音效",
    assetSourceTitle: "导入图片素材",
    assetSourceSub: "任选一张图片，导入后会自动适配素材尺寸",
    sourceGallery: "相册",
    sourceGallerySub: "从手机照片中选择，无需授权",
    sourceFiles: "文件管理器",
    sourceFilesSub: "浏览下载、网盘等任意目录下的图片",
    validationFailedTitle: "素材校验未通过",
    audioValidationFailedTitle: "音频校验未通过",
    audioConfirmTitleDefault: "确认更换音频",
    audioConfirmHint: "确认后将立即切换并保存。",
    audioExistingKept: "原有音频设置保持不变。",
    existingAssetsKept: "您之前已保存的自定义素材不会被清除。",
    suggestAdjust: "调整建议：%1$s",
    detectedSize: "检测到实际尺寸：%1$d × %2$d px（比例 %3$s）",
    actualSizeAndRatio: "实际尺寸：%1$d × %2$d px  |  比例：%3$s",
    confirmAudioBgm: "确认更换背景音乐",
    confirmAudioJump: "确认更换跳跃音效",
    confirmAudioCrash: "确认更换撞墙音效",
    confirmImagePrefix: "预览并确认替换 · %1$s",
    slotCharacterPng: "自定义静态角色 (PNG)",
    slotCharacterGif: "自定义动态角色 (GIF)",
    slotPipeCap: "自定义障碍端头 (PNG)",
    slotPipeBody: "自定义障碍柱身 (PNG)",
    slotBackground: "自定义背景图片 (PNG)",
    slotBgm: "自定义背景音乐",
    audioStatusCurrent: "当前：%1$s",
    leaderboard: "排行榜",
    leaderboardKicker: "GOTHAM RANKING",
    leaderboardTitle: "夜巡排行榜",
    leaderboardSubtitle: "与小红书玩家比拼四种难度的成绩",
    leaderboardMyTitle: "我的排名",
    leaderboardMyRank: "第 %1$s 名",
    leaderboardMyScore: "最好成绩 %1$s 分",
    leaderboardEmpty: "这个难度还没有玩家上榜，来拿下第一名吧。",
    leaderboardLoading: "正在加载榜单…",
    leaderboardRetry: "重新加载",
    leaderboardUnavailable: "当前客户端暂不支持排行榜（需要小红书 9.51+）。",
    leaderboardNoAuth: "排行榜能力未开启，本地成绩仍会正常保存。",
    leaderboardFailed: "榜单暂时加载失败，请稍后再试。",
    leaderboardNotReady: "榜单正在生成，请稍候再试。",
    leaderboardUnknownUser: "夜巡玩家",
    leaderboardScoreUnit: "%1$s 分",
    leaderboardSubmitFailed: "成绩暂未同步到排行榜，本地记录已保存。",
    viewLeaderboard: "查看排行榜 ›"
  };

  function defaultState() {
    var scores = {};
    for (var i = 0; i < DIFFICULTIES.length; i++) {
      scores[DIFFICULTIES[i].id] = { highScore: 0, recentRecords: [] };
    }
    return {
      selectedDifficulty: "normal",
      selectedCharacterId: "bird_01",
      selectedObstacleId: "pipe_01",
      selectedBackgroundId: "bg_01",
      customPngName: "",
      customPngPath: null,
      customGifName: "",
      customGifPath: null,
      customPipeCapPath: null,
      customPipeBodyPath: null,
      customBgPath: null,
      customBgmPath: null,
      customBgmFileName: null,
      customJumpSfxPath: null,
      customJumpSfxName: null,
      customCrashSfxPath: null,
      customCrashSfxName: null,
      bgmEnabled: true,
      bgmVolume: 0.70,
      sfxEnabled: true,
      sfxVolume: 0.80,
      masterVolume: 0.85,
      vibrationEnabled: true,
      scoresByDifficulty: scores,
      creatorFeaturesUnlocked: false,
      unlockVersion: 0,
      unlockedAt: null
    };
  }

  function mergeState(saved) {
    var base = defaultState();
    if (!saved || typeof saved !== "object") return base;
    var keys = Object.keys(base);
    for (var i = 0; i < keys.length; i++) {
      var k = keys[i];
      if (saved[k] !== undefined && saved[k] !== null) {
        base[k] = saved[k];
      }
    }
    if (saved.scoresByDifficulty && typeof saved.scoresByDifficulty === "object") {
      for (var d = 0; d < DIFFICULTIES.length; d++) {
        var id = DIFFICULTIES[d].id;
        var incoming = saved.scoresByDifficulty[id];
        if (incoming && typeof incoming === "object") {
          base.scoresByDifficulty[id] = {
            highScore: typeof incoming.highScore === "number" ? incoming.highScore : 0,
            recentRecords: Array.isArray(incoming.recentRecords) ? incoming.recentRecords.slice(0, 20) : []
          };
        }
      }
    }
    return base;
  }

  function difficultyById(id) {
    for (var i = 0; i < DIFFICULTIES.length; i++) {
      if (DIFFICULTIES[i].id === id) return DIFFICULTIES[i];
    }
    return DIFFICULTIES[1];
  }

  function formatDate(date) {
    var d = date || new Date();
    var mm = ("0" + (d.getMonth() + 1)).slice(-2);
    var dd = ("0" + d.getDate()).slice(-2);
    var hh = ("0" + d.getHours()).slice(-2);
    var mi = ("0" + d.getMinutes()).slice(-2);
    return mm + "-" + dd + " " + hh + ":" + mi;
  }

  function recordScore(state, score) {
    var id = state.selectedDifficulty;
    var bucket = state.scoresByDifficulty[id] || { highScore: 0, recentRecords: [] };
    var isNewRecord = score > bucket.highScore;
    if (isNewRecord) bucket.highScore = score;
    bucket.recentRecords = [{ score: score, date: formatDate(new Date()) }]
      .concat(bucket.recentRecords || []).slice(0, 20);
    state.scoresByDifficulty[id] = bucket;
    return isNewRecord;
  }

  function activeCharacterName(state) {
    if (state.selectedCharacterId === "custom_png") {
      return (state.customPngName || "").trim() || S.customPngNameDefault;
    }
    if (state.selectedCharacterId === "custom_gif") {
      return (state.customGifName || "").trim() || S.customGifNameDefault;
    }
    for (var i = 0; i < CHARACTERS.length; i++) {
      if (CHARACTERS[i].id === state.selectedCharacterId) return CHARACTERS[i].name;
    }
    return CHARACTERS[0].name;
  }

  function activeObstacleName(state) {
    if (state.selectedObstacleId === "custom_pipe") return S.customObstacleName;
    for (var i = 0; i < OBSTACLES.length; i++) {
      if (OBSTACLES[i].id === state.selectedObstacleId) return OBSTACLES[i].name;
    }
    return OBSTACLES[0].name;
  }

  function activeBackgroundName(state) {
    if (state.selectedBackgroundId === "custom_bg") return S.customBackgroundName;
    for (var i = 0; i < BACKGROUNDS.length; i++) {
      if (BACKGROUNDS[i].id === state.selectedBackgroundId) return BACKGROUNDS[i].name;
    }
    return BACKGROUNDS[0].name;
  }

  function activeCategoryName(state, categoryId) {
    if (categoryId === "vigilante") return activeCharacterName(state);
    if (categoryId === "obstacle") return activeObstacleName(state);
    return activeBackgroundName(state);
  }

  window.NPModels = {
    DIFFICULTIES: DIFFICULTIES,
    CHARACTERS: CHARACTERS,
    OBSTACLES: OBSTACLES,
    BACKGROUNDS: BACKGROUNDS,
    CATEGORIES: CATEGORIES,
    S: S,
    defaultState: defaultState,
    mergeState: mergeState,
    difficultyById: difficultyById,
    recordScore: recordScore,
    activeCharacterName: activeCharacterName,
    activeObstacleName: activeObstacleName,
    activeBackgroundName: activeBackgroundName,
    activeCategoryName: activeCategoryName
  };
}());
