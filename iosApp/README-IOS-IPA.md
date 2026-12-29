# iOS 未签名 IPA 构建与侧载指南（无 Mac 适用）

本指南面向仅有 Windows 电脑、希望通过云端 Apple Silicon macOS 构建并在 iPhone（iOS 26.1+ / iOS 27.3）上侧载安装 **NexioSchedule（内置中北大学本科教务校园包 + 快递取件）** 的用户。

---

## 方式一（推荐）：Codemagic 免费 M2 云构建（无需排队）

GitHub Actions 免费 macOS Apple Silicon 算力池高峰期容易排队超时，推荐使用 **Codemagic** 免费版（每月 **500 分钟** `mac_mini_m2` 免费额度，即点即编）：

1. 使用 GitHub 账号登录 [codemagic.io](https://codemagic.io/) → 点击 **Add application** → 选择你的仓库 `liufengzhiqiao/NexioSchedule`（选择 **Other** / `codemagic.yaml`）。
2. 在应用页面点击 **Start new build**，分支选择 `feat/ios-nuc-ipa`，Workflow 选择 **`NexioSchedule NUC iOS Unsigned IPA`**（`ios-unsigned-ipa`）。
   - 如需自定义 Bundle ID 或只打 `lite`/`full` 变体，可在 Codemagic 的 **Environment variables**（或直接改 `codemagic.yaml` 的 `vars`）覆盖 `BUNDLE_ID`、`PACKAGE_VARIANT`（`both`/`full`/`lite`）、`BUILD_CONFIG`（`Release`/`Debug`）。
3. 等待约 10–18 分钟构建完成后，在右侧 **Artifacts** 直接下载：
   - `NexioSchedule-NUC-iOS-full.ipa`（完整版，含课程表 + 快递取件小组件）
   - `NexioSchedule-NUC-iOS-lite.ipa`（精简版，推荐免费 Apple ID）
   - `SHA256SUMS.txt`（SHA-256 校验文件）

---

## 方式二：GitHub Actions 云构建

### 1. 推送代码到 GitHub

1. 在 GitHub 上新建或复用你的仓库（**公开仓库**的 macOS Actions 免费不限时长；**私有仓库**会消耗账户免费额度，macOS runner 按约 10 倍时长折算，建议优先使用公开仓库或控制构建频率）。
2. 在 Windows 本地推送包含 `.github/workflows/ios-ipa.yml` 的分支到 GitHub：
   ```bash
   git push origin master
   ```

---

## 2. 触发 GitHub Actions 构建 `.ipa`

1. 打开 GitHub 仓库 → 顶部 **Actions** → 左侧选择 **iOS Unsigned IPA**。
2. 点击右侧 **Run workflow**，按需填写三个参数：

| 参数 | 默认值 | 说明 |
| --- | --- | --- |
| `bundle_id` | `com.haooz.iosschedule` | 主 App 的 Bundle ID；App Group 自动派生为 `group.<bundle_id>`，小组件扩展自动为 `<bundle_id>.CourseWidget`。使用个人 Apple ID 签名时建议改成自己专属的反向域名（如 `com.yourname.nexioschedule`），避免与他人的 App ID 冲突。 |
| `package_variant` | `both` | `both`：同时生成完整版与精简版；`full`：仅完整版；`lite`：仅精简版。 |
| `configuration` | `Release` | 正式安装选 `Release`；排查问题时可选 `Debug`。 |
| `runner` | `macos-26` | Apple Silicon (`arm64`) 构建机，可选 `macos-26`（Xcode 26.6）、`macos-15`（Xcode 26.3）或 `xcode-27`（Xcode 27）。Kotlin 2.5 仅支持 macOS arm64 宿主，不能使用 Intel Mac runner。 |

3. 等待构建完成（首次冷缓存约 15–25 分钟，后续有 Gradle 缓存会更快）。
4. 进入该次运行详情页底部 **Artifacts**，下载 `NexioSchedule-NUC-iOS-...` 压缩包，解压后得到：
   - `NexioSchedule-NUC-iOS-full.ipa`（完整版）
   - `NexioSchedule-NUC-iOS-lite.ipa`（精简版）
   - `SHA256SUMS.txt`（SHA-256 校验文件）

---

## 3. `full` 与 `lite` 怎么选？

- **`NexioSchedule-NUC-iOS-lite.ipa`（推荐免费 Apple ID 用户）**
  - 移除了 `PlugIns/CourseWidget.appex`（桌面/锁屏小组件与灵动岛实时活动扩展），只占用 **1 个 App ID**。
  - 免费个人 Apple ID 每 7 天最多注册 **10 个 App ID**、同时激活 **3 个应用**（SideStore/AltStore 自身会占 1–2 个）。选 `lite` 最稳，不容易触发 App ID 上限报错，且课程表、中北大学教务导入、本地上课提醒等主功能完全可用。
- **`NexioSchedule-NUC-iOS-full.ipa`（付费开发者账号 / 企业证书 / 剩余 App ID 充足时）**
  - 包含完整 `CourseWidget.appex`（桌面小组件、锁屏小组件、上课灵动岛实时活动），主 App + 小组件共占 **2 个 App ID**（以及 1 个 App Group）。
  - 注意：小组件依赖主 App 与扩展共享同一 App Group（`group.<bundle_id>`）。若使用 SideStore / AltStore 导入并保留扩展，请在弹窗中选择保留/配置 App Group；若签名工具改写了 Bundle ID，可能需在工具设置中同步保持 App Group 一致。

---

## 4. 在 iPhone 上侧载安装

安装任意侧载应用前，首次需在 iPhone 上开启开发者模式并信任证书：
- **设置 → 隐私与安全性 → 开发者模式**（开启并重启）
- 安装后首次打开前：**设置 → 通用 → VPN 与设备管理** → 信任你的 Apple ID / 证书

### 方式 A：SideStore / AltStore（推荐，免费 Apple ID 可手机端续签）
1. 将解压后的 `.ipa`（建议先用 `lite`）通过 AirDrop / iCloud / 微信文件传输助手保存到 iPhone「文件」App。
2. 在 SideStore / AltStore 中切到 **My Apps** → 左上角 **+** → 选择 `.ipa`。
3. 弹窗提示扩展（仅 `full` 版会出现）时：
   - 想用小组件且 App ID 名额充足 → 选择保留扩展（Keep App Extensions）；
   - 想省名额 → 选择移除扩展（Remove App Extensions，效果等同 `lite`）。
4. 每 7 天前在 SideStore / AltStore 里刷新续签即可，应用内课表与教务数据不会丢失。

### 方式 B：爱思助手（Windows 直连签名安装）
1. iPhone 用数据线连接 Windows 电脑并信任设备。
2. 打开爱思助手 → **工具箱 → IPA 签名** → 添加下载好的 `.ipa`（免费 Apple ID 建议选 `lite`）。
3. 使用个人 Apple ID 签名完成后，点击 **安装** 写入手机；随后在 iPhone「VPN 与设备管理」中信任证书。

### 方式 C：轻松签（E-Sign，需已有个人/企业/定制 p12 证书）
1. 将 `.ipa` 导入轻松签。
2. 在「应用」页点击 `.ipa` → **签名**：
   - 如需修改包名，可在签名页与构建时的 `bundle_id` 保持一致；
   - 使用免费或仅支持单 App ID 的证书时，直接选 `lite` 版或勾选移除插件（PlugIns）。
3. 签名完成后点击 **安装**。

---

## 5. 常见问题

- **中北大学校园包需要额外下载吗？**
  不需要。构建时已自动将中北大学本科教务包（`iosApp/campus/preview.json`）打入 App，打开应用即可在校园功能入口中看到并登录智慧门户同步课表、成绩与考试安排。
- **「快递取件」功能与小组件怎么用？**
  - 应用内「校园 → 快递取件」无需登录学校即可使用，支持一键直达菜鸟 / 淘宝 / 拼多多取件身份码及淘宝 / 拼多多待取快递列表，并可复制 `nexioschedule://pickup/<key>` 快捷链接配合 Apple「快捷指令」放到桌面。
  - 安装 `full` 变体后，长按主屏幕添加「Nexio课程表」小组件即可选择 **「快递取件」**（支持小号 3 键身份码与中号 3 身份码 + 2 待取列表快捷入口）；若使用 `lite` 变体，应用内入口与「快捷指令」URL 仍可正常使用。
- **为什么 iOS 版没有学习通/作业模块？**
  iOS 端按当前规划已关闭学习通入口，仅保留课表、教务导入、成绩/考试查询、提醒与小组件能力。
- **GitHub Actions 报 `The job was not acquired by Runner of type hosted` / 排队 15 分钟自动取消怎么办？**
  这是 GitHub 官方免费 macOS Apple Silicon (`arm64`) 算力池高峰期拥堵（与仓库代码无关）。可稍后错峰点击 **Re-run all jobs**，或在 **Run workflow** 时切换 `runner` 参数（`macos-26` / `macos-15` / `xcode-27`）重试。
- **GitHub Actions 报 `iphoneos SDK < 26.1` 怎么办？**
  本项目最低部署目标为 `iOS 26.1`。默认 workflow 使用 `macos-26` runner 并自动挑选 runner 上最高版本的 Xcode；如后续 GitHub runner 镜像调整，可在触发时切换 `runner` 输入或编辑 `.github/workflows/ios-ipa.yml`。
