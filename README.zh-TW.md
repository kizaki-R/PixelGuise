<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/assets/readme-banner-dark.png">
  <img alt="PixelGuise：只在相簿APP。換個身分。One disguise. One app." src="docs/assets/readme-banner-light.png">
</picture>

# PixelGuise

[English](README.md) · 繁體中文

PixelGuise 是 Xposed 模組，讓 Google 相簿把你的手機看成 Pixel XL 或 Pixel 5。它只在 Google 相簿裡運作，其他 App 和系統讀到的仍是真實裝置身分。

> 本專案是獨立的開源專案，與 Google LLC 沒有關聯，也未獲其認可。它不偽造硬體金鑰認證、不繞過 Play Integrity、不隱藏 root，也沒有任何規避伺服器端檢查的功能。

## 安裝前請先看

偽裝裝置身分可能違反你所使用服務的條款。備份權益由 Google 的伺服器決定，隨時可能改變或取消，帳號風險要自己承擔。建議先用次要帳號試，重要的照片另外留一份。

## 需求

- Android 10 到 Android 17（在 Android 17 實測）
- 已取得 root，並安裝支援 libxposed API 101 以上的 Xposed 框架（以 LSPosed 2.2.1 實測）
- Google 相簿

## 安裝

1. 到 [Releases](https://github.com/kizaki-R/PixelGuise/releases/latest) 下載 APK 並安裝。
2. 在框架管理器啟用 PixelGuise，作用域只需要勾 Google 相簿。
3. 開啟 PixelGuise，確認框架欄位顯示已連線、Google 相簿顯示已授權。
4. 選擇機型，打開裝置偽裝。
5. 強制停止 Google 相簿，再重新開啟。

## 機型

| 機型 | 備份權益 |
|---|---|
| Pixel XL（預設） | 原始畫質無限制上傳 |
| Pixel 5 | 壓縮畫質無限制上傳 |

兩款在 Android 17 搭配 Google 相簿 8.2.1.1030128190 時都回報可用。其他版本還沒測過，詳見[相容矩陣](docs/COMPAT.md)。

也可以匯入自己的機型 JSON，App 會先驗證再儲存。

## App 裡的功能

Google 相簿卡片上有三個按鈕：開啟系統設定、強制停止、開啟相簿。強制停止需要把 root 權限授給 PixelGuise；沒有授權時，按鈕會帶你到 Root 管理器。

遇到問題時點 Bug 圖示。那一頁可以記錄 Google 相簿查詢了哪些功能旗標和系統屬性，再複製一份去除識別資訊的回報，貼到 issue。

介面有繁體中文、簡體中文和英文。本 App 不申請任何網路權限，點擊底部版本號可開啟 Releases 頁面檢查更新。

## 建置

需要 JDK 21 和 Android SDK（含 Android 17 / API 37.1）。

```bash
./gradlew :core:test :hook:testDebugUnitTest :app:verifyXposedApkDebug :app:lintDebug
```

設定 `PIXELGUISE_KEYSTORE_PATH`、`PIXELGUISE_KEYSTORE_PASSWORD`、`PIXELGUISE_KEY_ALIAS`、`PIXELGUISE_KEY_PASSWORD` 後，Release 版才會簽章；沒有設定時產出未簽章的 APK。

## 其他文件

- [Google 相簿改版回歸清單](docs/REGRESSION.md)
- [機型檔格式與來源](docs/PROFILES.md)

## 授權

本專案採用 [Apache License 2.0](LICENSE) 授權。
依授權條款第 4(d) 條，衍生作品與 fork 必須保留 [NOTICE](NOTICE) 中的歸屬與第三方聲明。
