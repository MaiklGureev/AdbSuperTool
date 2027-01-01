package ru.gureev

import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import ru.gureev.adb.AdbLogcat.arguments as logcatArgs
import ru.gureev.adb.AdbLogcat.parseLine as logLine
import ru.gureev.adb.AdbOutput.parseAppDetails
import ru.gureev.adb.AdbOutput.parseAppNames
import ru.gureev.adb.AdbOutput.parseApps
import ru.gureev.adb.AdbOutput.parseDevices
import ru.gureev.adb.AdbOutput.parsePackageIcon
import ru.gureev.adb.AdbOutput.parsePackageLabels
import ru.gureev.adb.ApkPackages.installArgs as apkInstallArgs
import ru.gureev.adb.ApkPackages.paths as apkPaths
import ru.gureev.adb.Processes
import ru.gureev.adb.RemoteFiles
import ru.gureev.adb.RemotePaths
import ru.gureev.model.AndroidApp
import ru.gureev.model.Device
import ru.gureev.model.DeviceFileKind
import ru.gureev.model.LogLevel
import ru.gureev.shared.AppInfo
import ru.gureev.shared.Messages
import ru.gureev.shared.AdbShell.arguments as commandArguments
import ru.gureev.shared.AdbShell.quote as shellArgument
import ru.gureev.shared.ArchiveEntries.resolve as archiveEntry
import ru.gureev.shared.LogFiltering.apply as filterLogLines
import ru.gureev.shared.Messages.message
import ru.gureev.adb.Diagnostic
import ru.gureev.workbench.Page
import ru.gureev.workbench.Activity
import ru.gureev.feature.apps.AppAction
import ru.gureev.feature.files.FileBrowserState
import ru.gureev.feature.files.FileNavigation
import ru.gureev.feature.logcat.LogcatFilters
import ru.gureev.feature.logcat.appendLogLines
import ru.gureev.feature.logcat.logMatchRanges
import ru.gureev.workbench.Theme
import ru.gureev.feature.screen.ScreenState
import ru.gureev.feature.screen.isScreenFrameLine
import ru.gureev.feature.files.navigate
import java.nio.file.Files
import java.nio.file.Path
import java.util.Locale
import java.util.ResourceBundle
import java.util.logging.Logger
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AdbTest {
    @BeforeTest
    fun useRussianMessages() {
        Messages.setLocale(Locale.forLanguageTag("ru"))
    }

    @AfterTest
    fun restoreSystemMessages() {
        Messages.setLocale(null)
    }

    @Test
    fun applicationVersionIsInjectedFromGradle() {
        assertTrue(AppInfo.version.matches(Regex("\\d+\\.\\d+\\.\\d+")))
        assertEquals("https://github.com/MaiklGureev/AdbSuperTool", AppInfo.REPOSITORY)
    }

    @Test
    fun localizedMessagesResolveAndFormatArguments() {
        assertEquals("Экспорт APK (2)", message("apps.export", 2))
        assertEquals("Строк: 1 из 23 · буфер 5000", message("logcat.lineCount", 1, 23, 5000))
    }

    @Test
    fun englishLocaleIsCompleteAndUpdatesDynamicTitles() {
        val russian = ResourceBundle.getBundle("i18n/messages", Locale.ROOT)
        val english = ResourceBundle.getBundle("i18n/messages", Locale.ENGLISH)
        assertEquals(russian.keySet(), english.keySet())
        Messages.setLocale(Locale.ENGLISH)
        assertEquals("Export APK (2)", message("apps.export", 2))
        assertEquals("Lines: 1 of 23 · buffer 5000", message("logcat.lineCount", 1, 23, 5000))
        assertEquals("Apps", Page.Apps.title)
        assertEquals("Dark", Theme.Dark.title)
        assertEquals("Uninstalling app", AppAction.Uninstall.title)
        assertEquals("Kernel", Diagnostic.Kernel.title)
        assertEquals("Verbose", LogLevel.Verbose.title)
    }

    @Test
    fun parsesUnauthorizedAndAdbPermissionErrors() {
        val devices = parseDevices(
            "List of devices attached\n* daemon started successfully\n" +
                "emulator-5554          device product:sdk model:Pixel_8 transport_id:1\n" +
                "usb1\tunauthorized transport_id:2\n(no serial number)     no permissions (missing udev rules)\n",
        )
        assertEquals(listOf("device", "unauthorized", "no permissions"), devices.map(Device::state))
        assertEquals(listOf("Pixel 8", "", ""), devices.map(Device::model))
    }

    @Test
    fun preservesQuotedArgumentsAndWindowsPaths() {
        assertEquals(
            listOf("pull", "/sdcard/with space", "C:\\adb files\\output", ""),
            commandArguments("pull '/sdcard/with space' \"C:\\adb files\\output\" \"\""),
        )
        assertFailsWith<IllegalArgumentException> { commandArguments("shell \"unfinished") }
        assertEquals("'O'\"'\"'Brien'", shellArgument("O'Brien"))
    }

    @Test
    fun readsPackageUidWithoutRequiringIt() {
        assertEquals(
            listOf(AndroidApp("com.a", "10301"), AndroidApp("com.b", null)),
            parseApps("package:com.b\npackage:com.a uid:10301\n"),
        )
    }

    @Test
    fun formatsDisplayNamesAndParsesWrappedScrcpyOutput() {
        val names = parseAppNames(listOf(
            " * App with spaces                com.a",
            " - Very long application display name",
            "                                   com.b",
        ))
        assertEquals(mapOf("com.a" to "App with spaces", "com.b" to "Very long application display name"), names)
        val app = parseApps("package:com.a uid:10072", setOf("com.a")).single()
        assertTrue(app.system)
        assertEquals("App with spaces (com.a | 10072)", app.copy(name = names["com.a"]).displayName)
    }

    @Test
    fun readsLocalizedPackageLabelsWithoutTreatingAdbOutputAsLabels() {
        val label = "Уведомления оператора связи"
        val encoded = java.util.Base64.getEncoder().encodeToString(label.toByteArray(Charsets.UTF_8))
        val packageName = "com.android.carrierdefaultapp"
        val labels = parsePackageLabels("ignored output\n$packageName\t$encoded\ncom.broken\t%%%\n")
        assertEquals(mapOf(packageName to label), labels)
        val app = AndroidApp(packageName, "10072", system = true, name = labels[packageName])
        assertEquals("$label ($packageName | 10072)", app.displayName)
    }

    @Test
    fun readsPackageIconsAndRejectsInvalidData() {
        val icon = byteArrayOf(1, 3, 5, 7)
        val encoded = java.util.Base64.getEncoder().encodeToString(icon)
        val parsed = parsePackageIcon("com.example.app\t$encoded")
        assertEquals("com.example.app", parsed?.first)
        assertTrue(parsed?.second?.contentEquals(icon) == true)
        assertEquals(null, parsePackageIcon("com.example.app\t%%%"))
        assertEquals(null, parsePackageIcon("../invalid\t$encoded"))
    }

    @Test
    fun logLevelsAreExactAndPreserveMultilineEntries() {
        val lines = listOf(
            logLine("12-27 00:01:02.321 100 101 W Example: first", null),
            logLine("more context", LogLevel.Warn),
            logLine("12-27 00:01:02.321 100 101 E Example: second", LogLevel.Warn),
            logLine("12-27 00:01:02.321 100 101 F Example: fatal", LogLevel.Error),
        )
        assertEquals(lines.take(3), filterLogLines(lines, "WE", ""))
        assertEquals(listOf(lines[2]), LogcatFilters(levels = "WE", query = "second").applyTo(lines))
        assertEquals(listOf(lines[2]), filterLogLines(lines, "WE", "SECOND"))
        assertEquals(emptyList(), filterLogLines(lines, "", ""))
        assertEquals(listOf(0..3, 5..8, 10..13), logMatchRanges("Test test Test", "TEST"))
        assertEquals(listOf(0..2, 8..10), logMatchRanges("a.b aXb a.b", "a.b"))
        assertEquals(emptyList(), logMatchRanges("anything", ""))
        assertEquals(listOf("logcat", "-v", "threadtime", "-b", "main", "--uid=10072", "--pid=82", "*:V"), logcatArgs("main", "10072", "82"))
        assertFailsWith<IllegalArgumentException> { logcatArgs("main", "bad", "") }
    }

    @Test
    fun logBufferCapacityKeepsNewestEntriesWithinSelectedLimit() {
        val lines = (1..6).map { logLine("12-27 00:01:02.321 100 101 I Example: $it", null) }
        assertEquals(lines.take(3), appendLogLines(lines.take(3), emptyList(), 5))
        assertEquals(lines.takeLast(3), appendLogLines(lines, emptyList(), 3))
        assertEquals(lines.takeLast(4), appendLogLines(lines.take(2), lines.drop(2), 4))
        assertFailsWith<IllegalArgumentException> { appendLogLines(emptyList(), lines, 0) }
    }

    @Test
    fun apkImportDistinguishesAStandaloneFileFromASplitDirectory(): Unit = runBlocking {
        val directory = Files.createTempDirectory("adbsupertool-apk-test")
        try {
            val split = Files.createFile(directory.resolve("split_config.apk"))
            assertFailsWith<IllegalArgumentException> { apkInstallArgs(directory) }
            val base = Files.createFile(directory.resolve("base.apk"))
            assertEquals(listOf("install", "-r", split.toString()), apkInstallArgs(split))
            assertEquals(listOf("install-multiple", "-r", base.toString(), split.toString()), apkInstallArgs(directory))
        } finally {
            directory.toFile().deleteRecursively()
        }
        assertEquals(listOf("/data/app/base.apk", "/data/app/split_config.apk"), apkPaths("package:/data/app/base.apk\npackage:/data/app/split_config.apk"))
        assertFailsWith<IllegalStateException> { apkPaths("package:/one/base.apk\npackage:/two/base.apk") }
    }

    @Test
    fun parsesFileManagerEntriesAndBuildsSafeRemoteCommands() {
        val entries = RemoteFiles.parseDirectory(
            """
            total 4
            drwxrws--- 2 u0_a229 media_rw 3452 2026-12-28 17:58 .
            drwxrws--- 2 u0_a229 media_rw 3452 2026-12-28 17:58 ..
            drwxrwx--- 2 user group 4096 2026-12-28 17:58 My Folder
            -rw-rw---- 1 user group 139471 2026-11-29 04:31 2.pdf
            lrwxrwxrwx 1 user group 12 2026-11-29 04:31 current -> /sdcard/My Folder
            """.trimIndent(),
        )
        assertEquals(listOf("My Folder", "2.pdf", "current"), entries.map { it.name })
        assertEquals(DeviceFileKind.Directory, entries[0].kind)
        assertEquals(139471L, entries[1].size)
        assertEquals("-rw-rw----", entries[1].permissions)
        assertEquals("/sdcard/My Folder", entries[2].linkTarget)
        assertEquals("/sdcard/Documents", RemotePaths.normalize("/sdcard/Download/../Documents/"))
        assertEquals("/sdcard", RemotePaths.parent("/sdcard/Download"))
        assertEquals(null, RemotePaths.parent("/"))
        assertEquals("/sdcard/My Folder", RemotePaths.join("/sdcard/", "My Folder"))
        assertFailsWith<IllegalArgumentException> { RemotePaths.join("/sdcard", "../escape") }
        assertEquals(
            listOf("shell", "ls", "-la", "--", "'/sdcard/My Folder/'"),
            RemoteFiles.listArgs("/sdcard/My Folder"),
        )
        assertEquals(
            listOf("shell", "mkdir", "--", "'/sdcard/My Folder'"),
            RemoteFiles.createDirectoryArgs("/sdcard/My Folder"),
        )
        assertEquals(
            listOf("shell", "cp", "-R", "--", "'/sdcard/My Folder'", "'/sdcard/My Folder (копия)'"),
            RemoteFiles.copyArgs("/sdcard/My Folder", "/sdcard/My Folder (копия)"),
        )
        assertEquals(
            listOf("shell", "rm", "-rf", "--", "'/sdcard/It'\"'\"'s old'"),
            RemoteFiles.deleteArgs("/sdcard/It's old"),
        )
        assertEquals(
            48L * 1024 * 1024 * 1024,
            RemoteFiles.parseAvailableSpace(
                "Filesystem 1K-blocks Used Available Use% Mounted on\n/dev/block/sda 104857600 54106560 50331648 52% /sdcard\n",
            ),
        )
        assertEquals(null, RemoteFiles.parseAvailableSpace("df: /sdcard: Permission denied\n"))
    }

    @Test
    fun parsesSelectedAppDetailsFromDumpsysPackage() {
        val details = parseAppDetails(
            """
            Package [com.example.app] (123):
              userId=10296
              codePath=/data/app/~~abc/com.example.app-1
              versionCode=30214 minSdk=24 targetSdk=34
              versionName=3.2.14
              firstInstallTime=2025-05-23 15:28:10
              lastUpdateTime=2026-12-28 09:12:00
              requested permissions:
                android.permission.INTERNET
                android.permission.CAMERA
              install permissions:
                android.permission.INTERNET: granted=true
              User 0: installed=true hidden=false stopped=false
                runtime permissions:
                  android.permission.CAMERA: granted=false
            """.trimIndent(),
        )
        assertEquals("3.2.14", details.versionName)
        assertEquals("30214", details.versionCode)
        assertEquals(24, details.minSdk)
        assertEquals(34, details.targetSdk)
        assertEquals("2025-05-23 15:28:10", details.firstInstalled)
        assertEquals("2026-12-28 09:12:00", details.lastUpdated)
        assertEquals(listOf("/data/app/~~abc/com.example.app-1"), details.apkPaths)
        assertEquals(listOf("android.permission.CAMERA", "android.permission.INTERNET"), details.permissions)
    }

    @Test
    fun opensSelectedAppInAndroidSettings() {
        assertEquals(
            listOf(
                "shell", "am", "start", "-a", "android.settings.APPLICATION_DETAILS_SETTINGS",
                "-d", "package:com.example.app",
            ),
            AppAction.Settings.arguments("com.example.app"),
        )
        assertEquals(
            listOf("shell", "dumpsys", "package", "'com.example.app'"),
            AppAction.Details.arguments("com.example.app"),
        )
        assertEquals(
            listOf("shell", "pm", "disable-user", "--user", "0", "'com.example.app'"),
            AppAction.Disable.arguments("com.example.app"),
        )
        assertEquals(
            listOf("shell", "pm", "enable", "'com.example.app'"),
            AppAction.Enable.arguments("com.example.app"),
        )
    }

    @Test
    fun fileNavigationKeepsBackAndForwardHistory() {
        var files = FileBrowserState(path = "/")
        files = files.navigate("/sdcard", FileNavigation.New)
        files = files.navigate("/sdcard/Download", FileNavigation.New)
        assertEquals(listOf("/", "/sdcard"), files.backStack)
        files = files.navigate("/sdcard", FileNavigation.Back)
        assertEquals("/", files.backStack.single())
        assertEquals("/sdcard/Download", files.forwardStack.single())
        files = files.navigate("/sdcard/Download", FileNavigation.Forward)
        assertEquals(listOf("/", "/sdcard"), files.backStack)
        assertTrue(files.forwardStack.isEmpty())
        files = files.navigate("/sdcard/Documents", FileNavigation.New)
        assertEquals("/sdcard/Documents", files.path)
        assertTrue(files.forwardStack.isEmpty())
        files = files.navigate("/sdcard/Documents", FileNavigation.Refresh)
        assertEquals(listOf("/", "/sdcard", "/sdcard/Download"), files.backStack)
    }

    @Test
    fun reportsRemotePermissionDeniedWithTheRequestedPath() {
        val message = RemoteFiles.pullError(
            "/system/build.prop",
            "adb: error: failed to copy: remote open failed: Permission denied",
        )
        assertEquals(
            "Недостаточно прав для скачивания «/system/build.prop». Выберите объект из доступного каталога, например /sdcard, или проверьте разрешения Android.",
            message,
        )
        assertEquals(null, RemoteFiles.pullError("/sdcard/missing.txt", "No such file or directory"))
    }

    @Test
    fun rejectsArchiveEntriesOutsideStagingDirectory() {
        val root = Files.createTempDirectory("adbsupertool-test")
        try {
            assertEquals(root.resolve("platform-tools/adb"), archiveEntry(root, "platform-tools/adb"))
            assertFailsWith<IllegalArgumentException> { archiveEntry(root, "../escape") }
            assertFailsWith<IllegalArgumentException> { archiveEntry(root, root.resolveSibling("escape").toString()) }
        } finally {
            Files.delete(root)
        }
    }

    @Test
    fun embeddedScreenIsVisibleOnlyForAttachedRunningStream() {
        val state = ScreenState(
            activity = Activity.Running("scrcpy"),
            processId = 42,
            ready = true,
            embeddingSupported = true,
        )
        assertTrue(state.active)
        assertTrue(state.embedded)
        assertFalse(state.copy(detached = true).embedded)
        assertFalse(state.copy(ready = false).embedded)
        assertFalse(state.copy(processId = null).embedded)
        assertFalse(state.copy(embeddingSupported = false).embedded)
        assertFalse(state.copy(activity = Activity.Done("scrcpy")).active)
        assertTrue(isScreenFrameLine("INFO: Initial texture: 1080x2400"))
        assertTrue(isScreenFrameLine("INFO: Texture: 1080x2400"))
        assertTrue(isScreenFrameLine("INFO: Texture (D3D11VA): 1232x2720"))
        assertFalse(isScreenFrameLine("INFO: Renderer: direct3d"))
    }

    @Test
    fun capturesProcessOutputAndReportsNonzeroExit(): Unit = runBlocking {
        val java = Path.of(System.getProperty("java.home"), "bin", if (System.getProperty("os.name").startsWith("Windows")) "java.exe" else "java")
        val processes = Processes(Logger.getAnonymousLogger())
        var processId: Long? = null
        val output = processes.lines(listOf(java.toString(), "-version"), onStart = { processId = it.pid() }).toList()
        assertTrue(output.any { "version" in it })
        assertTrue(processId != null && processId!! > 0)
        assertFailsWith<IllegalStateException> {
            processes.lines(listOf(java.toString(), "--adbsupertool-invalid-option")).toList()
        }
    }
}
