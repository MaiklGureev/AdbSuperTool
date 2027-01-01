# AdbSuperTool

**English** | [Русская документация](README.ru.md)

A desktop Android management application built with **Kotlin, Compose Desktop and coroutines**. Manage ADB devices and applications, browse device files, stream Logcat and control the Android screen through scrcpy on **Windows and Linux x64**.

[Download a release](https://github.com/MaiklGureev/AdbSuperTool/releases) · [Documentation](#using-the-application) · [Android setup](#connect-an-android-device) · [MIT license](LICENSE)

Native distributions include their own Java runtime: **users do not need a system JDK or JRE**. ADB and scrcpy can be downloaded from the application. The interface supports English and Russian, remembers the selected language and offers light and dark themes.

## Screenshots

Windows, English interface, dark theme. Device identifiers are hidden.

**Applications** — search, filters, package actions and the application inspector.

![Application manager and package inspector in dark theme](docs/images/apps-dark.png)

<details>
<summary>More screenshots: processes, Android screen, files, Logcat, ADB console and diagnostics</summary>

**Processes** — searchable and sortable process table, automatic refresh and process details.

![Process manager in dark theme](docs/images/processes-dark.png)

**Android screen** — scrcpy streaming, view-only mode, audio, screenshots and video recording controls.

![Android screen controls in dark theme](docs/images/screen-dark.png)

**Files** — folder navigation, quick access, file actions and remote permissions.

![Android file manager in dark theme](docs/images/files-dark.png)

**Logcat** — stream controls, configurable buffer, level colors, search match highlighting and TXT export.

![Logcat filtering and highlighting in dark theme](docs/images/logcat-dark.png)

**ADB console** — direct ADB arguments, host commands and built-in ADB help.

![ADB console in dark theme](docs/images/console-dark.png)

**Diagnostics** — selectable device reports, TXT export and bugreport ZIP generation.

![Android diagnostics in dark theme](docs/images/diagnostics-dark.png)

</details>

## Features

- **Devices and tools:** USB and wireless ADB, wireless pairing, device selection, tool discovery in Android SDK/PATH and built-in downloads for missing ADB/scrcpy components.
- **Applications:** search and filters, user/system/disabled groups, package names and icons, launch/stop, enable/disable, package details, Android settings, APK paths, APK import/export, confirmed data clearing and uninstallation.
- **Processes:** responsive searchable and sortable process table with draggable scrollbars, app/system filters, automatic refresh, CSV export, package stop through ActivityManager, confirmed SIGTERM/SIGKILL actions, nice priority adjustment and PID-filtered Logcat.
- **File manager:** nested folder navigation, Back/Forward/Up history, breadcrumbs, editable address bar, filtering, hidden files, quick access, multi-selection, upload/download, recursive copy and delete, rename, new folders and a right-click context menu.
- **Android screen:** interactive scrcpy streaming, view-only mode, audio, screenshots and video recording. On Windows, the stream can be embedded in a resizable right panel without blocking navigation.
- **Logcat:** application/UID and PID filters, streaming controls, level filtering and search across the latest 5,000 lines, plus TXT export.
- **ADB console and diagnostics:** direct ADB arguments, host commands, device/network diagnostics and a shared operation output.
- **Desktop experience:** collapsible bottom output with a separate large viewer, saved language/theme preferences, operation cancellation and an application log.

## Run from source

Install **JDK 17**. The Gradle wrapper is included; the first build needs network access to download Gradle and Maven dependencies.

Windows:

```powershell
.\gradlew.bat run
```

Linux:

```sh
bash ./gradlew run
```

### IntelliJ IDEA Community Edition 2024.3.5

Open the project root and wait for Gradle import. The repository includes shared **AdbSuperTool: build**, **AdbSuperTool: run** and **AdbSuperTool: test** run configurations. Select any JDK 17 under **File → Project Structure → Project → SDK** and **Settings → Build, Execution, Deployment → Build Tools → Gradle → Gradle JVM** if it is not detected automatically. After changing `build.gradle.kts`, run **Reload All Gradle Projects**.

## Prepare local tools

Open **Tools** to inspect ADB and scrcpy availability. The application searches for ADB in the Android SDK and PATH, and for scrcpy in PATH. Use **Download** to install a missing tool into the application data directory.

ADB downloads use [Google Platform-Tools](https://developer.android.com/tools/releases/platform-tools). scrcpy downloads use [release v5.2](https://github.com/Genymobile/scrcpy/releases/tag/v5.2) with SHA-256 verification. Extracting scrcpy on Linux requires `tar`; USB access may also require [udev rules](https://developer.android.com/studio/run/device).

## Connect an Android device

1. Enable USB debugging or wireless debugging in Android developer options.
2. Open **Tools**, prepare ADB/scrcpy if necessary, and select the device.
3. For wireless debugging, note that Android shows the pairing port and connection port on different screens.
4. Open **Screen** and choose **Open and control** to start scrcpy.

On Windows, the stream opens in the right panel and remains visible when switching sections. Drag its left divider to resize the panel. **Detach** returns scrcpy to a separate window without restarting the stream; **Embed** pins it back. Mouse and keyboard control work in both modes. Enable **View only** to disable input. Stop the stream or close scrcpy to finish and save a recording.

## Using the application

### Applications

The two-column layout contains search, filters and a resizable package list on the left, and an inspector with **Actions** and **Details** tabs on the right. Available actions include launch, stop, enable/disable, full `dumpsys package` output, Android app settings, APK paths and APK export. Data clearing and uninstallation require confirmation.

Package details include version, minimum/target SDK, installation/update dates, APK paths and requested permissions. Details are cached until the list is refreshed. Checkboxes support bulk APK export into a selected folder. A single APK is saved as `packageName.apk`; an APK bundle is saved as a `packageName` folder containing `base.apk` and split APKs. Import accepts multiple APK files and bundle folders.

Android PackageManager supplies application names and generates PNG icons, including adaptive and vector icons. Names and icons are cached until manual refresh. A loading indicator is shown during the initial load, and a neutral fallback icon is used if icon generation fails.

### Processes

The process viewer loads automatically and can refresh every 2–30 seconds. Search covers process names, users, PID and PPID; column headers control sorting. The inspector shows user, state, RSS/VSZ, CPU time and terminal. **Export CSV** saves the currently filtered and sorted rows.

Right-click a process or use the inspector to open Logcat with its PID filter, copy the PID, adjust its nice priority, or stop it. Application processes are stopped through Android ActivityManager by package name, including secondary processes such as `com.example.app:remote`. Other processes use SIGTERM/SIGKILL with confirmation. Stopping system processes and lowering the nice value may require root access. Automatic refresh pauses when you leave the section.

### Files

Single-click selects an item; double-click opens a folder. **Back**, **Forward** and **Up** behave like Windows Explorer. The address bar provides clickable breadcrumbs; click empty space or press **Ctrl+L** to enter a path manually and navigate with Enter. Press **Ctrl+F** to focus the current-folder filter.

The toolbar contains new-folder, upload, download and delete actions. Checkboxes select multiple files/folders, including all visible items. Copy, paste and rename are available under **More** and in the right-click context menu. Copying and deleting directories is recursive. The status line shows item/selection counts and free space. Permission errors include the affected path and a readable explanation while preserving the original ADB response in the output.

### Logcat and ADB console

In **Logcat**, select an application or enter its UID manually; optionally restrict output to a PID. **Start** and **Stop** control streaming. Level filters and search apply to the latest 5,000 buffered lines and TXT export.

The **ADB console** accepts arguments without a leading `adb`. Select **Host command** for a local command. The console supports the installed ADB version's non-interactive commands; use a system terminal for an interactive `adb shell` session.

### Output and logs

Command output appears in a shared collapsible bottom panel and can be opened in a separate large dialog. The application log is stored in `logs/application-0.log` and rotated automatically; open its folder from **Tools**.

## Test and package

| Platform | Run | Tests and packages |
| --- | --- | --- |
| Windows | `.\gradlew.bat run` | `.\gradlew.bat test packagePortable packageMsi` |
| Linux | `bash ./gradlew run` | `bash ./gradlew test packagePortable packageDeb` |

Portable archives are written to `build/distributions`; installers are written to `build/compose/binaries/main`. Extract the complete portable archive into a writable directory and run `AdbSuperTool.exe` on Windows or `bin/AdbSuperTool` on Linux. Portable settings, downloaded tools and logs are stored in `portable-data` next to `portable.marker`.

The **Desktop packages** GitHub Actions workflow builds Windows and Linux artifacts when started manually or when a `v*` tag is pushed. Download artifacts from the completed workflow run.

## Sessions and storage

Installed builds store data in `%LOCALAPPDATA%/AdbSuperTool` on Windows and `$XDG_DATA_HOME/AdbSuperTool` (usually `~/.local/share/AdbSuperTool`) on Linux. Portable builds use the local `portable-data` directory instead.

## Localization

The default Russian strings are in `src/main/resources/i18n/messages.properties`; English strings are in `messages_en.properties`. The **Language / Язык** selector in the main sidebar supports System, Russian and English and saves the selection between launches.

When adding strings, keep the same keys in both files, use UTF-8 and preserve `{0}`, `{1}` and other parameters. Missing keys fall back to the default resource file.

## Android helper development

The Android helper source is in `src/android-helper/java`. Regular desktop builds use the prebuilt `src/main/resources/android/app-labels.jar` and do not require an Android SDK.

To rebuild the helper, compile `AppLabels.java` and `AppIcons.java` with `javac --release 8 -cp <android.jar> -d <temp-dir>`, then package the classes with:

```sh
d8 --release --min-api 23 --lib <android.jar> --output src/main/resources/android/app-labels.jar <compiled-class-files>
```

## License

The project is licensed under the [MIT License](LICENSE). Downloaded Android platform tools and scrcpy retain their respective licenses.
