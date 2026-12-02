# NetLinkSwitch

给小米 MIX Fold 4（澎湃 OS / Android 14 或 15）用的半自动网络切换。悬浮按钮显示**当前真正在用的链路**（Wi-Fi、SIM1、SIM2 或无网络）。点一下，在两个目标之间切换，并打开对应的系统页面：

1. Wi-Fi 开，没有 Wi-Fi 时移动数据走 SIM1。
2. Wi-Fi 关，移动数据走 SIM2。

普通应用改不了这两件事，所以最后一下始终是你自己点。不需要 root，不需要开发者选项，不需要无线调试，也不使用 Shizuku。

界面语言跟系统（简体中文和英文），颜色跟系统（Material 3 动态配色）。内屏和外屏各自记住悬浮按钮的位置；屏幕尺寸变化时会把按钮拉回可见区域。没有记住过的尺寸，会按上次的相对位置摆放，并尽量躲开折叠铰链。

## 它做不到什么

| 想做的事 | 为什么做不到 |
| --- | --- |
| 直接开关 Wi-Fi | Android 10 起，普通应用不能再静默改 Wi-Fi。 |
| 直接改默认上网卡 | 需要 `MODIFY_PHONE_STATE`。系统不会把这项授给普通应用。 |
| 保证点一下就完成 | 系统页面里还要再点。上网卡和 Wi-Fi 往往不在同一页。 |
| 读到「后台弹出界面」开没开 | 澎湃 OS 没有公开查询接口。小米文档写明这项默认拒绝。 |

按钮上的字是**默认网络**，不是无线开关本身。Wi-Fi 开着但没有成为默认网络时，这里会显示正在用的那张卡。

## 点按次数

下面是按公开接口推出来的步数，不是 MIX Fold 4 上数过的结果。面板如果已经被系统拿掉，Wi-Fi 那一步会落到完整设置页，通常再多 0 到 1 次。双卡页里「上网卡」的层数也随澎湃 OS 版本变化。

| 方向 | 你在本应用里 | 你在系统里 | 合计（面板还在时） | 前提 |
| --- | --- | --- | --- | --- |
| 已经在用 Wi-Fi，上网卡已是 SIM2，只要关掉 Wi-Fi | 点悬浮按钮 1 次 | 面板里关 Wi-Fi 1 次 | 约 2 次 | 互联网面板能打开。长按可以不做。 |
| 已经在用 SIM1，只要打开 Wi-Fi | 点悬浮按钮 1 次 | 面板里开 Wi-Fi 1 次 | 约 2 次 | 同上。上网卡已经是卡槽 1。 |
| Wi-Fi 开着，但要改成「Wi-Fi 关 + SIM2」，上网卡还不是 SIM2 | 点 1 次打开 Wi-Fi 相关页，长按 1 次打开双卡页 | 关 Wi-Fi 1 次；双卡页里点上网卡再点 SIM2，通常 2 次 | 约 5 次 | 两页都能打开。双卡页的实际层数未验证。 |
| 正在用 SIM2，要改成「Wi-Fi 开，SIM1 备用」，上网卡还不是 SIM1 | 点 1 次，长按 1 次 | 开 Wi-Fi 1 次；再把上网卡改成 SIM1，通常 2 次 | 约 5 次 | 同上。 |
| 只差上网卡（Wi-Fi 这一步已经符合） | 点 1 次就会直接打开上网卡页 | 选上网卡，通常 2 次 | 约 3 次 | 顺序里至少有一个双卡页能打开。 |
| 快捷设置磁贴 | 下拉状态栏 1 次，点磁贴 1 次 | 与悬浮按钮打开页面之后相同 | 比悬浮按钮多一次下拉 | 磁贴已加到控制中心。不依赖「后台弹出界面」。 |
| 通知里的「切换」 | 下拉通知，点「切换」 | 同上 | 比悬浮按钮多一次下拉 | 悬浮按钮被系统拦住时用这条。 |

只差一步时，应用会按当前链路跳过已经符合的那一半。两样都要改时，点按打开你排在最前面、本机又能解析的那一项（默认是互联网面板），长按打开同一目标的上网卡页。

## 跳转在 HyperOS 上的情况

**没有一条是在 MIX Fold 4 或澎湃 OS 上由本仓库实测过的。** 「Android 有这个接口」不等于「你的手机上打得开，而且就是那一页」。请用应用里的「逐项测试」自己确认，再把步数最少的排到上面。

| 跳转 | 打算打开什么 | 资料来源 | 本仓库是否在 HyperOS 上验证 |
| --- | --- | --- | --- |
| 互联网连通性面板 `Settings.Panel.ACTION_INTERNET_CONNECTIVITY` | Wi-Fi 和移动数据开关 | Android 10 公开接口。Android 14 起废弃。AOSP 设置源码里可能转给 SystemUI，旧面板不一定还在。 | 未验证 |
| Wi-Fi 面板 `Settings.Panel.ACTION_WIFI` | Wi-Fi 开关 | 同上。较新的 AOSP 可能直接打开完整 Wi-Fi 设置。 | 未验证 |
| `Settings.ACTION_WIFI_SETTINGS` | 完整 Wi-Fi 设置 | Android 公开接口 | 未验证 |
| `com.android.phone.settings.MobileNetworkSettings` | 小米双卡 / 移动网络 | MIUI 移动数据快捷方式长期使用这个类名，HyperOS 讨论里仍常见 | 未验证。社区有记载，不是本仓库实测。 |
| `com.android.phone.MobileNetworkSettings` | 另一个移动网络页 | 开源项目 SetPreferredNetwork 把它标成小米 MIUI / HyperOS。类名和上一行不同。 | 未验证 |
| `Settings$SimSettingsActivity` | 原生 SIM 卡页 | AOSP 公开别名。HyperOS 可能已去掉。 | 未验证 |
| `Settings$MobileNetworkListActivity` | 原生移动网络列表 | AOSP | 未验证 |
| `ACTION_MANAGE_ALL_SIM_PROFILES_SETTINGS` | 全部 SIM 配置 | Android 12 公开接口 | 未验证 |
| `ACTION_NETWORK_OPERATOR_SETTINGS` | 运营商选择 | 公开接口。常常不是上网卡页，只作回退。 | 未验证 |
| `ACTION_DATA_ROAMING_SETTINGS` | 数据漫游 | 公开接口。常常不是上网卡页，只作回退。 | 未验证 |
| `ACTION_WIRELESS_SETTINGS` | 无线设置首页 | 公开接口，最后的退路 | 未验证 |

解析不到或打开时抛错的项会自动跳过，试顺序里的下一项。两个目标的顺序可以分开排，也可以单独关掉某一项。

## 在澎湃 OS 上安装

调试 APK 用本地 debug 签名，没有放进仓库，仓库里也没有任何密钥或 keystore。

1. 把 APK 拷到手机。用文件管理打开，不要依赖无线调试。
2. 设置里搜索「安装未知应用」，给文件管理（或你用来打开 APK 的应用）允许安装未知来源。
3. 安装 NetLinkSwitch，包名 `com.icegps.netlinkswitch`。
4. 打开应用，按页面上的按钮处理下面几项。搜索词通常比菜单路径稳，因为澎湃 OS 版本之间名称会变。

| 项目 | 为什么要 | 怎么开 |
| --- | --- | --- |
| 悬浮窗 / 显示在其他应用上层 | 悬浮按钮 | 应用内按钮，或设置里搜「悬浮窗」 |
| 后台弹出界面 | 没有它，点悬浮按钮经常打不开系统页面。小米文档写明默认拒绝。 | 应用信息 → 权限管理 → 其他权限。也可能叫「后台弹出窗口」。应用内会尝试打开小米权限页。 |
| 通知 | 前台服务的常驻通知；通知里的「切换」不依赖后台弹出 | 应用内按钮 |
| 电话 | 只用来区分卡槽，不读号码 | 应用内按钮。可以拒绝，此时蜂窝网络显示成「移动数据」而不是 SIM1 / SIM2。 |
| 自启动 | 重启后把按钮拉回来 | 应用信息里的自启动。拉不回来就打开一次应用。 |
| 省电策略：无限制 | 否则系统会杀掉按钮 | 应用信息 → 省电策略 → 无限制。也可以从「省电与电池」里的应用省电进入。 |

快捷设置是悬浮按钮之外的入口：下拉两次状态栏，编辑磁贴，加入「链路」。磁贴由系统拉起页面，不需要「后台弹出界面」。

折叠屏：内屏和外屏分辨率不同，位置按「显示器 + 宽 × 高」分开记。换屏幕时如果按钮会跑到外面，会夹回安全区（避开状态栏、导航栏和挖孔）。这个尺寸第一次出现时，还会按比例换算，并在 Jetpack WindowManager 报出铰链时把按钮挪开。

## 从源码构建

需要 JDK 17 或更新（这里用的是 21），以及 Android SDK 36。

```bash
export ANDROID_HOME="$HOME/android-sdk"
./gradlew :app:testDebugUnitTest :app:assembleRelease
```

- `minSdk` 29，`compileSdk` / `targetSdk` 36（当前稳定版，Android 16）
- Android Gradle Plugin 9.5.3，Gradle 9.6.0，Kotlin 2.4.21
- Compose BOM 2026.06.01。2026.12 的 Compose 构件要求 compileSdk 37，而 Android 17 仍是预览，所以钉在能对着 API 36 编译的版本。
- 发布包开启 R8 与资源压缩：`app/build/outputs/apk/release/app-release.apk`。签名用本机 `~/.android/debug.keystore`（密码 `android`，别名 `androiddebugkey`），密钥库不进仓库。没有这份文件时，先跑一次 debug 构建，Android Gradle Plugin 会生成它。
- 调试包：`./gradlew :app:assembleDebug`，产物 `app/build/outputs/apk/debug/app-debug.apk`。

单元测试覆盖链路判断、折叠屏上的位置夹紧、以及跳转顺序选择。发布包在模拟器上打开过应用、授予悬浮窗、显示浮动按钮，并打开过快捷设置面板。没有在澎湃 OS 或 MIX Fold 4 上点过。

## 隐私

没有网络权限，没有统计，不上传任何东西。偏好里只存按钮位置、你排好的跳转顺序，以及悬浮按钮是否开着。

## 许可

Apache License 2.0。见 `LICENSE`。
