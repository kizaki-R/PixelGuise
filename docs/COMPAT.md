# 相容性矩陣（COMPAT）

> 本表僅記錄實際測量與觀察到的結果；未實測的組合標註為 `not verified`。

| 日期 | Android / API | 框架與版本 | libxposed API | Google 相簿版本 | 模組版本 | 驗證範圍與結果 |
|---|---|---|---|---|---|---|
| 2026-11-30 | Android 17 (API 37, arm64-v8a) | LSPosed v2.2.1 (7912) + Zygisk Next 1.5.3 + KernelSU 3.3.0 | 102 | 未安裝（初版基線） | 0.1.0 (100) | APK 安裝、Compose UI 冷啟動（407 ms 零崩潰）、LSPosed 模組辨識登記、ART 17 實機測試 4/4 通過（含 `Build` 6 個 `static final` 欄位透過 `Field.getOffset()` + `Unsafe.putObjectVolatile` 寫入與還原、`SystemProperties.get` 反射可讀） |
| 2026-11-30 | Android 17 (API 37, arm64-v8a) | LSPosed v2.2.1 (7912) + Zygisk Next 1.5.3 + KernelSU 3.3.0 | 102 | `8.2.1.1030128190` (`52721946`) | 0.1.0 (100) | `pixel-xl-2016`（原始畫質無限制上傳）與 `pixel-5-2020`（壓縮畫質無限制上傳）實機備份皆驗證通過；LSPosed 日誌確認 `Build` 6/6、`hasSystemFeature` 2/2、`SystemProperties` 5/5 全數掛載成功無報錯 |
| 2026-12-01 | Android 17 (API 37, arm64-v8a) | LSPosed v2.2.1 (7912) + KernelSU | 102 | `8.2.1.1030128190` | 0.1.0 (100) | R8 壓縮後的 Release 版（測試簽章）可啟動並連上框架，重啟相簿後記錄顯示 `BuildPatcher applied 6/6`、`Hooks installed`（`pixel-xl-2016`）；Debug 版實機確認授予 Root 後可強制停止相簿、照片備份顯示無限制上傳 |
| 2026-12-01 | Android 17 (API 37, arm64-v8a) | LSPosed v2.2.1 (7912) + KernelSU | 102 | `8.2.1.1030128190` | 1.0.0 (10000) | 更名後套件（Debug 版）：框架連線、設定同步正常；`pixel-xl-2016` 掛鉤記錄 `BuildPatcher applied 6/6`、`Hooks installed`，實機備份原始畫質且不佔空間 |

1.0.0 起套件名稱為 `com.kizakiworks.pixelguise`，內建機型為 `pixel-xl-2016` 與 `pixel-5-2020`。0.1.0 的紀錄是更名前的版本；更名後兩款內建機型皆已回報可正常備份（`pixel-5-2020` 為壓縮畫質，依使用者回報，未另讀掛鉤記錄）。
