# 夜巡模拟器 · 小红书小工具版（离线包）

这个目录是 Android 原版游戏的 H5 适配版，只放在 `xiaohongshu` 分支/目录里，不会改动 Android 原版代码和资源。

## 交付物

- 可上传包：`xiaohongshu/night-patrol-minitool.zip`（`index.html` 在 ZIP 根目录，约 1.78 MiB）
- 源码：`xiaohongshu/src/`
- 本地测试台（不打包）：`xiaohongshu/test-harness.html`（模拟小红书容器的 Storage/文件系统/排行榜接口）

## 解锁码怎么填（你自己填）

1. 打开 `xiaohongshu/src/js/creator-unlock.config.js`
2. 把 `CREATOR_UNLOCK_CODE` 换成你自己的解锁码（当前预览包临时设为 `test1234`，正式使用务必替换）
3. 重新打包（`index.html` 必须在 ZIP 根目录，且路径用正斜杠；不要用 `Compress-Archive`，它会写入反斜杠路径被上传接口拒绝）：

```powershell
python -c "import zipfile,os; src=r'xiaohongshu\src'; out=r'xiaohongshu\night-patrol-minitool.zip'; z=zipfile.ZipFile(out,'w',zipfile.ZIP_DEFLATED); [z.write(os.path.join(r,f), os.path.relpath(os.path.join(r,f),src).replace('\\\\','/')) for r,_,fs in os.walk(src) for f in fs]; z.close()"
```

说明：解锁码只在本地比对、去掉首尾空格、大小写不敏感；解锁状态保存在本机容器存储里。代码里没有写死真实解锁码。

## 上传页要勾选的权限/能力（按平台页面）

上传入口：`https://creator.xiaohongshu.com/new/red-app`（第二步“上传并部署代码”）

需要勾选：
- **相册照片与视频**（自定义图片导入会用到）
- **用户头像和昵称**（排行榜展示昵称/头像需要）

高级能力：
- **排行榜**（四个难度分别排行）

官方强提醒（原文）：**开启排行榜将自动勾选「用户头像和昵称」权限，用于在排行榜中展示用户的头像和昵称。**

## 排行榜说明

- 四个难度分别对应榜位：简单=2、普通=3、中等=4、困难=5（榜位 1 是平台默认总榜）。
- 游戏结束后自动提交本次分数；排行榜页可查看榜单和“我的排名”。
- 需要小红书客户端 9.51+、平台开通排行榜能力并勾选「用户头像和昵称」权限；未授权/不支持/加载失败时显示具体原因并降级，**不影响离线游戏和本地存档**。
- 榜单结果本地短缓存（45 秒），榜单未就绪（2002）会短暂重试后提示稍后再试。

## 已知限制（实话）

- 离线解锁码保存在本机：**不能防止代码破解或解锁码转发，也不支持跨设备自动同步**。
- 小红书容器文档明确 `<input type="file">` **仅支持选择图片和视频**（无论 accept 如何设置），因此无法从手机文件或相册导入自定义 BGM / 音效；设置页点击上传只显示说明，不放无效入口，内置音频和音量设置照常可用。
- 图片（含 256×256 GIF）可以走系统图片选择器导入；但当前 H5 画布只绘制 GIF 的首帧，未实现 Android 原版的逐帧循环动画。
- 存储依赖小红书容器 Storage/文件系统 API；本地浏览器直接打开 `src/index.html` 会提示“存储不可用”，这是预期（真机容器内才正常保存）。
- 排行榜昵称由平台填充，本工具不自己采集或存储用户资料。

## 本地测试

- 语法检查：`node --check`（10 个 JS 全通过）
- 官方包检查：`python .opencode/skills/minitool-zip-builder/scripts/audit_artifact.py xiaohongshu/src` 与对 ZIP 检查都通过（43 files, 0 warnings）
- 本地容器模拟：用浏览器打开 `xiaohongshu/test-harness.html`，可测主菜单、开始/碰撞/结算、排行榜页、解锁弹窗（错误码/正确码大小写+空格/持久化）、自定义图片导入确认、设置页音频限制说明

## Android 原版

Android 原版代码/资源未改动；本次改动都在 `xiaohongshu/` 和 `.opencode/`。
