<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/assets/readme-banner-dark.png">
  <img alt="PixelGuise：只在相簿APP。換個身分。One disguise. One app." src="docs/assets/readme-banner-light.png">
</picture>

# PixelGuise

**只在相簿APP。換個身分。** · One disguise. One app.

只作用於單一 App（`com.google.android.apps.photos`）的裝置身分偽裝 Xposed 模組，基於 **libxposed API 102** 建構。啟用後，Google 相簿看到的是你選定的 Pixel 機型；其他 App 與系統不受影響。

> 聲明：本專案為獨立開源專案，非 Google 官方，亦與 Google LLC 無任何關聯。本專案**不做**硬體 key attestation 偽造、Play Integrity 繞過、隱藏 root 或任何伺服器端規避機制。

## 使用前請知道

- 偽裝裝置身分可能違反相關服務條款。備份權益由伺服器端決定，可能隨時改變或失效，帳號風險由使用者自行承擔。
- 建議先用次要帳號測試，重要照片另外保留備份。
- 內建機型僅在特定 Android 與相簿版本實機驗證過，詳見[相容矩陣](docs/COMPAT.md)。

## 需求

- Android 10（API 29）至 Android 17（API 37）
- 支援現代 libxposed API 101–102 的框架（例如 LSPosed v2.2+ 或 Vector v2.1+），需要 Root 環境
- Google 相簿

## 安裝

1. 安裝 PixelGuise APK。
2. 在框架管理器啟用 PixelGuise 模組，作用域只需 Google 相簿。
3. 重新開啟 PixelGuise，確認「框架」欄位顯示已連線、相簿顯示「已授權」。
4. 選擇偽裝機型，打開「啟用裝置偽裝」。
5. 強制停止 Google 相簿後重新開啟，設定才會生效。

## 功能

- **一個開關**：開啟或關閉裝置偽裝。
- **兩款內建機型**：Pixel XL（原始畫質無限制上傳，預設）與 Pixel 5（壓縮畫質無限制上傳）。
- **相簿快速操作**：開啟系統設定、強制停止、開啟相簿。強制停止需要授予 PixelGuise Root；未授予時會帶你到 Root 管理器。
- **自訂機型**：匯入與匯出機型 JSON，匯入內容會先經過驗證。
- **除錯與問題回報**（主頁的 Bug 圖示）：記錄相簿查詢了哪些旗標與屬性、可選擇擷取呼叫堆疊、複製去識別化的回報摘要。
- **介面語言**：繁體中文、簡體中文、English。部分匯入與驗證的錯誤訊息目前只有繁體中文。

## 設計

- **libxposed API 102**：`io.github.libxposed:api:102.0.0`（`compileOnly`）與 `service:102.0.0`，使用 Remote Preferences、Remote Files 與 Static Scope。
- **資料驅動**：旗標目錄（`assets/profiles/catalog.json`）與機型檔（`assets/profiles/profiles.json`）由 `ProfileValidator` 驗證；禁止偽造 `Build.VERSION.SDK_INT`／`ro.build.version.sdk`。
- **分層可測**：
  - `:core`：純 Kotlin／JVM 邏輯（Schema 解析、驗證、旗標與屬性決策、記錄彙整與 Markdown 匯出）。
  - `:hook`：薄層 Android library，掛載 `ApplicationPackageManager#hasSystemFeature`、`android.os.SystemProperties` 與 `android.os.Build`。
  - `:app`：Jetpack Compose（Material 3）管理介面。

## 建置與測試

需要 JDK 21 與 Android SDK。

```bash
./gradlew :core:test :hook:testDebugUnitTest :app:verifyXposedApkDebug :app:verifyXposedApkRelease :app:lintDebug
```

正式簽章讀取環境變數 `PIXELGUISE_KEYSTORE_PATH`、`PIXELGUISE_KEYSTORE_PASSWORD`、`PIXELGUISE_KEY_ALIAS`、`PIXELGUISE_KEY_PASSWORD`；未設定時 Release APK 不簽章。

## 文件

- 相容矩陣：[docs/COMPAT.md](docs/COMPAT.md)
- 相簿改版回歸清單：[docs/REGRESSION.md](docs/REGRESSION.md)
- 機型檔格式與來源：[docs/PROFILES.md](docs/PROFILES.md)
- 授權：[MIT](LICENSE)
- 第三方授權聲明：[NOTICE](NOTICE)
