[Русский](README.md) | **English**

<img src="docs/screenshots/icon-dark.png#gh-dark-mode-only" width="60" height="60" align="right" alt="">
<img src="docs/screenshots/icon-light.png#gh-light-mode-only" width="60" height="60" align="right" alt="">

# Pawchan

An Android imageboard client with support for 2ch, 4chan, and Arhivach.  
Requirements: Android 11+, ARM64, and ARMv7 (universal APK).

[![Latest release](https://img.shields.io/github/v/release/Solthariel/Pawchan?label=release)](https://github.com/Solthariel/Pawchan/releases/latest)
[![Release downloads](https://img.shields.io/github/downloads/Solthariel/Pawchan/latest/total?label=downloads)](https://github.com/Solthariel/Pawchan/releases/latest)
![Android 11+](https://img.shields.io/badge/Android-11%2B-3ddc84?logo=android&logoColor=white)
[![GPL-3.0](https://img.shields.io/badge/license-GPL--3.0-blue)](LICENSE)

<p align="center">
  <img src="docs/screenshots/reading.webp" width="24%" alt="Reading" title="Boards, search, threads, statistics, media, and reply previews">
  <img src="docs/screenshots/gallery.webp" width="24%" alt="Thread gallery" title="Thread gallery with filters and file selection">
  <img src="docs/screenshots/editor.webp" width="24%" alt="New post and editor" title="New post with attachments and image editor">
  <img src="docs/screenshots/sections.webp" width="24%" alt="Sections and settings" title="Threads, 2ch and 4chan boards, and settings">
</p>

## Features

- **2ch and 4chan**: browse boards, threads, and search. Posting is available on 2ch; 4chan and Arhivach are available for reading. Threads can also be saved to Arhivach.
- **Media viewer**: swipe between files, close with a gesture, and download to a chosen folder.
- **libmpv video player**: playback speed, hardware decoding, and picture-in-picture.
- **Threadshots**: save selected posts as one image, pixel-for-pixel as shown on screen.
- **Posting**: attach files from the system picker or clipboard. The built-in image editor supports cropping, rotation, drawing, and redaction.
- **Thread statistics**: posts, files, their total size, and the number of participants.
- **Threads section**: open pages, favorites, replies, history, saved copies, and downloads.
- **Bottom navigation** with customizable button order.
- **Automatic hiding** of posts and threads using custom rules.
- **Network**: separate SOCKS5, HTTP, and HTTPS proxy settings for each resource, plus cookie management.
- **Privacy**: PIN or biometric app lock and password-protected backups.
- **Appearance**: system, light, dark, and AMOLED themes, with the interface available in 10 languages.
- **Updates** from within the app.

## Installation

Signed APKs are available on the [GitHub Releases page](https://github.com/Solthariel/Pawchan/releases).
Installation and update requirements are described in the [installation guide](docs/INSTALL.md) (in Russian).

## Building from source

Open the folder containing `settings.gradle.kts` in Android Studio.
The build requires JDK 25, Android SDK Platform 37, NDK 29.0.14206865, and CMake 3.22.1.
See the [development environment and checks](docs/DEVELOPMENT.md) (in Russian).

## Checks

Run from the folder containing `settings.gradle.kts`, with a phone connected over USB debugging.

- **Everything (Windows):** double-click `Full-Check.bat`, or run `.\scripts\full-check.ps1` in PowerShell
  (including a separate build for each ABI).
- **Linux/macOS:** `./scripts/full-check.sh`.
- **Personal traces and secrets:** `python scripts/check_personal_traces.py --history` (part of "Everything").
- **Test freshness:** `python scripts/check_test_freshness.py` (part of "Everything"): a test must not import code that no longer exists.
- **Step by step:** `.\scripts\local-check.ps1` (build, Lint, Detekt, unit tests), the three Python suites
  listed in the [check order](docs/DEVELOPMENT.md#обязательный-порядок-после-каждого-патча) (in Russian),
  and `.\scripts\device-smoke.ps1` (tests on the phone).

## Documentation

The following documents are currently in Russian:

- [What's new](app/src/main/assets/settings-changelog.txt)
- [How automatic hiding works](docs/AUTOHIDE.md)
- [Proxy settings](PROXY-README-RU.txt)
- [Project map and documentation](docs/README.md)
- [Preparing and publishing a release](docs/RELEASE_PROCESS.md)
- [How the screenshots were taken](scripts/readme-shots.ps1)
