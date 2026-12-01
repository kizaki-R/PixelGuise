# 相簿改版回歸檢查清單（REGRESSION）

每次 `com.google.android.apps.photos` 更新後，依序執行下列檢查並回填 `docs/COMPAT.md`：

1. **觀測比對（偽裝關閉）**
   - 在 PixelGuise 關閉「啟用裝置偽裝」，到除錯頁開啟「啟用除錯記錄」，強制停止並重新啟動 Google 相簿。
   - 操作主頁瀏覽、設定與備份設定頁約 2 分鐘，確認無崩潰與明顯延遲。
   - 匯出 `PIXELGUISE|` 框架記錄或 `probe-<versionCode>.jsonl`，與上一版比對新增／移除的 `hasSystemFeature` 旗標與 `SystemProperties` 鍵。
   - 若出現新的 `PIXEL_*` 旗標，先在記錄清單加入 catalog 草稿，再更新 `catalog.json`。

2. **偽裝行為檢查**
   - 開啟「啟用裝置偽裝」並選定機型（如 `pixel-xl-2016`），重啟 Google 相簿。
   - 確認框架記錄出現 `Hooks installed`，且沒有任何 `HOOK_FAILED` 事件。
   - 在相簿「備份設定」頁確認權益顯示狀態。

3. **實測配額驗證（次要帳號）**
   - 以次要測試帳號上傳一筆全新檔案（≥ 50 MB 影片），對照 Google One 儲存空間前後變化。
   - 確認無帳號異常或退回配額後，將相簿 `versionName`、`versionCode`、日期與結果記錄於 `docs/COMPAT.md` 與機型檔的 `verified` 欄位。

4. **完成後**關閉除錯記錄。
