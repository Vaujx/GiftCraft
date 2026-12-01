<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="assets/banner-dark.png">
    <img src="assets/banner-light.png" alt="Gift Craft - video to GIF, crop, craft" width="100%">
  </picture>
</p>

<p align="center">
  <a href="https://github.com/vaujx/GiftCraft/releases/latest">
    <picture>
      <source media="(prefers-color-scheme: dark)" srcset="assets/download-dark.png">
      <img src="assets/download-light.png" alt="Download latest APK" width="360">
    </picture>
  </a>
  &nbsp;
  <a href="https://github.com/vaujx/GiftCraft/releases">
    <picture>
      <source media="(prefers-color-scheme: dark)" srcset="assets/releases-dark.png">
      <img src="assets/releases-light.png" alt="All releases" width="240">
    </picture>
  </a>
</p>

<p align="center">
  <img src="https://img.shields.io/github/v/release/vaujx/GiftCraft?style=flat-square&color=ff5c8a&label=latest" alt="latest release">
  <img src="https://img.shields.io/github/downloads/vaujx/GiftCraft/total?style=flat-square&color=ffc93c&label=downloads" alt="downloads">
  <img src="https://img.shields.io/badge/android-10%2B-34c6d6?style=flat-square" alt="Android 10+">
  <img src="https://img.shields.io/badge/dependencies-none-7c5cff?style=flat-square" alt="no dependencies">
</p>

---

## ▶ What is it?

**Gift Craft** is a tiny, pixel-styled Android app that turns a moment from any video into a GIF.
Pick a video, crop and trim it right on the preview, choose a size, and craft. Then share it,
or set it as your **live wallpaper**.

No ads. No accounts. No internet needed. Everything happens on your phone.

---

## ▶ Screenshots

<table>
  <tr>
    <td align="center"><b>1 · START</b></td>
    <td align="center"><b>2 · HOME</b></td>
    <td align="center"><b>3 · WALLPAPER</b></td>
  </tr>
  <tr>
    <td><img src="screenshots/screenshot1.png" alt="Startup screen with the pixel gift opening and the START button" width="260"></td>
    <td><img src="screenshots/screenshot2.png" alt="Home screen with crop overlay, trim, size and speed options" width="260"></td>
    <td><img src="screenshots/screenshot3.png" alt="Wallpaper editor with live and still wallpaper options" width="260"></td>
  </tr>
  <tr>
    <td align="center"><sub>a pixel gift opens, then <code>&gt; START</code></sub></td>
    <td align="center"><sub>crop on the video, trim, pick size</sub></td>
    <td align="center"><sub>move, zoom and set it live</sub></td>
  </tr>
</table>

---

## ▶ Features

| | |
|---|---|
| ✂️ **Overlay crop** | Drag and resize a box right on the video. Free, 1:1, 16:9, 9:16 or 4:3. |
| ⏱️ **Trim** | Choose the exact in and out point (up to 30 seconds). |
| ☑️ **Simple options** | Width 240 / 360 / 480 / 640 px, speed 8 / 12 / 16 / 20 fps, loop forever, dither. |
| 📁 **Your folder** | Save to `Pictures/GiftCraft` or pick any folder you like. |
| 🖼️ **Wallpaper** | Set any GIF as a **live wallpaper** or a **still** (home, lock or both). |
| 🎛️ **Wallpaper editor** | Drag, pinch-zoom, fill or fit, background colour, 0.5x / 1x / 2x speed. |
| 🌗 **Light + dark** | Pixel theme that follows your phone, or force it with the `AUTO / LIGHT / DARK` button. |
| 🎁 **Pixel gift** | Opens when you launch the app and loops while your GIF is being crafted. |

---

## ▶ Install

1. Tap **Download latest APK** above (or open the [Releases](https://github.com/vaujx/GiftCraft/releases/latest) page).
2. Download `GiftCraft.apk` on your phone.
3. Open it. If Android asks, allow **Install unknown apps** for your browser or file manager.
4. Open **Gift Craft**, tap `> START`, and pick a video.

Needs **Android 10 or newer**.

---

## ▶ How to use

1. **`+ PICK VIDEO`** and choose an MP4.
2. Drag the pink box to crop. Use the **CROP** checkboxes for a fixed shape.
3. Slide **IN** and **OUT** to trim. Hit **`> PREVIEW`** to watch just that part.
4. Tick a **size** and **speed**, then **`CREATE GIF`**.
5. Watch the gift open, then **SHARE** it or tap **WALLPAPER**.

> Tip: smaller width + lower fps = smaller files. 360 px at 12 fps is a good start.

---

## ▶ Build it yourself

You do **not** need Android Studio. On Windows:

```bat
git clone https://github.com/vaujx/GiftCraft.git
cd GiftCraft
build.bat
```

The first run downloads JDK 17, the Android SDK tools and Gradle into `.tools/` (about 1 GB).
When it finishes you'll find **`GiftCraft.apk`** next to `build.bat`.

---

## ▶ Under the hood

- Plain Android SDK, **zero third-party libraries**.
- Frames are read with `MediaMetadataRetriever`, cropped and scaled, then written by a small
  hand-written **GIF89a encoder** (216-colour palette, optional Floyd-Steinberg dithering, LZW).
- The pixel gift is drawn on a 20 x 20 grid with plain canvas rectangles.
- The live wallpaper is a `WallpaperService` that plays the GIF with the same placement
  settings you see in the editor.

```
app/src/main/java/com/giftcraft/app/
  MainActivity.java            home screen, conversion, save folder
  GifEncoder.java              the GIF writer
  CropOverlayView.java         crop box with ratio lock
  PixelGiftView.java           pixel gift animation
  WallpaperEditorActivity.java wallpaper editor
  GifWallpaperService.java     live wallpaper
```

---

<p align="center">
  <sub>made with ▪ pixels · <a href="https://github.com/vaujx/GiftCraft">github.com/vaujx/GiftCraft</a></sub>
</p>
