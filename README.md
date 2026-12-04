<p align="center">
  <img src="docs/branding/aust-logo.svg" width="96" alt="安理课表图标">
</p>

<h1 align="center">安理课表 · AUST Timetable</h1>
<p align="center">面向安徽理工大学学生的纯客户端直连校园工具 · Android 手机 & 平板双端自适应</p>
<p align="center">Android 8.0+ · Kotlin · Jetpack Compose · Room · CameraX + ML Kit · MIT</p>
<p align="center">
  <a href="https://github.com/c55108504-1248/aust-timetable-android/releases/latest"><img src="https://img.shields.io/github/v/release/c55108504-1248/aust-timetable-android?label=%E6%9C%80%E6%96%B0%E7%89%88%E6%9C%AC&color=blue" alt="Latest Release"></a>
  <a href="https://github.com/c55108504-1248/aust-timetable-android/releases"><img src="https://img.shields.io/endpoint?url=https://raw.githubusercontent.com/c55108504-1248/aust-timetable-android/badges/downloads.json&label=APK%E6%80%BB%E4%B8%8B%E8%BD%BD%E9%87%8F&color=brightgreen" alt="GitHub Downloads"></a>
  <a href="https://github.com/c55108504-1248/aust-timetable-android/stargazers"><img src="https://img.shields.io/github/stars/c55108504-1248/aust-timetable-android?label=Stars&color=yellow" alt="GitHub Stars"></a>
</p>

> 个人开源项目，非安徽理工大学官方应用。首次使用需要有效的安徽理工大学教务账号；所有凭据仅通过 Android Keystore 硬件级加密保存于本机，直接连接学校系统，无任何第三方中转服务器。

> **双端项目仓库**：
> - **Android 手机与平板双端版（本仓库）**：Kotlin + Jetpack Compose，兼容 Android 手机、安卓平板及鸿蒙卓易通
> - **HarmonyOS NEXT 纯血鸿蒙原生版**：[c55108504-1248/aust-timetable-harmonyos](https://github.com/c55108504-1248/aust-timetable-harmonyos)

## 核心功能

- **08:00—22:00 全天时间轴周视图**：
  - 手机/平板竖屏一屏铺满免滚动；常规周紧凑展示 `08:00—21:00`，存在晚于 `21:00` 的课程时自动延展至 `22:00`；横屏与分屏小窗自动启用平滑垂直滚动，彻底防裁切晚课。
  - 当日左侧红圆点 + 红色实时时间指针（每 30 秒自动刷新）。
  - 支持「Material 3 Expressive / Material 3 现代 / 经典原版」三套界面风格切换、8 套 M3 预设色板 + Material You 动态取色、课表 4 档字号调节与 12 色单门课程自定义换色；支持时间重叠课程同步与自定义建课（同日重叠课程自动左右并排显示、互不遮挡）、单次调课/删课、多周批量加课、历史学期只读归档与 JSON 备份互通（兼容 `shike-timetable` v1 格式）。
- **成绩查询**：总/学期 GPA 与已修学分看板、按学期筛选、点击单科展开期末总评成绩。
- **空教室查询**：整页可折叠筛选头 + 吸顶摘要栏、分段日期快速切换、校区/教学楼筛选、按节次一键筛空闲教室、关键词搜索与 6 套高对比互补色占用矩阵。
- **考试安排**：考场地点、考试时间与自动天数倒计时（支持今天/临近/常规/已结束分级视觉提示）。
- **第二课堂（`win.9xueqi.com`）+ 原生长焦扫码**：
  - 内置保活 Web 容器，切换标签不掉登录态；平板端自动适屏居中并支持「宽屏 / 适屏」一键切换。
  - 原生桥接 CameraX + ML Kit 扫码引擎，支持 **`1x / 2x / 5x` 变焦档位按钮**、双指捏合无级变焦、手电筒与相册识图（仅优化相机扫码识别体验，不含任何代签、虚拟定位或绕过校验功能）。
- **手机 & 平板双端自适应**：
  - 手机竖屏（`< 600dp`）：默认 Material 3 Expressive 实时磨砂悬浮胶囊底栏 + 同基线高对比 FAB + Gemini 风格多色 AGSL 边缘流光（原生 Android 12+/13+ 开箱默认开启，设置内可一键关闭；低版本与鸿蒙卓易通自动降级为纯实色安全胶囊）。
  - 安卓平板 / 折叠屏展开（`>= 600dp`）：左侧 `NavigationRail` 侧边导航栏，成绩 / 空教室 / 考试页自动双列卡片排布。
- **免服务器动态更新检测与测试版回退**：
  - 启动静默检测 + 设置页手动「检查更新」，自动轮询国内加速节点与 GitHub Releases，支持同签名无损覆盖升级（保留全部本地课表与登录态）；公测版支持自主选择是否升级以及内置备份与稳定版回退指引。

## 下载安装

### 稳定版（推荐日常使用 / 回退专用 · `v2.0.4`）

- **国内免代理高速直链（稳定版）**：**[点击直接下载稳定版 `aust-timetable-latest.apk`](https://gh-proxy.com/https://github.com/c55108504-1248/aust-timetable-android/releases/latest/download/aust-timetable-latest.apk)**
- **GitHub 稳定发布页**：前往 **[Releases 稳定版页面](https://github.com/c55108504-1248/aust-timetable-android/releases/latest)** 下载 `.apk` 安装包（已验证兼容 Android 手机、安卓平板及华为鸿蒙手机卓易通环境）。

### 公测版（Material 3 Expressive & Google AI 时代融合视觉 · `v2.1.0-beta.5`，可选安装）

> 公测版与稳定版采用**相同正式签名**，可直接覆盖 `v2.0.x` 与旧测试版无损升级（保留全部课表、调课与登录态），**非强制安装**。安装后如需还原旧版外观，可直接在「设置 → 界面风格」一键切换「Material 3 现代」或「经典原版」；如需彻底回退至 `v2.0.4` 稳定版安装包，请在设置中先导出课表 JSON 备份，卸载公测版后安装上方 `v2.0.4` 稳定版并恢复备份即可无损回退。

- **国内免代理高速直链（公测版）**：**[点击下载公测版 `aust-timetable-v2.1.0-beta.5.apk`](https://gh-proxy.com/https://github.com/c55108504-1248/aust-timetable-android/releases/download/v2.1.0-beta.5/aust-timetable-v2.1.0-beta.5.apk)**
- **GitHub 公测发布页**：前往 **[v2.1.0-beta.5 Pre-release 页面](https://github.com/c55108504-1248/aust-timetable-android/releases/tag/v2.1.0-beta.5)** 查看完整更新日志与校验和。

## 本地构建

环境要求：**JDK 25（或兼容 JDK 17+，JVM 目标 17）**、**Android SDK Platform 37**、**Build-Tools 36.0.0**。

```powershell
# 配置 JAVA_HOME 与 ANDROID_HOME 后执行：
.\gradlew.bat --no-daemon :app:testDebugUnitTest :app:assembleDebug :app:lintDebug
```

更多签名与构建说明见 [docs/BUILDING.md](docs/BUILDING.md)。

## 免责与合规声明

- **非官方声明**：本项目为个人学习与技术交流开源作品，**非安徽理工大学官方应用**，与学校及教务/第二课堂系统供应商无任何隶属或授权关系。
- **数据与隐私**：应用为纯客户端直连架构，无任何第三方中转或统计服务器，不收集、不上传用户学号、密码或教务数据；凭据仅经设备系统硬件级安全模块（Android Keystore）加密保存在本机。
- **合理使用边界**：本工具仅限学生本人凭自有合法账号查询个人教务信息及优化日常扫码体验，**不含任何验证码破解、越权访问、自动抢课、虚拟定位或代签外挂功能**；请勿用于高频恶意请求、二次打包植入后端或任何商业用途。
- **准确性免责**：教务课程、成绩及考场座位等重要安排请务必以学校官方教务系统通知为准，开发者不对因学校接口调整、网络波动或展示误差导致的误课、误考等后果承担责任。
- **权益与下架响应**：涉及校名及校徽等标识的相关权益均归安徽理工大学所有。如学校或相关权利方认为本项目存在不当，请通过 GitHub Issue 联系，作者将在确认后第一时间移除相关内容或下架归档。

## 致谢与许可证

本项目基于 MIT 开源项目 [klonoa629/shike](https://github.com/klonoa629/shike) 二次开发扩展，沿用 [MIT License](LICENSE)。
