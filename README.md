# 轻简签到（Android）

按微信公众号文章《每天签到无数个 App 总忘？我手搓了个签到神器，1 分钟全搞定！》里「Warmen」的产品思路实现的原生安卓版：

| 文章里的产品点 | 本工程里的实现 |
|---|---|
| 勾选清单、已签自动沉底 | 首页清单只显示已勾选的入口；签完的划掉、变灰、沉到列表底部（`HomeScreen.kt` + `MainViewModel.ordered`） |
| 点一下直达签到页门口 | `JumpDispatcher`：优先走深链 `uri`，解析不到就用包名打开 App，都没装/没解析才提示 |
| 切回来已经自动划掉 | `MainActivity.onStop/onResume` + `MainViewModel`：跳转后离开 ≥400ms 再回来，自动把该条记为已签 |
| 「接力」无脑连着点 | 底部常驻接力条，显示下一个未签入口与剩余数量，点一次跳一个 |
| 不碰账号密码、不自动代签 | 全程只做 `startActivity`；不存账号/Cookie，无网络代签逻辑，数据全在本机 DataStore |
| 定时提醒，有没签完才通知 | `AlarmManager` 每天固定时间触发 `ReminderReceiver`，读今日清单，有剩余才发通知；Android 12+ 无精确闹钟权限自动降级；开机/更新后 `BootReceiver` 恢复 |
| 链接云端更新，下拉刷新即生效 | 设置页填清单 URL；首页下拉刷新或「保存并刷新」拉取并缓存 JSON，失败保留本地；单个入口还能在「入口」页手动改 uri/pkg |
| 连续天数 / 防断签 | 本地按天记录，首页展示连续天数和最近 7 天圆点 |

## 工程结构

```
QingJianCheckin/
├─ settings.gradle.kts / build.gradle.kts / gradle.properties
├─ gradle/wrapper/gradle-wrapper.properties      (Gradle 8.9)
└─ app/
   ├─ build.gradle.kts                          (AGP 8.7.3 / Kotlin 2.0.21 / compileSdk 35 / minSdk 26)
   └─ src/main/
      ├─ AndroidManifest.xml
      ├─ assets/catalog.json                    ← 内置 19 个入口，同时也是云端清单的格式模板
      ├─ res/…                                  (图标为自适应矢量、主题、字符串)
      └─ java/com/qingjian/checkin/
         ├─ CheckinApp.kt / MainActivity.kt
         ├─ data/   Entry.kt CatalogSource.kt Store.kt RemoteCatalog.kt
         ├─ jump/   JumpDispatcher.kt
         ├─ remind/ ReminderScheduler.kt ReminderReceiver.kt BootReceiver.kt Notifier.kt
         ├─ ui/     AppRoot.kt MainViewModel.kt HomeScreen.kt CatalogScreen.kt SettingsScreen.kt theme/Theme.kt
         └─ util/   Dates.kt
```

技术栈：Kotlin + Jetpack Compose（Material 3）+ ViewModel/StateFlow + DataStore Preferences + AlarmManager/NotificationCompat + HttpURLConnection（零第三方 SDK、零网络库）。

## 怎么跑起来

1. 用 **Android Studio（Ladybug 2024.2 及以上）** 打开 `QingJianCheckin` 目录；
2. JDK 选 17，首次 Sync 会下载 Gradle 8.9 与依赖；
   - 若提示缺少 Gradle wrapper（本仓库没有提交 `gradle-wrapper.jar` 二进制），在 Settings → Build Tools → Gradle 选本机 Gradle 8.9，或在装了 Gradle 的机器上执行 `gradle wrapper` 生成后再打开；
3. 连接 Android 8.0+（minSdk 26）真机，Run `app`；
4. 首次使用：首页空状态点「去挑选入口」→ 勾选要签的 App → 回首页点一行或底部「接力下一个」→ 在目标 App 里签完按返回 → 回来该行已自动划掉沉底；
5. 设置页打开「每日提醒」并选时间（Android 13+ 会弹通知权限；Android 12+ 若未给精确闹钟权限，页面会有「去开启」入口）。

## 怎么拿到 release APK

- **自动发布**：推送 `v*` 标签（如 `git tag v1.0.0 && git push origin v1.0.0`）或手动运行 Actions 的「Release APK」，会自动构建签名的 release 包并创建 GitHub Release；在仓库 **Releases** 页下载 `qingjian-checkin-vX.Y.Z.apk`。
- 也可以直接看 **Actions → Release APK** 的运行产物 `release-apk`。
- 签名：`keystore/qingjian-release.p12`（PKCS12，alias `qingjian`，自签名证书有效期至 2056 年，仓库内置，供个人侧载使用）。**若仓库转为公开或商用，务必换密钥并把密钥移出仓库**（用 `RELEASE_KEYSTORE_PATH / RELEASE_KEYSTORE_PASSWORD / RELEASE_KEY_ALIAS / RELEASE_KEY_PASSWORD` 环境变量或 Secrets 覆盖）。
- 同一密钥才能覆盖升级；卸载重装或换签名会丢本地清单与打卡记录。

## 云端清单怎么配

任何能返回 JSON 的 HTTPS 地址都行（GitHub raw、Gitee raw、对象存储、自己的接口），格式与 `assets/catalog.json` 完全一致：

```json
{
  "version": 2,
  "updatedAt": "2026-12-20",
  "entries": [
    { "id": "jd", "name": "京东", "category": "电商", "pkg": "com.jingdong.app.mall",
      "uri": "openapp.jdmobile://virtual?params=...", "hint": "首页 → 我的 → 签到" }
  ]
}
```

- `id` 是打卡记录与选中状态的主键，**改了 id 等于新入口**，历史记录不再关联；
- `uri` 留空则直接按 `pkg` 打开 App；`pkg` 用于安装检测和兜底启动；
- 云端返回的是**整份清单**（不是增量），解析失败或 `entries` 为空时会保留原清单并给出提示；
- 改完云端文件，在首页下拉刷新（或设置页「立即刷新」）即可生效，无需发版。

## 定位为「个人 / 侧载工具」时的注意项

- `QUERY_ALL_PACKAGES`：检测任意第三方 App 是否安装、能否拉起所必需。上架 Google Play 需申报用途，国内应用商店一般要求说明「应用管理/快捷跳转」场景；若只在应用商店外分发则无此约束。
- 内置的 `uri` 是各 App 的通用 scheme（多为打开首页），只有部分能直达具体签到页；第三方改版即可能失效——这正是「云端更新 + 本地可编辑」两套兜底存在的原因，也请在真机上逐条核对后再依赖。
- 国产 ROM（MIUI/ColorOS/OriginOS 等）默认会限制后台弹通知与自启动，需在系统设置里给「自启动 / 无限制 / 允许后台运行」；精确闹钟同理。
- 应用不申请存储、通讯录、定位、相机等任何无关权限，也不含统计/广告 SDK。
