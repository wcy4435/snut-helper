<div align="center">

# 🎓 陕理工助手 · SNUT Helper

**专为陕西理工大学学生打造的开源原生 Android 课表、校园网、学习通作业与教务助手**

[![Platform](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)](https://github.com/wcy4435/snut-helper/releases)
[![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?logo=kotlin&logoColor=white)](https://developer.android.com/jetpack/compose)
[![Release](https://img.shields.io/badge/Version-v2.4-2563EB)](https://github.com/wcy4435/snut-helper/releases/latest)
[![Built with Antigravity & Gemini](https://img.shields.io/badge/Built%20with-Antigravity%20%26%20Gemini-4285F4?logo=googlegemini&logoColor=white)](https://cyw.skin)
[![License](https://img.shields.io/badge/License-GPL--3.0-111827)](LICENSE)

[🌐 官方网站 cyw.skin](https://cyw.skin) ·
[🚀 国内加速下载 APK](https://dl.cyw.skin/v2.4/SnutHelper-v2.4.apk) ·
[💬 加入 QQ 交流群](https://qm.qq.com/q/sPRggnHjfW) ·
[📦 Gitee 仓库](https://gitee.com/cyw06/snut-helper) ·
[🐙 GitHub Releases](https://github.com/wcy4435/snut-helper/releases/latest)

</div>

---

## ✨ 核心功能

### 📅 课表与校园日常
- **教务系统原生直连**：一键同步陕西理工大学树维教务系统课表，精准解析**课程名、上课教室、任课教师、周次与作息时间**（内置陕理工专属上下课铃声时间表，自动清理乱码，同时保留网页端 SSO 备用登录）。
- **首页「下一节课」专属提示**：只要当天还有课，顶部实时展示今日剩余节数、下节课时间、课程名与上课地点，一眼锁定教室。
- **长按拖拽调课**：支持在课表网格上直接长按拖动课程卡片调整时间，自由选择 **「仅本周生效」** 或 **「以后所有周生效」**，也支持手动添加/编辑/删除课程。
- **独立「工具」底栏**：
  - **顶部 5 格快捷工具栏**：空教室查询（免登录直连教务全量筛选）、宿舍电费查询（仅本机加密只读）、今天吃什么、统一认证密码修改、图书馆文献资源检索。
  - **📶 校园网（SNUT-S）原生图形化管理**：连接校园网即可查看全部在线设备并一键踢下线，支持验证后读取剩余有效期、到期日期与待生效套餐数。
  - **🎓 学籍与毕业倒计时**：自动从教务读取姓名、专业、入学与预计毕业日期，展示毕业倒计时与大学进度条。
- **汉中实时天气**：顶栏集成汉中·汉台区实时天气（温度、阴晴与当日最高/最低温，点击查看详情）。
- **2×2 桌面今日课程小部件**：紧凑 2×2 桌面小组件（支持自由拉伸），不打开 App 也能直接查看今日剩余课表与教室。

### 📝 超星学习通作业助手
- **原生并发加速同步**：支持学习通账号密码登录，多线程并发扫描全部课程作业，秒级拉取待交作业与截止时间。
- **清晰状态区分**：自动区分 **「待完成」**、**「24h 内临期」** 与 **「未开始」**（未开始作业不混入紧急提醒），自动隐藏已过期作业。
- **教务 / 学习通独立刷新与自定义同步频率**：两个平台完全分开刷新，支持在设置页分别调节后台自动同步频率（教务默认每 **2 天**一次，学习通默认每 **4 小时**一次，均可自定义或关闭改为纯手动），温和低频不触发限流。

### 🎓 考试安排与历年成绩
- **考试日程与考场提醒**：同步教务考试安排（时间、地点、座位号），自动在考前 **24 小时** 与 **2 小时** 发送本地通知提醒。
- **分学期成绩与绩点统计**：拉取历年全部课程成绩，按学期智能分组并自动高亮当前学期，实时计算各学期修读课程数、总学分与加权平均绩点（GPA）。

### 🔔 本地提醒与零服务器更新
- **全本地通知提醒**：课前提醒、作业临期提醒、考试提醒均由手机本地调度完成，无需任何第三方推送中转。
- **免梯子版本更新**：App 内置**零服务器检查更新**（优先直连 Gitee，自动回退国内加速镜像与 GitHub），有新版本时可在设置页一键国内加速下载覆盖安装。

---

## 🔒 隐私与安全声明

- **快递取件码**：用户可自愿授权读取短信，在本机识别近 5 天的取件码。短信内容不上传，拒绝授权不影响课表。
- **本地存储与匿名统计**：课表、作业和成绩保存在应用私有数据库。登录信息优先使用加密存储，密钥服务不可用时可能回退到应用私有偏好设置，业务请求仅直连陕西理工大学教务系统、超星学习通官方接口及天气/版本检查接口，**绝不上传任何账号密码或课表成绩**。此外，为统计装机活跃人数与收集问题反馈，应用内置的 `AppStatsService` 会向作者维护的统计接口（`dl.cyw.skin/snut-api`）发送匿名哈希 `SHA-256(本地随机UUID)` 与当前版本号；当你主动提交「意见反馈」时，才会额外发送你填写的反馈内容、可选联系方式及机型/系统版本。
- **完全开源透明**：所有源代码公开在 [GitHub](https://github.com/wcy4435/snut-helper) 与 [Gitee](https://gitee.com/cyw06/snut-helper)，欢迎同学们随时审查代码或提交 PR。

---

## 📥 下载与安装

| 下载通道 | 说明 | 地址 |
| :--- | :--- | :--- |
| **国内加速直连（推荐）** | 校园网 / 流量免梯子直接下载 APK | [点击下载 SnutHelper-v2.4.apk](https://dl.cyw.skin/v2.4/SnutHelper-v2.4.apk) |
| **Gitee 仓库** | 国内高速访问，查看更新与发行版 | [gitee.com/cyw06/snut-helper](https://gitee.com/cyw06/snut-helper/releases) |
| **GitHub Releases** | 官方源码与自动构建发行版 | [github.com/wcy4435/snut-helper/releases](https://github.com/wcy4435/snut-helper/releases) |

### 📱 首次使用建议（通用 Android 设置）
1. **登录同步**：进入「设置」→ 点击对应账号行，输入教务/学习通账号登录并同步。
   > ⚠️ **温馨提示**：请勿短时间内频繁点击刷新（教务系统与学习通均有防刷机制，同步一次后本地会自动缓存，平时直接看即可）。
2. **开启通知与横幅**：在「设置 → 提醒与小部件指引」中点击开启通知权限，建议允许**悬浮（横幅）通知**，防止漏看课前与作业提醒。
3. **开启自启动 / 后台运行**：若希望锁屏或息屏后也能准时收到提醒，可在系统应用信息中允许本应用**自启动**与**后台无限制运行**。
4. **添加桌面小部件**：双指捏合或长按手机桌面空白处 → 选择 **「小部件 / 卡片」** → 搜索 **「陕理工课程助手」** 拖到桌面即可。

---

## 🛠️ 技术栈与本地构建

- **语言与框架**：Kotlin + Jetpack Compose + Material 3
- **本地存储**：Room Database + EncryptedSharedPreferences
- **网络与解析**：OkHttp3 + Jsoup + Kotlin Coroutines
- **后台与小部件**：WorkManager + AlarmManager + AppWidgetProvider
# ⚠️重要风险告知
1. 本项目是学生个人开源学习作品，**没有获得陕西理工大学、超星学习通任何官方授权**。本APP通过模拟网页浏览器方式访问教务与学习通网页接口。
2. 仅供个人学习研究使用，禁止商业使用，禁止大规模推广。大量高频访问教务系统可能触发学校安全策略，导致个人账号受限，使用本工具带来的风险由使用者自行承担。
3. 请不要短时间频繁刷新接口，避免给学校教务服务器造成压力。
4. 本项目仅提供APK源码，不在任何官方应用商店上架。
5. 如果你是学校管理人员，有下架要求，请提Issue，我会配合处理。

### 本地编译步骤
```bash
git clone https://gitee.com/cyw06/snut-helper.git
cd snut-helper
# 使用 Android Studio (JDK 17 / Gradle 9.3.1) 打开，或直接命令行编译：
gradle assembleDebug --no-daemon
```
生成的安装包位于 `app/build/outputs/apk/debug/app-debug.apk`。
推送 `v*` 格式标签（如 `git tag v1.0.0 && git push origin v1.0.0`）时，内置的 [GitHub Actions 工作流](.github/workflows/build-apk.yml) 会自动完成云端打包并发布 Release。

---

## 👨‍💻 作者与贡献者（Contributors）

- **作者**：`wcy4435`（[GitHub/wcy4435](https://github.com/wcy4435) · [Gitee/cyw06](https://gitee.com/cyw06)）
- **AI 协作开发**：**Antigravity**（Google DeepMind AI Coding Assistant — 共同参与架构设计、协议适配、桌面小部件与官网开发）
- **官方网站**：[https://cyw.skin](https://cyw.skin)
- 使用过程中遇到教务解析异常、机型适配问题或有好点子，欢迎在 GitHub / Gitee 提交 Issue 或 Pull Request！如果觉得好用，欢迎点一个 ⭐ Star 支持一下！
