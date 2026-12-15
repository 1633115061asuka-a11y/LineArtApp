# LineArt Studio — 相片轉線稿應用（Android + HTML5）

[English](README.md) | **繁體中文**

這是 **Luna** 的個人項目：把相片轉成乾淨的黑白線稿，用於描摹、填色與列印。項目包含以 Kotlin 撰寫的原生 Android 版本，以及輕量的 HTML5 Canvas 版本。

## 功能

- 拍攝相片，或從相簿選擇圖片。
- 在畫面上拖出矩形，應用會從該區域取樣背景顏色。
- 可選擇性按顏色相似度移除背景。
- 以滑桿調整線條粗細、邊緣閾值、平滑程度與輪廓閉合程度。
- 即時預覽結果，並儲存到相簿。
- HTML5 版本可匯出 PNG，或列印成 A4 尺寸。

## 影像處理流程

實作位於 `app/src/main/java/com/example/lineartapp/LineArtProcessor.kt`：

1. 把影像縮小至最長邊 600 px，令預覽保持流暢。
2. 可選：利用所選矩形內的顏色樣本移除背景。
3. 雙邊濾波式平滑，抑制雜訊同時保留邊緣。
4. 轉為灰階。
5. 以可調閾值執行 Sobel 邊緣偵測。
6. 以形態學閉運算連接斷裂的輪廓。
7. 膨脹處理，令線條粗細可調。
8. 轉成純黑白輸出。

滑桿變動後，預覽以延遲方式更新，令操作期間介面保持流暢。

## 項目結構

```
LineArtApp/
├── app/                         # 原生 Android 應用（Kotlin）
│   └── src/main/java/com/example/lineartapp/
│       ├── MainActivity.kt      # 相機／相簿、滑桿、儲存、即時預覽
│       ├── LineArtProcessor.kt  # 影像處理流程
│       ├── RectOverlayView.kt   # 可拖動的背景取樣矩形
│       └── ImageUtils.kt
├── H5Webview/LineArtStudio/     # 包裝 HTML5 版本的 Android WebView
├── lineart_js.html              # 獨立的 HTML5 Canvas 版本
└── gradle/                      # Gradle wrapper
```

## 建置與執行

### 原生 Android 應用

需要：Android Studio（或 Android SDK 與 Gradle）、JDK 8。

```bash
./gradlew assembleDebug
```

以 Android Studio 開啟項目，於裝置或模擬器執行（minSdk 24）。

### HTML5 版本

以現代瀏覽器開啟 `lineart_js.html`，或以 Android 建置並執行 `H5Webview/LineArtStudio`。

## 工程亮點

- 設計了一套參數模型，讓非技術用戶可以即時在線條粗細、邊緣敏感度與降噪之間取捨。
- 以 Android 的 `Bitmap`／`Canvas` API 在裝置端完成影像處理，不需要伺服器或網絡。
- 實作了可拖動的取樣區域，以及按顏色相似度移除背景的步驟。
- 把同一套流程移植到瀏覽器的 Canvas，並以 Android WebView 包裝。

## 儲存庫內容說明

本儲存庫只包含原始碼。建置產物（APK、Gradle 快取、`build/`）、IDE 設定、機器特定的 `local.properties`、隨附的 OpenCV Android SDK 與二進位 `.so` 函式庫均未有提交。目前的 Kotlin 應用沒有引用 OpenCV；相機／相簿流程與影像處理均以 Android 圖形 API 實作。

## 已知限制

- 線稿演算法屬於傳統影像處理，並非學習模型；效果取決於輸入相片、光線與參數選擇。
- 背景移除基於所選矩形內的顏色相似度，對純色背景效果最好。
- 目前沒有自動化測試；內含的 Android 單元／儀器測試屬模板測試。

## 作者

**Luna** — 個人項目。
