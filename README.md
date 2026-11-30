# PixelGuise

單一 App（`com.google.android.apps.photos`）裝置身分觀測與偽裝 Xposed 模組，基於現代 **libxposed API 102** 建構。

> 聲明：本專案為獨立開源專案，非 Google 官方，亦與 Google LLC 無任何關聯。本專案**不做**硬體 key attestation 偽造、Play Integrity 繞過、隱藏 root 或任何伺服器端規避機制。

## 設計重點

- **現代 libxposed API 102**：使用 `io.github.libxposed:api:102.0.0`（`compileOnly`）與 `io.github.libxposed:service:102.0.0`，支援 Remote Preferences、Remote Files、Static Scope 與 API 102 Hot Reload。
- **偵測優先（PROBE → SPOOF）**：支援 `OFF`、`PROBE`（只記錄不改值）、`SPOOF`（依機型檔改寫）三種運作模式。
- **資料驅動**：已知旗標目錄（`assets/profiles/catalog.json`）與機型檔（`assets/profiles/profiles.json`）皆採 JSON Schema 並經 `ProfileValidator` 驗證；禁止偽造 `Build.VERSION.SDK_INT`／`ro.build.version.sdk`。
- **分層可測**：
  - `:core`：純 Kotlin／JVM 業務邏輯（Schema 解析、驗證、旗標與屬性決策、Probe 聚合與 Markdown 匯出）。
  - `:hook`：薄層 Android library，負責掛載 `ApplicationPackageManager#hasSystemFeature`、`android.os.SystemProperties` 與 `android.os.Build`。
  - `:app`：Material 3 Jetpack Compose 管理介面（狀態／機型／偵測記錄三頁）。

## 系統與框架需求

- Android 10（API 29）至 Android 17（API 37）
- 支援現代 libxposed API 101–102 的框架（例如 Vector v2.1+ 或 LSPosed v2.2+）
- 僅相容於目標套件：`com.google.android.apps.photos`

## 建置與測試

```bash
./gradlew :core:test :hook:testDebugUnitTest :app:verifyXposedApkDebug :app:lintDebug
```

## 文件

- 相容矩陣：[docs/COMPAT.md](docs/COMPAT.md)
- 相簿改版回歸清單：[docs/REGRESSION.md](docs/REGRESSION.md)
- 機型檔格式與來源：[docs/PROFILES.md](docs/PROFILES.md)
- 第三方授權聲明：[NOTICE](NOTICE)
