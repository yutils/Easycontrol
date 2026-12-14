# 隐私政策

易控（EasyControl，以下简称"本应用"）是一个开源、免费的安卓远程投屏与远程控制工具。本政策说明本应用会如何处理你的信息。

**生效日期：2026-12-14**（上一版：2023-12-17）

## 一、总则

- 本应用由 yutils 基于原项目 [mingzhixian/Easycontrol](https://github.com/mingzhixian/Easycontrol) 维护，遵循原项目的开源协议。
- **本应用没有账号体系，不含广告、不含统计分析 SDK，不会把任何数据上传到开发者服务器。**
- 主控端与被控端之间的连接是**局域网内点对点直连**（通过 ADB 协议），投屏画面、音频、触摸、按键、剪切板、文件均只在两端设备之间传输。

## 二、本应用会保存在本机的数据

以下数据仅保存在你自己的设备上，卸载应用即会删除（ADB 密钥除外，需手动清理应用数据）：

| 数据 | 存储位置 | 用途 |
| --- | --- | --- |
| 设备名称、IP 地址/序列号、ADB 端口、服务端口、投屏参数 | 应用私有目录下的本地数据库（SQLite） | 记住你添加的设备和配置 |
| 显示行为、音频声道、语言、重连等设置 | 应用私有目录（SharedPreferences） | 记住你的偏好 |
| ADB 认证密钥对 | 应用私有目录 `files/` | 与被控端建立 ADB 连接时进行身份认证 |

上述数据**不会被上传**，也不会与其他使用者的数据合并。

## 三、申请的权限及用途

| 权限 | 用途 | 是否可拒绝 |
| --- | --- | --- |
| 悬浮窗（SYSTEM_ALERT_WINDOW） | 显示小窗、迷你悬浮栏 | 否（否则无法使用小窗/迷你模式） |
| 网络（INTERNET / ACCESS_NETWORK_STATE） | 通过局域网连接被控端的 ADB 端口 | 否 |
| USB 主机与 USB 权限 | 通过数据线进行有线投屏 | 可（不使用有线连接即可） |
| 前台服务、通知 | 投屏过程中保持连接、显示通知 | 可（关闭后后台可能被系统回收） |
| 读取外部存储（仅 Android 9 及以下） | 发送文件、接收文件到本机 | 可（Android 10 及以上改用系统媒体库，无需该权限） |

## 四、被控端上的操作

为正常投屏，主控端会向被控端推送一个服务端程序（jar），并以 shell 权限运行，用于：

- 采集屏幕画面与音频、注入触摸/按键事件；
- 读取/设置分辨率与 DPI、音量、背光、电源状态；
- 执行你主动触发的操作（如发送文件、接收文件、截图、查看设备状态）。

该服务端**不会联网上报数据**，只监听主控端建立的连接端口，会话结束后进程退出。

## 五、剪切板

"监听剪切板"为可选项（默认开启，可在设备设置中关闭）。开启时，两端设备的剪切板文本会互相同步；关闭后不会读取或发送剪切板内容。剪切板内容只在两端之间传输，不做留存。

## 六、文件传输

- **发送**：由你主动选择本机文件，传输到被控端的 `/sdcard/Download/Easycontrol/` 目录。
- **接收**：由你主动在被控端文件列表中选中文件，保存到本机的 `Download/Easycontrol/` 目录。
- 截图保存到本机相册；录屏（如有）保存到本机相册。以上文件均不会离开你的设备。

## 七、检查更新

应用内"检查更新"会向 `apk.kotlinx.com:9999` 请求版本信息并下载新版本 APK。该请求会像访问任何网站一样，向该服务器暴露你的 IP 地址与请求时间，但不会携带设备标识、设备列表或投屏内容。如不希望产生该请求，可不使用自动检查更新。

## 八、第三方组件

本应用仅使用以下开源/公共组件，均不包含广告或行为跟踪：

- AndroidX / AppCompat（界面）
- AppUpdate（应用内更新检查，见第七条）

## 九、儿童隐私

本应用不面向儿童收集任何信息，也不会有意收集儿童的个人信息。

## 十、政策变更

如本政策发生变更，会在本仓库更新本文件并修改生效日期。

## 十一、联系方式

如有疑问或建议，请在 GitHub 提交 Issue：<https://github.com/yutils/Easycontrol/issues>

---

## English Summary

EasyControl is a free, open-source Android-to-Android screen mirroring and remote control tool. It has **no account system, no ads, and no analytics**. All data (device list, settings, ADB key pair) stays on your own device. Mirroring traffic, audio, input events, clipboard text and files are transferred **only between your two devices over ADB**, never to the developer's servers. The only outbound request is the optional update check to `apk.kotlinx.com:9999`, which discloses only your IP address as any HTTP request does. Clipboard sync is optional and can be disabled in device settings. Contact: <https://github.com/yutils/Easycontrol/issues>
