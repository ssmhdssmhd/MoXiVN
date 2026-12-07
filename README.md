# 沫兮 VN（MoXi VN）

沫兮 VN 是一款面向 Android 的代理客户端，基于开源项目 [v2rayNG](https://github.com/2dust/v2rayNG)（GPL-3.0）重构与定制，内核使用 Xray-core。

- 应用名称：**沫兮 VN**
- 包名：`com.moxi.vn`
- 当前版本：**1.0.8**（versionCode 10008）
- 支持系统：Android 7.0+（minSdk 24）
- 源码仓库：https://github.com/ssmhdssmhd/MoXiVN

## 功能

- 代理配置管理：VMess、VLESS、Shadowsocks、Trojan、Hysteria2、WireGuard、TUIC、SOCKS、HTTP 等。
- 订阅管理：新增内置 **云端 1 同步**，一键创建并同步云端节点订阅（数据源 `https://asfn.awafuns.cn/`）。
- 节点测速、批量导入、分组管理、路由与分应用代理。
- 「深空玫瑰金 × 极光」界面：墨紫底色、五色流动极光、星点闪烁、虹彩描边玻璃面板与金属光泽按钮。
- 应用内在线更新：自动测速 GitHub 镜像并选最快线路下载 APK，界面显示下载百分比，调起系统安装，无需跳转浏览器。
- GitHub 节点源支持镜像回退：云端 2/3/4 的 raw 链接被墙时自动改走 gh-proxy 等镜像。
- 内置云端订阅：「云端 1 ~ 云端 4 同步」，云端 2/3/4 分别拉取 GitHub 免费节点项目 ermaozi/get_subscribe、peasoft/NoMoreWalls、mahdibland/ShadowsocksAggregator。
- 启动加速：每次启动自动后台实测所有分组节点的真连接延迟，并按结果排序，直观看到最快节点。
- 备份与恢复、二维码扫描、日志诊断。
- 固定签名构建，支持 GitHub Actions 云端编译。

## 下载

前往 [Releases](https://github.com/ssmhdssmhd/MoXiVN/releases/latest) 下载 APK：

- 大多数现代手机选择 `arm64-v8a`。
- 老旧设备选择 `armeabi-v7a`。
- 模拟器选择 `x86_64` / `x86`，或直接使用 `universal`。

## 云端 1 同步

打开侧边栏 → **订阅设置** → 右上角菜单 → **云端 1 同步**。

应用会自动创建名为 `云端 1` 的订阅并立即从 `https://asfn.awafuns.cn/api/nodes.json` 拉取节点，之后按订阅的自动更新周期同步。

## 构建

推荐使用 GitHub Actions 云端编译：推送 `v*` 标签即可自动构建并发布 APK。

本地构建：

```bash
cd V2rayNG
./gradlew assemblePlaystoreRelease
```

构建前需要：

1. 初始化子模块：`git submodule update --init --recursive`
2. 准备 Android SDK 37.1、Build Tools 37.0.0、NDK 30.0.16248370。
3. 按 `.github/workflows/build.yml` 生成 `libhevtun` 并下载 `libv2ray.aar`。

## 签名

使用仓库内固定签名文件 `V2rayNG/keystore/moxivn.jks`：

| 项目 | 值 |
| --- | --- |
| Alias | `moxivn` |
| 证书 SHA-256 | `85:F2:F6:CC:C9:D9:6E:A5:09:E4:E5:A5:48:C3:62:99:D2:AF:DC:4D:5E:D9:6B:44:06:D5:7D:EB:E2:AF:3E:13` |

可通过环境变量 `MOXI_KEYSTORE_FILE`、`MOXI_KEYSTORE_PASSWORD`、`MOXI_KEY_ALIAS`、`MOXI_KEY_PASSWORD` 覆盖。

> 该密钥仅用于沫兮 VN 个人构建，请勿用于其他应用，避免签名冲突。

## 版本更新日志

### v1.0.8（2026-12-08）

- 修复：点击启动按钮立即启动连接，不再先弹出「更新订阅」进度框；启动就是启动。
- 移除连接前的订阅更新流程（订阅仍可手动同步，或在订阅设置中更新）。
- GitHub 镜像加速与下载百分比进度保留不变。

### v1.0.7（2026-12-08）

- 侧边栏头部改为紧凑横向布局（Logo 92dp + 标题），高度由 180dp 降至 124dp，「关于」等底部菜单不再被系统导航栏遮挡一半。
- 侧边栏滚动区域增加导航栏安全边距，小屏机型滚到底也能完整看到最后一项。
- 侧边栏「推广」入口改为打开本项目 GitHub 仓库：https://github.com/ssmhdssmhd/MoXiVN 。

### v1.0.6（2026-12-08）

- 应用更新支持 GitHub 镜像：检查更新与下载 APK 时自动测试 gh-proxy / ghproxy.net / ghfast.top，选择可连通且响应最快的线路；直连与本地代理两种方式都会尝试。
- 更新下载对话框新增百分比显示（如「正在下载更新… 42%」），进度条更直观。
- 连接前自动刷新节点：点击连接时先按订阅逐个更新，弹窗显示「已完成 / 总数」进度条，可点取消跳过并直接连接。
- 云端 2/3/4 的 GitHub raw 订阅支持镜像回退，国内未连接代理时也能拉取节点。

### v1.0.5（2026-12-08）

- 新增「云端 3 同步」：接入 GitHub 项目 `peasoft/NoMoreWalls`（约 200+ 节点，vless/ss/vmess/trojan）。
- 新增「云端 4 同步」：接入 GitHub 项目 `mahdibland/ShadowsocksAggregator`（约 200 节点，ss/vmess/trojan）。
- 三个 GitHub 云端分组各自独立，可单独创建、更新、删除；启动自动测速会依次覆盖所有分组。

### v1.0.4（2026-12-08）

- 订阅分组设置新增「云端 2 同步」：内置 GitHub 免费节点项目 `ermaozi/get_subscribe`，点击即可创建并拉取节点；再次点击会重新同步。
- 启动自动测速：每次启动 App 后按分组依次实测节点真连接延迟，单个分组测完立即按延迟排序，无需手动等待。
- 云端节点来源与原有「云端 1」互不影响，可单独更新或删除。

### v1.0.3（2026-12-08）

- 全新「深空玫瑰金 × 极光」视觉：墨紫底色、五色极光光斑、星点闪烁与顶部光束。
- 玻璃面板升级为珠宝质感：虹彩渐变描边、顶部高光、彩色辉光投影。
- 连接按钮改为香槟金 → 玫瑰 → 洋红渐变，运行时自带光晕；连接条新增状态宝石指示灯。
- 分组标签选中态改为香槟金渐变胶囊；节点卡片按服务器生成专属宝石色边脊。
- 顶栏与侧边栏标题改为衬线字体 + 渐变字色，侧栏图标按入口分配不同宝石色。
- 默认关闭动态取色，避免系统壁纸色覆盖设计配色（可在设置中重新开启）。

### v1.0.2（2026-12-07）

- 检查更新改为应用内在线更新：自动下载对应 ABI 的 APK，并直接调起系统安装器。
- 下载过程显示进度条，下载期间可取消。
- 安装前校验 APK 包名与版本号，避免安装错误文件。
- 首次安装需在系统设置中授权「安装未知应用」，应用会引导跳转。

### v1.0.1（2026-12-07）

- 整体 UI 升级为液态玻璃（Liquid Glass）风格。
- 新增动态光影背景：柔和渐变光斑缓慢流动，并随明暗主题自动切换配色。
- 顶栏、侧边栏、分组标签、连接状态栏与节点列表改为半透明磨砂玻璃面板，带柔和阴影与边缘高光。
- 设置项改为圆角玻璃卡片，列表使用卡片间距替代分割线，层次更清晰。
- 功能与数据逻辑保持不变。

### v1.0.0（2026-12-07）

- 基于 v2rayNG 重构，品牌更名为「沫兮 VN」，包名调整为 `com.moxi.vn`。
- 更换应用图标（来自 MXLOGO 资源库）。
- 新增固定签名配置与 GitHub Actions 云端编译、自动发布。
- 「关于」与「检查更新」指向本仓库及版本号。
- 订阅设置新增「云端 1 同步」，一键同步云端节点。
- 移除原商业版本会员相关逻辑（本版本本身不含会员体系）。

## 开源协议

本项目基于 [v2rayNG](https://github.com/2dust/v2rayNG) 修改，遵循 **GPL-3.0** 协议，详见 [LICENSE](LICENSE)。

## 致谢

- [v2rayNG](https://github.com/2dust/v2rayNG)
- [Xray-core](https://github.com/XTLS/Xray-core)
- [AndroidLibXrayLite](https://github.com/2dust/AndroidLibXrayLite)
