/* 美术与自定义素材管理：图片解码缓存、格式校验、裁切适配、本地持久保存 */
(function () {
  "use strict";

  var imageCache = {};
  var FS_MIN_VERSION = 9490;

  function resolveLocalImageSrc(path) {
    if (!path || path.indexOf("data:") === 0 || path.indexOf("./assets/") === 0 ||
        path.indexOf("http://") === 0 || path.indexOf("https://") === 0) {
      return Promise.resolve(path);
    }
    var miniTool = window.xhs && window.xhs.miniTool;
    if (!miniTool || typeof miniTool.readFile !== "function" || typeof miniTool.getFileStorageInfo !== "function") {
      return Promise.resolve(path);
    }
    return miniTool.getFileStorageInfo().then(function (info) {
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
        var cleanPath = path.split("?")[0].split("#")[0];
        var ext = cleanPath.split(".").pop().toLowerCase();
        var mime = ext === "gif" ? "image/gif"
          : (ext === "png" ? "image/png" : ((ext === "jpg" || ext === "jpeg") ? "image/jpeg" : "image/webp"));
        return "data:" + mime + ";base64," + parts.join("");
      });
    }).catch(function () {
      return null;
    });
  }

  function loadImage(path) {
    if (!path) return Promise.resolve(null);
    if (imageCache[path]) return imageCache[path];
    var p = new Promise(function (resolve) {
      var img = new Image();
      img.onload = function () { resolve(img); };
      img.onerror = function () {
        var isSandboxPath = path.indexOf("data:") !== 0 && path.indexOf("./assets/") !== 0 &&
          path.indexOf("http://") !== 0 && path.indexOf("https://") !== 0;
        if (isSandboxPath) {
          resolveLocalImageSrc(path).then(function (dataUrl) {
            if (!dataUrl || dataUrl === path) {
              delete imageCache[path];
              resolve(null);
              return;
            }
            var fallbackImg = new Image();
            fallbackImg.onload = function () { resolve(fallbackImg); };
            fallbackImg.onerror = function () {
              delete imageCache[path];
              resolve(null);
            };
            fallbackImg.src = dataUrl;
          });
          return;
        }
        delete imageCache[path];
        resolve(null);
      };
      img.src = path;
    });
    imageCache[path] = p;
    return p;
  }

  function preloadBuiltIns() {
    var M = window.NPModels;
    var paths = ["./assets/bird_01.webp", "./assets/pipe_01_cap.webp", "./assets/pipe_01_body.webp", "./assets/bg_01.webp"];
    var jobs = [];
    for (var i = 1; i <= 8; i++) {
      jobs.push(loadImage("./assets/bird_0" + i + ".webp"));
      jobs.push(loadImage("./assets/bg_0" + i + ".webp"));
    }
    for (var j = 1; j <= 4; j++) {
      jobs.push(loadImage("./assets/pipe_0" + j + "_cap.webp"));
      jobs.push(loadImage("./assets/pipe_0" + j + "_body.webp"));
    }
    return Promise.all(jobs);
  }

  function characterPath(state) {
    var id = state.selectedCharacterId;
    if (id === "custom_png" && state.customPngPath) return state.customPngPath;
    if (id === "custom_gif" && state.customGifPath) return state.customGifPath;
    if (id === "bird_01") return "./assets/bird_01.webp";
    for (var i = 2; i <= 8; i++) {
      if (id === "bird_0" + i) return "./assets/bird_0" + i + ".webp";
    }
    return "./assets/bird_01.webp";
  }

  function pipePaths(state) {
    var id = state.selectedObstacleId;
    if (id === "custom_pipe" && state.customPipeCapPath && state.customPipeBodyPath) {
      return { cap: state.customPipeCapPath, body: state.customPipeBodyPath };
    }
    if (id === "pipe_01") return { cap: "./assets/pipe_01_cap.webp", body: "./assets/pipe_01_body.webp" };
    for (var i = 2; i <= 4; i++) {
      if (id === "pipe_0" + i) {
        return { cap: "./assets/pipe_0" + i + "_cap.webp", body: "./assets/pipe_0" + i + "_body.webp" };
      }
    }
    return { cap: "./assets/pipe_01_cap.webp", body: "./assets/pipe_01_body.webp" };
  }

  function backgroundPath(state) {
    var id = state.selectedBackgroundId;
    if (id === "custom_bg" && state.customBgPath) return state.customBgPath;
    if (id === "bg_01") return "./assets/bg_01.webp";
    for (var i = 2; i <= 8; i++) {
      if (id === "bg_0" + i) return "./assets/bg_0" + i + ".webp";
    }
    return "./assets/bg_01.webp";
  }

  function readFileBytes(file) {
    return new Promise(function (resolve, reject) {
      var reader = new FileReader();
      reader.onload = function () { resolve(new Uint8Array(reader.result)); };
      reader.onerror = function () { reject(new Error("read-failed")); };
      reader.readAsArrayBuffer(file);
    });
  }

  function ascii(bytes, offset, text) {
    if (offset + text.length > bytes.length) return false;
    for (var i = 0; i < text.length; i++) {
      if (bytes[offset + i] !== text.charCodeAt(i)) return false;
    }
    return true;
  }

  function detectImageFormat(bytes) {
    if (!bytes || bytes.length < 12) return "UNKNOWN";
    if (ascii(bytes, 0, "\x89PNG\r\n\x1a\n")) return "PNG";
    if (ascii(bytes, 0, "GIF87a") || ascii(bytes, 0, "GIF89a")) return "GIF";
    if (bytes[0] === 0xFF && bytes[1] === 0xD8) return "JPG";
    if (ascii(bytes, 0, "RIFF") && ascii(bytes, 8, "WEBP")) return "WEBP";
    return "UNKNOWN";
  }

  function bytesToBase64(bytes) {
    var chunk = 0x8000;
    var parts = [];
    for (var i = 0; i < bytes.length; i += chunk) {
      var sub = bytes.subarray(i, i + chunk);
      var s = "";
      for (var j = 0; j < sub.length; j++) s += String.fromCharCode(sub[j]);
      parts.push(s);
    }
    return btoa(parts.join(""));
  }

  function dataUrlFromBytes(bytes, mime) {
    return "data:" + mime + ";base64," + bytesToBase64(bytes);
  }

  function gcd(a, b) {
    while (b) { var t = a % b; a = b; b = t; }
    return a || 1;
  }

  function formatRatio(w, h) {
    if (!w || !h) return "";
    var g = gcd(w, h);
    return (w / g) + ":" + (h / g);
  }

  function decodeImage(bytes) {
    return new Promise(function (resolve) {
      var mime = "image/png";
      var fmt = detectImageFormat(bytes);
      if (fmt === "JPG") mime = "image/jpeg";
      else if (fmt === "GIF") mime = "image/gif";
      else if (fmt === "WEBP") mime = "image/webp";
      var blob = new Blob([bytes], { type: mime });
      var url = URL.createObjectURL(blob);
      var img = new Image();
      img.onload = function () {
        URL.revokeObjectURL(url);
        resolve(img);
      };
      img.onerror = function () {
        URL.revokeObjectURL(url);
        resolve(null);
      };
      img.src = url;
    });
  }

  /* 与 Android ImageNormalizer.toPng 等价：cover + 居中裁切，像素画不抗锯齿放大 */
  function normalizeImage(img, sourceFormat, targetW, targetH, outputMime, quality) {
    var srcW = img.naturalWidth || img.width;
    var srcH = img.naturalHeight || img.height;
    var canvas = document.createElement("canvas");
    canvas.width = targetW;
    canvas.height = targetH;
    var ctx = canvas.getContext("2d");
    ctx.imageSmoothingEnabled = true;
    var scale = Math.max(targetW / srcW, targetH / srcH);
    var drawW = srcW * scale;
    var drawH = srcH * scale;
    var dx = (targetW - drawW) / 2;
    var dy = (targetH - drawH) / 2;
    ctx.drawImage(img, dx, dy, drawW, drawH);
    var mime = outputMime || "image/webp";
    var dataUrl = canvas.toDataURL(mime, quality === undefined ? 0.92 : quality);
    return {
      dataUrl: dataUrl,
      width: targetW,
      height: targetH,
      sourceW: srcW,
      sourceH: srcH,
      sourceFormat: sourceFormat,
      ratio: formatRatio(srcW, srcH)
    };
  }

  function analyzeGif(bytes) {
    if (detectImageFormat(bytes) !== "GIF") {
      return { ok: false, message: "文件格式不符合要求：当前文件不是有效的 GIF 文件。", suggestion: "请上传动态 .gif 文件（不支持 PNG、JPG、WEBP 或视频格式）。" };
    }
    if (bytes.length > 5 * 1024 * 1024) {
      return { ok: false, message: "GIF 文件体积超过 5 MB 建议上限。", suggestion: "请控制动态 GIF 体积在 5 MB 以内后重新上传。" };
    }
    if (bytes.length < 13) {
      return { ok: false, message: "GIF 动画解码失败，无法识别有效帧数据。", suggestion: "请使用标准 GIF89a 动画重新导出后上传。" };
    }
    var w = bytes[6] | (bytes[7] << 8);
    var h = bytes[8] | (bytes[9] << 8);
    var frames = 0;
    var i = 13;
    var packed = bytes[10];
    if (packed & 0x80) i += 3 * (1 << ((packed & 0x07) + 1));
    while (i + 1 < bytes.length) {
      var b = bytes[i];
      if (b === 0x3B) break; // trailer
      if (b === 0x21) { // extension: label + length-prefixed sub-blocks
        i += 2;
        while (i < bytes.length) {
          var subLen = bytes[i++];
          if (subLen === 0) break;
          i += subLen;
        }
        continue;
      }
      if (b === 0x2C) { // image descriptor
        frames++;
        if (i + 10 >= bytes.length) break;
        var localPacked = bytes[i + 9];
        i += 10;
        if (localPacked & 0x80) i += 3 * (1 << ((localPacked & 0x07) + 1));
        i++; // LZW min code size
        while (i < bytes.length) {
          var blockLen = bytes[i++];
          if (blockLen === 0) break;
          i += blockLen;
        }
        continue;
      }
      i++;
    }
    if (w !== 256 || h !== 256) {
      return {
        ok: false,
        message: "GIF 尺寸不符合要求：实际为 " + w + " × " + h + " px（比例 " + formatRatio(w, h) + "），要求必须为 256 × 256 px（1:1）。",
        suggestion: "动画 GIF 不支持自动缩放，请先在 GIF 制作工具中把画布改为 256 × 256 px 再上传。"
      };
    }
    if (frames < 2) {
      return {
        ok: false,
        message: "检测到该 GIF 仅包含 " + Math.max(frames, 1) + " 帧，不是动态 GIF 动画。",
        suggestion: "请上传包含 2 帧及以上动画的动态 GIF 文件；若是静态角色请使用静态 PNG 入口。"
      };
    }
    return { ok: true, width: w, height: h, frames: frames, ratio: "1:1" };
  }

  function sniffAudio(bytes) {
    if (!bytes || bytes.length < 12) return null;
    if (ascii(bytes, 0, "RIFF") && ascii(bytes, 8, "WAVE")) return "WAV";
    if (ascii(bytes, 0, "OggS")) return "OGG";
    if (ascii(bytes, 0, "ID3") || (bytes[0] === 0xFF && (bytes[1] & 0xE0) === 0xE0)) return "MP3";
    if (ascii(bytes, 4, "ftyp")) return "M4A/MP4";
    if (ascii(bytes, 0, "fLaC")) return "FLAC";
    return "UNKNOWN";
  }

  function wavDurationMs(bytes) {
    if (bytes.length < 44) return 0;
    var sampleRate = bytes[24] | (bytes[25] << 8) | (bytes[26] << 16) | (bytes[27] << 24);
    var byteRate = bytes[28] | (bytes[29] << 8) | (bytes[30] << 16) | (bytes[31] << 24);
    if (!sampleRate || !byteRate) return 0;
    return Math.round((bytes.length - 44) / byteRate * 1000);
  }

  function mp3DurationEstimateMs(bytes, bitrateKbps) {
    var rate = (bitrateKbps || 128) * 1000 / 8;
    return rate > 0 ? Math.round(bytes.length / rate * 1000) : 0;
  }

  function validateImageBytes(bytes, slot) {
    var M = window.NPModels;
    var S = M.S;
    var fmt = detectImageFormat(bytes);
    if (!bytes || bytes.length === 0) {
      return Promise.resolve({ ok: false, title: S.validationFailedTitle, message: "所选文件为空文件。", suggestion: "请选择完整的图片文件。" });
    }
    if (fmt === "GIF" && slot !== "CHARACTER_GIF") {
      return Promise.resolve({
        ok: false,
        title: S.validationFailedTitle,
        message: "该素材位不支持动图：所选文件是 GIF。",
        suggestion: "静态素材请使用 PNG 或 JPG；动态角色请上传到「动态自定义角色」。"
      });
    }
    if (slot === "BACKGROUND_PNG" && bytes.length > 10 * 1024 * 1024) {
      return Promise.resolve({
        ok: false,
        title: S.validationFailedTitle,
        message: "文件体积过大（超过 10 MB 建议上限）。",
        suggestion: "请适度压缩 PNG 体积至 10 MB 以内后重新上传。"
      });
    }
    return decodeImage(bytes).then(function (img) {
      if (!img) {
        return {
          ok: false,
          title: S.validationFailedTitle,
          message: "无法解码该图片：格式不受支持或文件已损坏。",
          suggestion: "请改用 PNG 或 JPG 图片；若是 HEIC 等格式，可先在相册中另存为 JPG 再重试。"
        };
      }
      var srcW = img.naturalWidth || img.width;
      var srcH = img.naturalHeight || img.height;
      var ratio = formatRatio(srcW, srcH);
      if (slot === "CHARACTER_GIF") {
        var gif = analyzeGif(bytes);
        if (!gif.ok) return { ok: false, title: S.validationFailedTitle, message: gif.message, suggestion: gif.suggestion };
        return {
          ok: true,
          slot: slot,
          dataUrl: dataUrlFromBytes(bytes, "image/gif"),
          width: gif.width,
          height: gif.height,
          ratio: gif.ratio,
          frames: gif.frames,
          actualSizeAndRatio: S.actualSizeAndRatio.replace("%1$d", gif.width).replace("%2$d", gif.height).replace("%3$s", gif.ratio),
          gifFramesText: "共 " + gif.frames + " 帧动画",
          ext: "gif",
          detectedSize: S.detectedSize.replace("%1$d", srcW).replace("%2$d", srcH).replace("%3$s", ratio)
        };
      }
      var targetW, targetH;
      if (slot === "CHARACTER_PNG") { targetW = 256; targetH = 256; }
      else if (slot === "PIPE_CAP") { targetW = 128; targetH = 256; }
      else if (slot === "PIPE_BODY") { targetW = 128; targetH = 128; }
      else {
        // Background: target width 1080..1620 rounded down to multiple of 9, exact 9:8
        targetW = Math.max(1080, Math.min(1620, srcW));
        targetW = Math.floor(targetW / 9) * 9;
        targetH = Math.round(targetW * 8 / 9);
      }
      var normalized = normalizeImage(img, fmt, targetW, targetH, "image/webp", 0.92);
      var note = S.actualSizeAndRatio.replace("%1$d", srcW).replace("%2$d", srcH).replace("%3$s", ratio);
      var conversion = "";
      if (srcW !== targetW || srcH !== targetH || fmt !== "PNG") {
        conversion = "已自动适配：" + fmt + " " + srcW + "×" + srcH + " → " + targetW + "×" + targetH + " WebP";
      }
      var warning = "";
      if (slot === "BACKGROUND_PNG") {
        var percent = checkHorizontalSeamless(img);
        if (percent > 8) {
          warning = "提示：检测到该背景图左右边缘像素差异较大（约 " + percent + "% 行不连续），滚动循环时可能出现接缝。游戏不会擅自裁切或修改您的原图，如希望完全无缝，建议在绘图工具中处理左右首尾衔接。";
        }
      } else if (fmt === "JPG") {
        warning = "原图没有透明通道，导入后素材会带不透明底色；需要透明背景请改用带 Alpha 的 PNG。";
      }
      return {
        ok: true,
        slot: slot,
        dataUrl: normalized.dataUrl,
        width: targetW,
        height: targetH,
        ratio: formatRatio(targetW, targetH),
        actualSizeAndRatio: note,
        conversionNote: conversion,
        warning: warning,
        ext: "webp",
        detectedSize: S.detectedSize.replace("%1$d", srcW).replace("%2$d", srcH).replace("%3$s", ratio)
      };
    });
  }

  function checkHorizontalSeamless(img) {
    try {
      var w = img.naturalWidth || img.width;
      var h = img.naturalHeight || img.height;
      var canvas = document.createElement("canvas");
      canvas.width = w;
      canvas.height = h;
      var ctx = canvas.getContext("2d");
      ctx.drawImage(img, 0, 0);
      var left = ctx.getImageData(0, 0, 1, h).data;
      var right = ctx.getImageData(w - 1, 0, 1, h).data;
      var step = Math.max(1, Math.floor(h / 240));
      var sampled = 0, diffRows = 0;
      for (var y = 0; y < h; y += step) {
        sampled++;
        var idx = y * 4;
        var diff = (Math.abs(left[idx] - right[idx]) +
          Math.abs(left[idx + 1] - right[idx + 1]) +
          Math.abs(left[idx + 2] - right[idx + 2])) / 3;
        if (diff > 22) diffRows++;
      }
      return sampled ? Math.round(diffRows * 100 / sampled) : 0;
    } catch (e) {
      return 0;
    }
  }

  function validateAudioBytes(bytes, fileName, isSfx) {
    var S = window.NPModels.S;
    var format = sniffAudio(bytes);
    if (!format || format === "UNKNOWN") {
      return {
        ok: false,
        title: S.audioValidationFailedTitle,
        message: "音频格式不受支持（当前文件：" + (fileName || "未知") + "）。",
        suggestion: "仅支持 MP3、WAV、OGG 格式，请转换格式后重试。"
      };
    }
    if (format === "FLAC" || format === "M4A/MP4") {
      return {
        ok: false,
        title: S.audioValidationFailedTitle,
        message: "音频格式不受支持：检测到文件内容实际为 " + format + "（当前文件：" + fileName + "），仅支持 MP3、WAV、OGG。",
        suggestion: "仅支持 MP3、WAV、OGG 格式，请转换格式后重试。"
      };
    }
    var durationMs = 0;
    if (format === "WAV") durationMs = wavDurationMs(bytes);
    else durationMs = mp3DurationEstimateMs(bytes, 128);
    var minMs = isSfx ? 100 : 10000;
    var maxMs = isSfx ? 3000 : 300000;
    if (durationMs <= 0) {
      return {
        ok: false,
        title: S.audioValidationFailedTitle,
        message: "无法解码该音频文件，可能已损坏或不是有效音频。",
        suggestion: "请确认文件可正常播放后再上传。"
      };
    }
    if (durationMs < minMs || durationMs > maxMs) {
      var secText = (durationMs / 1000).toFixed(1).replace(/\.0$/, "");
      return {
        ok: false,
        title: S.audioValidationFailedTitle,
        message: "音频时长不符合要求（当前约 " + secText + " 秒）。",
        suggestion: isSfx
          ? "音效时长必须在 0.1 秒至 3 秒之间。"
          : "背景音乐时长必须在 10 秒至 5 分钟（300 秒）之间。"
      };
    }
    var ext = format.toLowerCase();
    var displayDuration = durationMs >= 10000
      ? Math.floor(durationMs / 60000) + "分" + ("0" + Math.floor(durationMs % 60000 / 1000)).slice(-2) + "秒"
      : (durationMs / 1000).toFixed(1) + " 秒";
    return {
      ok: true,
      format: format,
      ext: ext,
      durationMs: durationMs,
      fileName: fileName,
      dataUrl: dataUrlFromBytes(bytes, ext === "mp3" ? "audio/mpeg" : (ext === "wav" ? "audio/wav" : "audio/ogg")),
      durationText: displayDuration
    };
  }

  /* 持久保存自定义素材：优先容器文件系统(9.49+)，否则小体积图片退回 Storage dataURL */
  function storeAsset(slot, bytes, ext, baseState) {
    var miniTool = window.xhs && window.xhs.miniTool;
    return window.NPStorage.getBuildVersion().then(function (buildVersion) {
      if (miniTool && buildVersion !== null && buildVersion >= FS_MIN_VERSION &&
        typeof miniTool.getLaunchOptions === "function" &&
        typeof miniTool.mkdir === "function" && typeof miniTool.writeFile === "function") {
        return miniTool.getLaunchOptions().then(function (opts) {
          var root = opts && opts.miniToolEnv && opts.miniToolEnv.userDataPath;
          if (!root) throw new Error("no-user-data-path");
          var dir = root + "/custom_assets";
          var name = "custom_" + slot + "." + ext;
          var filePath = dir + "/" + name;
          return miniTool.mkdir({ dirPath: dir, recursive: true }).catch(function () {}).then(function () {
            return miniTool.getFileStorageInfo ? miniTool.getFileStorageInfo() : {};
          }).then(function (info) {
            var b64 = bytesToBase64(bytes);
            var chunkSize = Math.floor(((info && info.writeChunkMaxBytes) || 64 * 1024) / 4) * 4;
            var first = true;
            var chain = Promise.resolve();
            for (var off = 0; off < b64.length; off += chunkSize) {
              (function (part, isFirst) {
                chain = chain.then(function () {
                  return isFirst
                    ? miniTool.writeFile({ filePath: filePath, data: part, encoding: "base64" })
                    : miniTool.appendFile({ filePath: filePath, data: part, encoding: "base64" });
                });
              })(b64.slice(off, off + chunkSize), first);
              first = false;
            }
            return chain.then(function () {
              delete imageCache[filePath];
              return { ok: true, path: filePath, persistent: true };
            });
          });
        }).catch(function () {
          return storeAsDataUrl(slot, bytes, ext, baseState);
        });
      }
      return storeAsDataUrl(slot, bytes, ext, baseState);
    });
  }

  function storeAsDataUrl(slot, bytes, ext, baseState) {
    var mime = ext === "gif" ? "image/gif" : (ext === "mp3" ? "audio/mpeg" :
      (ext === "wav" ? "audio/wav" : (ext === "ogg" ? "audio/ogg" : "image/webp")));
    var url = dataUrlFromBytes(bytes, mime);
    var candidate = {};
    var keys = Object.keys(baseState || {});
    for (var i = 0; i < keys.length; i++) candidate[keys[i]] = baseState[keys[i]];
    candidate["__probe_" + slot] = url;
    var serialized;
    try { serialized = JSON.stringify(candidate); } catch (e) { serialized = ""; }
    if (url.length > 900 * 1024 || serialized.length > 1024 * 1024) {
      return Promise.resolve({
        ok: false,
        message: "当前客户端不支持持久文件存储，且该素材超过本地缓存 1 MB 上限，未能保存。请升级小红书至 9.49 及以上后重试。"
      });
    }
    return Promise.resolve({ ok: true, path: url, persistent: false });
  }

  function deleteAssetFile(path) {
    if (!path || path.indexOf("data:") === 0 || path.indexOf("./assets/") === 0) return Promise.resolve();
    delete imageCache[path];
    var miniTool = window.xhs && window.xhs.miniTool;
    if (!miniTool || typeof miniTool.unlink !== "function") return Promise.resolve();
    return miniTool.unlink({ filePath: path }).catch(function () {});
  }

  window.NPAssets = {
    loadImage: loadImage,
    preloadBuiltIns: preloadBuiltIns,
    characterPath: characterPath,
    pipePaths: pipePaths,
    backgroundPath: backgroundPath,
    readFileBytes: readFileBytes,
    detectImageFormat: detectImageFormat,
    normalizeImage: normalizeImage,
    validateImageBytes: validateImageBytes,
    validateAudioBytes: validateAudioBytes,
    storeAsset: storeAsset,
    deleteAssetFile: deleteAssetFile,
    formatRatio: formatRatio,
    dataUrlFromBytes: dataUrlFromBytes
  };
}());
