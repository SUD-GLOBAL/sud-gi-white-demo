# SUD GI White Android 接入示例

## 首次运行

下载的示例 ZIP 如含 `apk/` 目录，可直接安装其中的 Debug APK 体验。该 APK 由同包工程编译，使用纯游戏动态版 AAR，首次启动游戏请保持联网。

使用 JDK 21、Android SDK 37 和工程自带的 Gradle Wrapper。在示例工程根目录运行以下命令，或在 Android Studio 中直接运行 `app`。

```bash
./gradlew :app:assembleDebug :app:lintDebug
adb -s "$ANDROID_SERIAL" install -r app/build/outputs/apk/debug/app-debug.apk
```

1. 从桌面打开 SUD GI White Demo，在「精选游戏」点击游戏卡片即可试玩。默认选择账号 A，首次展示时只预加载第一款示例游戏。
2. 点右上角「调试工具」。账号 A 和 B 是两个独立的测试身份，切换后原会话失效，下一次启动游戏时自动登录。点「退出登录」后会取消登录请求，重新选择账号即可重试。
3. 在「启动游戏」中点「试玩《狙击外星人》」可直接打开第一款游戏。要测试其他游戏，请粘贴完整链接，点「通过链接启动」。在「游戏打开方式」中，默认的「独立游戏页面」由 SDK 创建和管理。选择「嵌入应用页面」后，由应用提供 View 容器并控制布局。返回「精选游戏」后仍使用所选方式。
4. 在「预加载游戏」中输入游戏 ID，多个 ID 用英文逗号分隔。两个按钮分别将 ID 作为列表或字符串传给 SDK。预加载只准备资源，无需授权，也不会启动游戏。提交预加载不代表下载完成。
5. 在「监控与日志」中勾选需要的记录，再启动游戏。页面和 Logcat 的 `SUDWhiteDemo` 标签显示启动阶段、首帧耗时和错误码。开启性能记录后可查看分段帧率和进程内存。

Debug 和 Release 均连接正式环境。White 应用凭据已随 AAR 配置，无需填写私有配置或手工复制授权码。运行游戏前，需要服务端已开通示例取码、登录和目标游戏权限。

## 集成到自己的 App

以下路径以解压后的独立 Demo 根目录为准。建议先跑通示例，再把仓库、依赖和初始化代码合并到自己的 App。保留宿主的包名、签名、主题和业务入口。

### 1. 配置仓库和构建选项

| 参考文件 | 宿主需要核对的内容 |
| --- | --- |
| [settings.gradle.kts](settings.gradle.kts) | 合并 `dependencyResolutionManagement.repositories` 中的 Google Maven、Maven Central 和 Taku 国内仓库。已有仓库可复用，使用镜像时需覆盖对应的依赖组。 |
| [gradle.properties](gradle.properties) | 启用 `android.useAndroidX=true` 和 `android.enableJetifier=true`。示例还开启了非传递 R 类。 |
| [app/build.gradle.kts](app/build.gradle.kts) | 参考 `android` 和 `dependencies`。保留可选的 `org.apache.http.legacy`、核心库反糖化开关及对应的 `coreLibraryDesugaring` 依赖。 |
| [app/demo.gradle](app/demo.gradle) | 将 DataBinding 开关和链接渠道占位符合并到宿主。无需复制示例的应用 ID、版本号和演示开关。 |

在已有的 `repositories` 中补齐缺少的仓库，保留示例中的依赖组过滤配置。

| 仓库 | 用途 |
| --- | --- |
| `google()`、`mavenCentral()` | AndroidX、Material、优量汇及其他公共依赖 |
| `https://jfrog.takuad.com/artifactory/china_sdk` | Taku、广告适配器、酷盈和配套工具库 |

宿主使用 Kotlin DSL 时，可将以下设置合并到应用模块。把 `your-app` 换成约定的链接渠道标识，需匹配 `[a-z][a-z0-9-]*`，不能使用 `http` 或 `https`。该值与 OAuth 客户端 ID 分开配置。

```kotlin
android {
    useLibrary("org.apache.http.legacy", false)
    defaultConfig {
        manifestPlaceholders["SUDGIWhiteApp"] = "your-app"
    }
    buildFeatures {
        dataBinding = true
    }
    compileOptions {
        isCoreLibraryDesugaringEnabled = true
    }
}
```

### 2. 引入 SDK 和广告依赖

以下步骤适用于带有 `app/libs/taku-c2s/` 的示例 ZIP。若使用旧版单包 `sud-gi-white.aar`，请遵循其配套依赖清单。

1. 将示例的 `app/libs/` 整个目录复制到宿主应用模块，保留目录结构。顶层是一份 White AAR，`libs/taku-c2s/` 下是三份广告 AAR。
2. 将 [app/build.gradle.kts](app/build.gradle.kts) 的整个 `dependencies` 块合并到宿主。**只复制本地 AAR 会缺少运行时依赖。** Gradle 不会自动读取放在 AAR 旁边的 POM。升级时一起更新文件、文件名和配套依赖。
3. 如果从普通版穿山甲迁移，移除 `com.anythink.sdk:adapter-taku-csj` 和 `com.pangle.cn:ads-sdk-pro`，并检查其他依赖是否间接引入这两项。普通版与融合版包含同名类，混用会导致 `Duplicate class`。
4. 如果宿主启用了 R8 且未接入穿山甲的可选素材截图插件，将 [app/proguard-rules.pro](app/proguard-rules.pro) 中的两条规则合并到宿主的 Release 混淆配置。融合 SDK 7.8.1.4 会在插件缺失时跳过截图。仅对这两个类使用 `-dontwarn`，升级 SDK 时重新核对。

Debug 和 Release 共用这份纯游戏动态版 AAR，首次加载 Core 需要联网。包内已合并 White、SUDGI、SUDCoreKit、SUD-report、SUDP-core、SUDM-core、SUDAD、SUDM-adapter-sudad 和 SUDM-adapter-taku，无需重复引入。

| 广告能力 | 宿主提供的依赖 |
| --- | --- |
| SUDAD（源 21） | 自建广告 SDK 及其适配器已内置 |
| Taku（源 20） | `com.anythink.sdk:core-taku:6.6.40` |
| Taku 下的穿山甲 | `csj_mix` 适配器和共用的 `open_ad_sdk` |
| Taku 下的 GroMore C2S | `mobrain_mix_plus` 适配器和同一份 `open_ad_sdk` |
| 优量汇 | `com.anythink.sdk:adapter-taku-gdt` 和 `com.qq.e.union:union` |
| 酷盈 ADX | `com.anythink.sdk:adapter-taku-sdm` 和 `com.smartdigimkttech.sdk:sdm-sdk-cn` |

#### 同时接入穿山甲和 GroMore C2S

穿山甲和 GroMore 是 Taku 下的两个广告源，分别使用一个适配器，共用一份穿山甲融合 SDK。以下三行已包含在示例的 `dependencies` 中，只需引入一次。

```kotlin
dependencies {
    implementation(files("libs/taku-c2s/anythink_network_csj_mix_7.8.1.4.1.1.aar"))
    implementation(files("libs/taku-c2s/anythink_network_mobrain_mix_plus_7.8.1.4.1.2.aar"))
    implementation(files("libs/taku-c2s/open_ad_sdk_7.8.1.4.aar"))
}
```

SUDM 通过 Manifest Provider 自动注册。沿用示例的 White 初始化流程即可，无需在宿主重复初始化广告 SDK。Taku Core、优量汇和酷盈 ADX 仍使用示例中的 Maven 依赖。

- 在 Taku 后台按广告源和样式**配置广告位**。穿山甲使用对应的穿山甲代码位 ID，GroMore 使用 GroMore 聚合广告位 ID，不能用瀑布流中某个子广告源的代码位 ID 代替。
- **验证接入时**，先检查 APK 中是否保留 `assets/anythink/pl/46/` 下的插件 JAR。在已配置广告的游戏内分别触发插屏和激励视频，确认广告实际展示、关闭后返回游戏，以及完整观看激励视频后收到奖励。

使用支付渠道时另接配套插件，逐个排除已内置的 `global.sud.gi:SUDP-core`，避免全局排除。

### 3. SDK 使用的其他第三方依赖

下表用于对照宿主现有依赖。具体版本和完整坐标以本工程的 [app/build.gradle.kts](app/build.gradle.kts) 为准。

| 分类 | 依赖 |
| --- | --- |
| AndroidX | `annotation`、`appcompat`、`browser`、`constraintlayout`、`core`、`core-splashscreen`、`exifinterface`、`legacy-support-v4`、`lifecycle-livedata`、`lifecycle-viewmodel`、`localbroadcastmanager`、`recyclerview`、`startup-runtime` |
| DataBinding | `databinding-adapters`、`databinding-common`、`databinding-ktx`、`databinding-runtime`。使用其他 Android Gradle Plugin 版本时核对插件自动引入的版本。 |
| UI、网络、图片和动画 | Material Components、OkHttp、Glide、Lottie |

### 4. 初始化、授权和启动游戏

1. 从 [SUDWhiteDemoApplication](app/src/main/java/global/sud/gi/white/demo/SUDWhiteDemoApplication.java) 查看宿主如何装配 SDK。参考 [SUDGIWhiteDemoHost](app/src/main/java/global/sud/gi/white/demohost/SUDGIWhiteDemoHost.java) 的 `initialize`，在主线程传入具有公开无参构造方法的回调类。
2. 等待 `onInitialized` 再调用 `prefetchGame` 或 `route`。初始化完成后仍可能需要登录。首次授权和换号时，请按下节替换 [SUDGIWhiteDemoAuth](app/src/main/java/global/sud/gi/white/demohost/SUDGIWhiteDemoAuth.java) 的演示逻辑。
3. 在宿主执行 `./gradlew :app:dependencies --configuration releaseRuntimeClasspath` 核对解析版本。保留 AAR 自带的混淆规则，在实际 Release 包验证冷启动、登录、进游戏和激励广告展示。
4. 如果出现 `unregistered_network network=20`，检查最终 APK 的 `TakuAdapterProvider` 和注册进程。若提示 ADX 组件缺失，检查酷盈的两个依赖。两类提示对应不同的检查步骤。

## 替换演示授权

- `SUDWhiteDemoApplication` 装配示例，`SUDGIWhiteDemoHost` 使用公开的 `initialize` 重载、宿主回调、`route` 和 `prefetchGame`。链接渠道为 `whitedemo`，与授权应用 ID 分开配置。
- `SUDGIWhiteDemoAuth` 仅用于演示。宿主使用本次安装生成的 A/B 模拟身份，向正式环境的 `POST /account/v1/code` 发送 `Authorization: Bearer <演示身份>` 和字符串 `client_id`。示例沿用 SDK 默认值 `1911130`。成功后只把有效的 `data.code` 交给 `SUDGIWhiteLoginResult.onSuccess`，由白标 SDK 执行登录。
- 正式接入请用自己的宿主授权流程替换演示取码，并在账号切换或退出时调用 `observeAccountChanges` 注册的通知。每次授权只回调一次，取消和失败分别调用 `onCancel`、`onFailure`。不要把授权码、令牌或密钥放入链接、日志和页面存档。
- 取码阶段出现 HTTP 404 时，请确认正式环境已开通演示取码服务，恢复后点击游戏重试。登录、取签与游戏运行还要求演示账号可玩且游戏已开通。
- 示例按渠道负责实名认证的场景配置，`CHANNEL_VERIFIES_IDENTITY` 为 `true`，宿主初始化时调用 `setRequireIdentityVerification(false)`。正式接入时请确认渠道已承担实名校验。需要 SDK 校验时将该常量设为 `false`，纯游戏包不提供补实名页面。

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
## 界面说明

当前有两个页面给到宿主，一个是"精选页面"，一个调试工具页面

| 界面名称 | 说明 | 截图 |
| --- | --- | --- |
| 精选页面 | 页面会加载四个线上游戏进行展示，<br>宿主可以通过这个页面启动真实线上游戏进行测试 | ![精选页面](assets/demo-app-page1.jpg) |
| 调试工具页面 | 展示相关调试能力 | ![调试工具页面](assets/demo-app-page2.jpg) |
