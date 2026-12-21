# SUD GI White Android 接入示例

## 首次运行

使用 JDK 21、Android SDK 37 和工程自带的 Gradle Wrapper。在示例工程根目录运行以下命令，或在 Android Studio 中直接运行 `app`。

```bash
./gradlew :app:assembleDebug :app:lintDebug
adb -s "$ANDROID_SERIAL" install -r app/build/outputs/apk/debug/app-debug.apk
```

1. 从桌面打开 SUD GI White Demo。默认选择账号 A，首次展示示例游戏时提交预加载。也可以输入逗号分隔的游戏 ID，分别试用列表和字符串预加载。
2. 选择独立游戏页或宿主 View，点击示例游戏或输入链接启动。预加载只准备资源，不要求授权，不会打开游戏。提交预加载不代表下载完成。
3. 开启游戏监控后重新启动游戏。页面和 Logcat 的 `SUDWhiteDemo` 标签显示本次启动序号、阶段、首帧耗时及错误码。性能监控另行开启，可查看分段帧率和进程内存。关闭游戏后可调整配置。
4. 选择账号 B 会使原会话失效，下次启动使用 B 的授权。退出后启动游戏会取消授权，重新选择账号即可重试。

Debug 和 Release 均连接正式环境。White 应用凭据已随 AAR 配置，无需填写私有配置或手工复制授权码。运行游戏前，需要服务端已开通示例取码、登录和目标游戏权限。

## SDK 依赖

本示例固定使用纯游戏动态版。Debug 和 Release 共用 `app/libs/sud-gi-white-game-only-release.aar`。其中已合并 White、动态 SUDGI、Core、Report、支付核心和 SUDAD 广告组件，无需另外引入这些 SDK。动态 Core 首次使用时需要下载运行库。

请保留配套的 `app/build.gradle.kts` 和第三方依赖。若使用旧版单包入口导出的 `sud-gi-white.aar`，请沿用其配套的依赖声明。

## 替换演示授权

- `SUDWhiteDemoApplication` 装配示例，`SUDGIWhiteDemoHost` 使用公开的 `initialize` 重载、宿主回调、`route` 和 `prefetchGame`。链接渠道为 `whitedemo`，与授权应用 ID 分开配置。
- `SUDGIWhiteDemoAuth` 仅用于演示。宿主使用本次安装生成的 A/B 模拟身份，向正式环境的 `POST /account/v1/code` 发送 `Authorization: Bearer <演示身份>` 和字符串 `client_id`。示例沿用 SDK 默认值 `1911130`。成功后只把有效的 `data.code` 交给 `SUDGIWhiteLoginResult.onSuccess`，由白标 SDK 执行登录。
- 正式接入请用自己的宿主授权流程替换演示取码，并在账号切换或退出时调用 `observeAccountChanges` 注册的通知。每次授权只回调一次，取消和失败分别调用 `onCancel`、`onFailure`。不要把授权码、令牌或密钥放入链接、日志和页面存档。
- 取码阶段出现 HTTP 404 时，请确认正式环境已开通演示取码服务，恢复后点击游戏重试。登录、取签与游戏运行还要求演示账号可玩且游戏已开通。示例保留 SDK 默认实名检查，纯游戏包不提供补实名页面。

## 可选的外部链接接入

示例默认从桌面进入。要接收外部启动，请将 `SUDWhiteDemoApplication.ACCEPT_EXTERNAL_LINKS` 设为 `true`，并在 `app/src/main/AndroidManifest.xml` 的 `SUDWhiteDemoActivity` 上设置 `android:launchMode="singleTop"` 和 `android:exported="true"`。保留原有桌面入口，向该 Activity 添加以下两个独立过滤器。

```xml
<intent-filter>
    <action android:name="android.intent.action.VIEW" />
    <category android:name="android.intent.category.DEFAULT" />
    <category android:name="android.intent.category.BROWSABLE" />
    <data
        android:scheme="whitedemo"
        android:host="white"
        android:pathPrefix="/" />
</intent-filter>
<intent-filter android:autoVerify="true">
    <action android:name="android.intent.action.VIEW" />
    <category android:name="android.intent.category.DEFAULT" />
    <category android:name="android.intent.category.BROWSABLE" />
    <data
        android:scheme="https"
        android:host="app.sud.link"
        android:pathPrefix="/whitedemo/white/" />
</intent-filter>
```

`onCreate` 处理冷启动，`onNewIntent` 接收新的链接。示例等初始化完成且页面恢复到前台后分发，同一次投递只处理一次。自定义 Scheme 无需网站验证。App Links 还需要域名所有者将以下示例项合并到 `https://app.sud.link/.well-known/assetlinks.json` 的现有数组中。请用实际包名和安装包签名证书的 SHA-256 指纹替换示例值，可通过 `apksigner verify --print-certs Demo.apk` 核对。

```json
[
    {
        "relation": ["delegate_permission/common.handle_all_urls"],
        "target": {
            "namespace": "android_app",
            "package_name": "global.sud.gi.white.demo",
            "sha256_cert_fingerprints": ["<大写十六进制、冒号分隔的 SHA-256 证书指纹>"]
        }
    }
]
```

| 操作 | DP Link | App Link |
| --- | --- | --- |
| 启动游戏 | `whitedemo://white/1056789` | `https://app.sud.link/whitedemo/white/1056789` |
| 预加载游戏 | `whitedemo://white/preload?ids=1056789,1056790` | `https://app.sud.link/whitedemo/white/preload?ids=1056789,1056790` |
| 预加载 Core | `whitedemo://white/preload?core=1` | `https://app.sud.link/whitedemo/white/preload?core=1` |

也可组合使用 `core=1&ids=1056789,1056790`。宿主通过 `onCorePrefetchResult(requestId, error)` 接收 Core 结果，`error` 为空表示加载成功。游戏包下载独立执行，不产生该回调。

外部 Android 应用可按下面的方式发送。请将示例 ID 换成已开通的游戏 ID。已知接收方时可使用 `setPackage` 定向，验证系统分发时去掉包名限定。

```java
Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse("whitedemo://white/1056789"));
intent.addCategory(Intent.CATEGORY_BROWSABLE);
intent.setPackage("global.sud.gi.white.demo");
try {
    startActivity(intent);
} catch (ActivityNotFoundException | SecurityException unavailable) {
    // 在发送页提示用户安装或更新目标应用。
}
```

添加过滤器后可以用下列命令检查。带 `-p` 的命令只检查指定接收方，最后一条交给系统选择，网站验证和用户的打开链接设置都会影响结果。

```bash
adb -s "$ANDROID_SERIAL" shell "am start -W -a android.intent.action.VIEW -c android.intent.category.BROWSABLE -p global.sud.gi.white.demo -d 'whitedemo://white/1056789'"
adb -s "$ANDROID_SERIAL" shell "am start -W -a android.intent.action.VIEW -c android.intent.category.BROWSABLE -p global.sud.gi.white.demo -d 'whitedemo://white/preload?ids=1056789,1056790'"
adb -s "$ANDROID_SERIAL" shell "am start -W -a android.intent.action.VIEW -c android.intent.category.BROWSABLE -p global.sud.gi.white.demo -d 'https://app.sud.link/whitedemo/white/preload?ids=1056789,1056790'"
adb -s "$ANDROID_SERIAL" shell "am start -W -a android.intent.action.VIEW -c android.intent.category.BROWSABLE -p global.sud.gi.white.demo -d 'https://app.sud.link/whitedemo/white/1056789'"
adb -s "$ANDROID_SERIAL" shell "am start -W -a android.intent.action.VIEW -c android.intent.category.BROWSABLE -d 'https://app.sud.link/whitedemo/white/1056789'"
```
