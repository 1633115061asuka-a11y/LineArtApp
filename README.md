# LineArt Studio — Photo-to-Line-Art App (Android + HTML5)

**English** | [繁體中文](README.zh-TW.md)

A personal project by **Luna** that turns photos into clean black-and-white line art for tracing, colouring and printing. The project contains a native Android implementation in Kotlin and a lightweight HTML5 Canvas implementation.

## What it does

- Take a photo or pick an image from the gallery.
- Drag a rectangle over the background; the app samples colours from that region.
- Optionally remove the background by colour similarity.
- Tune the result with sliders for line thickness, edge threshold, smoothing and contour closing.
- Preview the result immediately and save it to the gallery.
- The HTML5 version can export a PNG or print an A4 page.

## How the image pipeline works

Implemented in `app/src/main/java/com/example/lineartapp/LineArtProcessor.kt`:

1. Downscale the image to at most 600 px for responsive processing.
2. Optional background removal using colour samples from the selected rectangle.
3. Bilateral-style smoothing to suppress noise while keeping edges.
4. Grayscale conversion.
5. Sobel edge detection with an adjustable threshold.
6. Morphological closing to join broken contours.
7. Dilation to make the line thickness adjustable.
8. Convert to pure black and white.

The preview is debounced after slider changes, so the UI stays responsive while the parameters are being explored.

## Project structure

```
LineArtApp/
├── app/                         # native Android app (Kotlin)
│   └── src/main/java/com/example/lineartapp/
│       ├── MainActivity.kt      # camera/gallery, sliders, save, live preview
│       ├── LineArtProcessor.kt  # image-processing pipeline
│       ├── RectOverlayView.kt   # draggable background-selection rectangle
│       └── ImageUtils.kt
├── H5Webview/LineArtStudio/     # Android WebView shell around the HTML5 version
├── lineart_js.html              # standalone HTML5 Canvas version
└── gradle/                      # Gradle wrapper
```

## Build and run

### Native Android app

Requirements: Android Studio (or Android SDK + Gradle), JDK 8.

```bash
./gradlew assembleDebug
```

Open the project in Android Studio and run it on a device or emulator (minSdk 24).

### HTML5 version

Open `lineart_js.html` in a modern browser, or build and run `H5Webview/LineArtStudio` as an Android app.

## Engineering highlights

- Designed a parameter model that lets a non-technical user trade line thickness, edge sensitivity and noise reduction against each other in real time.
- Implemented the image-processing pipeline on-device with Android's `Bitmap`/`Canvas` APIs; no server or network is required.
- Built a draggable region overlay and a colour-similarity background-removal stage.
- Ported the same pipeline to the browser with Canvas, and wrapped that version in an Android WebView.

## Repository contents

This is a source-code repository. Build outputs (APKs, Gradle caches, `build/`), IDE metadata, machine-specific `local.properties`, the bundled OpenCV Android SDK and binary `.so` libraries are not included. The current Kotlin app does not import OpenCV; the camera/gallery flow and image processing are implemented with Android graphics APIs.

## Known limitations

- The edge/line-art algorithm is classical image processing, not a learned model; results depend on the input photo, lighting and parameter choices.
- Background removal is based on colour similarity inside the selected rectangle, so it works best with a plain background.
- There are no automated tests yet; the included Android unit/instrumentation tests are template tests.

## Author

**Luna** — personal project.
