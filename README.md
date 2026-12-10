# BlinkBox

一个原生 Android 影视聚合客户端：支持 TVBox 标准配置接口、多源配置管理、点播/直播、搜索聚合、软硬解自动切换、弹幕、JS/JAR 蜘蛛、网页嗅探与 m3u8 去广。

> 本项目不提供、不内置任何音视频内容，所有内容均来自你自行配置的第三方接口。仅供学习与技术交流使用。

## 功能

### 配置与源管理
- **多源配置管理**：点播源 / 直播源分开管理，每个源可单独启用、编辑、删除、新增
- 多源自动合并：所有启用的点播源合并站点、解析、规则与 hosts；直播源合并频道分组，同 key 后者覆盖前者
- 兼容 TVBox 标准 JSON 配置（`sites` / `lives` / `parses` / `flags` / `spider` 等）
- 旧版单仓 `configUrl` 会自动迁移为第一个点播源，升级无感
- 加载失败保留上一份可用配置，支持一键回滚
- **配置线路与维护**：同一仓库地址内含多条线路时可手动切换；支持 Spider 自检与源导入 / 导出
- 首页推荐、分类、详情、搜索、播放全链路走配置接口
- JS 蜘蛛：QuickJS 引擎，内置 `cat.js`、`cheerio`、`crypto-js` 等常用库
- JAR 蜘蛛：运行在独立 `:spider` 进程，带看门狗与超时保护，崩溃不影响主进程；兼容 `Proxy` 代理转发、`Net` 磁盘缓存与断点下载、Dialog 控件（单选 / 多选 / 二维码 / 图片）
- 网页源：WebView 嗅探（拦截 m3u8/mp4 请求）+ 可配置嗅探规则
- 站源健康度记录，连续失败会提示切换片源

### 主题与界面
- **全局主题**：自动 / 浅色 / 深色，主页、分类、搜索、直播、记录、设置等所有页面统一跟随
- 浅色为「云金暖棕」：米棕底 + 暖白卡片 + 深棕文字，深色为同色系暖黑
- 支持自定义壁纸，浅色下自动叠加可读性蒙层，文字不会被壁纸淹没
- 12 套预设强调色 + 自定义色相 / 同色 / 类似色 / 互补色 / 三角色
- 毛玻璃面板、环境动效可调
- 手机 / 平板自适应

### 搜索
- 多源并发搜索，实时显示每个源的扫描进度与命中数
- 聚合视图：不按站点分组，三列海报墙直接展示影片，默认取最佳源
- 分源视图：左侧站点列表、右侧当前站点的影片，点左侧即时切换
- 「精确」开关按归一化标题做完全匹配，过滤同名干扰
- 搜索历史与豆瓣实时热门

### 点播
- 分类浏览，支持接口下发的多维筛选（地区 / 年份 / 类型等），选择后自动重载
- 多线路、多剧集切换，自动连播，片头 / 片尾跳过时长可调并持久化
- 片头 / 片尾按剧记忆，起播自动跳过；支持 JAR / 解析接口返回的 `skips`（片头 / 中段 / 片尾片段）
- 时移 / 回看：带 `{time}` 模板的源按虚拟时间轴拖动，支持一键回到直播
- 播放记录、收藏、续播、搜索历史
- 播放失败自动换源 / 手动换源

### 直播
- M3U、TXT（`分组,#genre#`）两种主流格式，支持 XMLTV 节目单
- 频道收藏、分组浏览、当前/下一节目展示
- 多线路频道（`urls` 数组）在播放页直接切换线路
- 频道级 `ua` / `header`，兼容 M3U 的 `http-user-agent`、`http-referrer`

### 播放器
- Media3 / ExoPlayer，支持 HLS / DASH / RTSP / RTMP、多音轨、倍速、画面比例
- 字幕：内嵌字幕轨道切换，外挂 srt / ass / ssa / vtt / ttml，重载保留播放进度
- DRM：Widevine / PlayReady / ClearKey
- 播放内核可选：自动（默认） / Media3 + FFmpeg / 硬解优先 / 纯硬解 / 纯软解
- 自动模式硬解优先；解码失败先切软解，仍失败再试硬解，最后才换线路
- 切换解码时保留播放进度，并复用已解析的播放地址，不重复请求 JAR / 解析接口，也不会清掉时移状态
- 纯软解使用 `PREFER_SOFTWARE` 选择器，优先 `c2.android.*` / `OMX.google.*`，FFmpeg 扩展兜底
- 手势控制（亮度 / 音量 / 进度）、画中画、后台播放
- OkHttp 数据源，支持自定义 Header 与 `MOBILE_UA` / `PC_UA` 占位符解析

### 弹幕
- 地址来源：JAR 的 `playerContent` 返回 `danmaku`，或配置根级 `danmaku` 模板（支持 `{name}` / `{episode}`）
- 兼容 B 站 JSON、通用 JSON 数组与 B 站 XML 三种格式
- 支持滚动、顶部固定、底部固定与逆向滚动
- 播放设置内可调开关、字号、不透明度、速度，偏好本地持久化
- Canvas 叠加渲染，每帧跟随播放位置，不拦截画面手势

### 去广
- m3u8 净化：本地 HTTP 代理重写播放列表，按规则剔除广告分片，播放器无感知

### 备份与诊断
- 一键导出 / 导入备份：收藏、观看历史与全部设置
- 诊断日志：保留最近 8 条网络与加载记录，支持复制、清空

## 下载安装

前往 [Releases](https://github.com/jiutv/BlinkBox/releases) 下载最新 `BlinkBox-X.Y.Z.apk` 安装即可。

- 最低系统：Android 6.0（API 23）
- 目标系统：Android 15（API 35）
- 编译版本：compileSdk 36

首次启动后进入「设置 → 配置管理」，点右上角 `+` 添加配置源：

- **点播源**：TVBox 标准 JSON 地址，例如 `https://example.com/tvbox/config.json`
- **直播源**：M3U / TXT 频道地址，或包含 `lives` 字段的配置

可以添加多个源并分别开关，保存后自动加载并合并所有已启用的源。

## 配置说明

使用 TVBox 生态通用的 JSON 配置，主要字段：

| 字段 | 说明 |
| --- | --- |
| `sites` | 站点列表，`type` 0/1 为 JSON/XML 接口，`type` 4 为带 `ext` 的接口，`type` 3 为 JAR / JS 蜘蛛 |
| `lives` | 直播源，支持 M3U / TXT 地址或 spider |
| `parses` | 解析器列表 |
| `flags` | 播放器、广告规则等标记 |
| `wallpaper` | 启动背景 |
| `danmaku` | 弹幕地址模板，支持 `{name}` / `{episode}` 占位符 |
| `spider` | JAR 蜘蛛地址 |
| `hosts` / `doh` | 域名映射与 DoH 解析 |
| `ads` / `rules` | m3u8 去广与嗅探规则 |

分类接口返回的 `filters` 会自动渲染为筛选条；筛选值按 TVBox 约定通过 `f`（type 0/1）或 `ext`（type 4）回传。

### 多源合并规则

- 仅加载标记为「启用」且 URL 非空的源，按添加顺序加载
- 点播源：`sites` 按站点 key、`parses` 按名称合并，后加载的覆盖先加载的同 key
- 直播源：`lives` 按分组名合并
- `hosts` / `ads` / `rules` / `doh` / `proxy` 取并集，`headers` 后加载的覆盖先加载的
- 单个源失败只会跳过该源，不影响其他源；全部失败时保留上一份可用配置

## 自行构建

环境要求：JDK 21、Android SDK 36。

```bash
# Debug
./gradlew :app:assembleDebug

# Release（需签名）
KEYSTORE_PATH=/path/to/release.jks \
KEYSTORE_PASSWORD=****** \
KEY_ALIAS=blinkbox \
KEY_PASSWORD=****** \
./gradlew :app:assembleRelease
```

产物位于 `app/build/outputs/apk/`。

签名也可本地放置：`.key/blinkbox-release.jks` 与 `.key/keystore.properties`（已被 `.gitignore` 忽略，切勿提交）。CI 从仓库 Secrets 读取 `KEYSTORE_BASE64`、`KEYSTORE_PASSWORD`、`KEY_ALIAS`、`KEY_PASSWORD`，构建时解码为临时 keystore。

### 单元测试

```bash
./gradlew :kernel:test :app:testDebugUnitTest
```

`:kernel` 是纯 JVM 测试；`:app` 中依赖 `android.net.Uri`/`org.json` 的规则（如 `VideoParseRuler`）由 Robolectric 提供实现，其余仍是普通 JUnit。

## 持续集成

推送到 `main` 后 GitHub Actions（`.github/workflows/release.yml`）会自动：

1. 用 JDK 21 构建签名 Release APK
2. 按三位独立 0–9 进位规则递增版本号并打 tag（`1.0.9 → 1.1.0`，`1.9.9 → 2.0.0`）
3. 创建 GitHub Release 并上传 APK

也可以在 Actions 页面手动 `Run workflow`，通过 `versionName` / `versionCode` 输入框指定版本。

版本号优先级：手动输入 > `gradle.properties` 中可选的 `versionName` / `versionCode` > 按最新 tag 自动递增。本地构建也可用 `-PversionName=... -PversionCode=...` 覆盖。

## 技术栈

- Kotlin + Jetpack Compose + Material3
- Compose Canvas（弹幕渲染）
- Media3 / ExoPlayer（HLS、DASH、RTSP、RTMP）+ Jellyfin FFmpeg 解码扩展
- OkHttp（磁盘缓存 / 断点下载）+ DNS over HTTPS
- QuickJS（JS 蜘蛛）、Jsoup
- NanoHTTPD（本地 m3u8 代理）
- kotlinx.serialization、DataStore
- Coil（图片加载）、Haze（毛玻璃）

## 目录结构

```
app/src/main/java/com/blinkbox/tv/
├── data/      # 配置解析与多源合并、TVBox API、直播、播放地址解析、弹幕、m3u8 净化、备份与诊断
├── model/     # 数据模型（AppSettings / ConfigSource / 媒体条目等）
├── spider/    # JS / JAR 蜘蛛，独立 :spider 进程
└── ui/        # Compose 界面与 ViewModel
    ├── screens/   # 主页、分类、搜索、直播、记录、设置、配置管理、播放页
    ├── components/ # 顶栏、媒体卡片、毛玻璃背景、弹幕渲染层等
    └── theme/     # 全局浅色/深色色板与强调色
```

```
kernel/src/main/kotlin/com/blinkbox/tv/
├── data/   # 可在纯 JVM 上单测的解析/净化/配置逻辑（ConfigParser、M3u8、EpgParser、TvBoxApi 等）
├── ipc/    # :spider 进程通信协议常量
└── model/  # 与 app 共享的数据模型
```

## 已知限制

- 暂未接入 TMDB 元数据，只提供点播与直播
- Python 源（Chaquopy）暂未支持
- 直播回看（catchup）仅解析字段，尚未提供节目单选择入口
- 弹幕地址目前只支持 http(s)，`spider://` 形式尚未接入本地代理
- 播放内核为 Media3 + FFmpeg，未接入 mpv 软解；设置里的「系统 MediaPlayer」目前映射到 Media3 默认内核
- 应用为触摸优先，未针对 Android TV 遥控器做完整的焦点导航适配（TVBox 仅指配置协议兼容）
- 配置暂不支持定时静默刷新

## 免责声明

本项目仅提供播放与管理工具，不存储、不传播任何影视资源。所有内容均来自用户自行添加的第三方接口，开发者不对内容的合法性、准确性与可用性负责。请在国家法律法规允许的范围内使用，因使用本软件产生的一切后果由使用者自行承担。

## 开源协议

本项目基于 [GNU General Public License v3.0](LICENSE) 发布。

部分解析逻辑与思路参考 / 移植自 TVBox 生态的开源项目（同样采用 GPL-3.0），在此致谢。
