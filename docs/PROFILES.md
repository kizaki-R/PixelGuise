# 機型檔與旗標目錄說明（PROFILES）

## 檔案位置

- 內建已知旗標目錄：`app/src/main/assets/profiles/catalog.json`
- 內建機型檔：`app/src/main/assets/profiles/profiles.json`
- 使用者自訂機型檔：透過管理 App 匯入，經 `ProfileValidator` 驗證後寫入 Remote Files（`profiles.user.json`），合併時同 `id` 覆寫內建機型。

## Schema 規則（`schemaVersion = 1`）

1. `id`：2–48 字元小寫英數或連字號（例如 `pixel-2016`），不可重複。
2. `build` 必填：`MANUFACTURER`、`BRAND`、`MODEL`、`DEVICE`、`PRODUCT`、`FINGERPRINT`。
3. 禁止欄位：`SDK_INT`、`SDK`、`RELEASE` 以及 `systemProps` 中的 `ro.build.version.sdk`、`ro.build.version.release`、`ro.build.version.codename`。
4. `FINGERPRINT` 必須符合 `brand/product/device:release/id/incremental:type/tags`，且前三段必須與 `build.BRAND` / `build.PRODUCT` / `build.DEVICE` 一致。
5. `systemProps` 若包含同義鍵（`ro.product.manufacturer`、`ro.product.brand`、`ro.product.model`、`ro.product.device`、`ro.product.name`、`ro.build.fingerprint`），數值必須與 `build` 完全一致。
6. `features.enable` 內每一項旗標皆必須已收錄於 `catalog.json`。

## 旗標與指紋來源歸屬

- `pixelify`：源自 BaltiApps/Pixelify-Google-Photos（MIT），原清單取自 DotOS 與 PixelFeatureDrops。
- `pixelmask`：源自 kinginu/PixelMask（MIT）。
- `observed`：由本專案 `PROBE` 模式實機觀測而來。

所有內建機型在未於特定相簿版本完成實機 G2 驗證前，`verified.result` 一律標註為 `"unknown"`。
