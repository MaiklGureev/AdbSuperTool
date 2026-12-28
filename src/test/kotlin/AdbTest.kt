package ru.gureev

import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import ru.gureev.adb.AdbLogcat.arguments as logcatArgs
import ru.gureev.adb.AdbLogcat.parseLine as logLine
import ru.gureev.adb.AdbOutput.parseAppNames
import ru.gureev.adb.AdbOutput.parseApps
import ru.gureev.adb.AdbOutput.parseDevices
import ru.gureev.adb.AdbOutput.parsePackageLabels
import ru.gureev.adb.ApkPackages.installArgs as apkInstallArgs
import ru.gureev.adb.ApkPackages.paths as apkPaths
import ru.gureev.adb.Processes
import ru.gureev.model.AndroidApp
import ru.gureev.model.Device
import ru.gureev.model.LogLevel
import ru.gureev.shared.AdbShell.arguments as commandArguments
import ru.gureev.shared.AdbShell.quote as shellArgument
import ru.gureev.shared.ArchiveEntries.resolve as archiveEntry
import ru.gureev.shared.LogFiltering.apply as filterLogLines
import ru.gureev.shared.Messages.message
import ru.gureev.viewmodel.LogcatFilters
import java.nio.file.Files
import java.nio.file.Path
import java.util.logging.Logger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class AdbTest {
    @Test
    fun localizedMessagesResolveAndFormatArguments() {
        assertEquals("Экспорт APK (2)", message("apps.export", 2))
        assertEquals("Строк: 1 из 23 · буфер 5000", message("logcat.lineCount", 1, 23, 5000))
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
        assertEquals(listOf("logcat", "-v", "threadtime", "-b", "main", "--uid=10072", "--pid=82", "*:V"), logcatArgs("main", "10072", "82"))
        assertFailsWith<IllegalArgumentException> { logcatArgs("main", "bad", "") }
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
    fun capturesProcessOutputAndReportsNonzeroExit(): Unit = runBlocking {
        val java = Path.of(System.getProperty("java.home"), "bin", if (System.getProperty("os.name").startsWith("Windows")) "java.exe" else "java")
        val processes = Processes(Logger.getAnonymousLogger())
        assertTrue(processes.lines(listOf(java.toString(), "-version")).toList().any { "version" in it })
        assertFailsWith<IllegalStateException> {
            processes.lines(listOf(java.toString(), "--adbsupertool-invalid-option")).toList()
        }
    }
}
