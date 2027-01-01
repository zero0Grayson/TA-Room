# 小红书 H5 版代码与素材备份

本目录为独立检查用副本；内容来自 `DC-game-main/xiaohongshu/`，原项目没有被改动。

- `src/`：完整离线 H5 代码与素材（index.html、CSS、JS、assets）。
- `README.md`：原小红书版说明。
- `test-harness.html`：本地容器模拟测试台，不是小红书真机环境。

重点排查代码：
- 碰撞与物理：`src/js/simulation.js`
- Canvas、帧循环、绘制：`src/js/game.js`
- 资源路径/解码/缓存：`src/js/assets.js`
- 初始化、页面和游戏 DOM：`src/js/app.js`、`src/js/ui.js`
- 难度参数：`src/js/models.js`

注意：当前预览解锁配置含临时测试码 `test1234`，此副本面向受信任的代码审查对象；不要公开转发。离线 H5 包本身并非安全的密钥存储。
