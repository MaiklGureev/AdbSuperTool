package ru.gureev.viewmodel

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import ru.gureev.adb.Adb
import ru.gureev.adb.AdbLogcat
import ru.gureev.adb.AdbOutput
import ru.gureev.adb.ApkPackages
import ru.gureev.adb.Diagnostic
import ru.gureev.adb.Processes
import ru.gureev.adb.Tools
import ru.gureev.model.AndroidApp
import ru.gureev.model.Device
import ru.gureev.model.LogLevel
import ru.gureev.model.LogLine
import ru.gureev.model.Tool
import ru.gureev.shared.AdbShell
import ru.gureev.shared.Messages.message
import ru.gureev.shared.PackageNames
import java.nio.file.Files
import java.nio.file.Path
import java.util.logging.Logger

internal class WorkbenchViewModel(
    private val directory: Path,
    private val logger: Logger,
) : AutoCloseable {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val processes = Processes(logger)
    private val tools = Tools(directory.resolve("tools"), processes)
    private val adb = Adb(tools, processes)
    private val mutable = MutableStateFlow(WorkbenchState(theme = readTheme()))
    val state = mutable.asStateFlow()
    private var selectedSerial: String? = null
    private var refresh: Job? = null
    private var task: Job? = null
    private var logcat: Job? = null
    private var screen: Job? = null

    init {
        refresh()
    }

    fun refresh() {
        refresh?.cancel()
        refresh = scope.launch {
            while (isActive) {
                refreshDevices()
                delay(DEVICE_REFRESH_INTERVAL_MS)
            }
        }
    }

    private suspend fun refreshDevices() {
        val paths = withContext(Dispatchers.IO) { Tool.entries.mapNotNull { tool -> tools.find(tool)?.let { tool to it } }.toMap() }
        val devices = if (Tool.Adb !in paths) DeviceState.MissingAdb else {
            try {
                val items = AdbOutput.parseDevices(adb.text(null, listOf("devices", "-l")))
                val selected = items.firstOrNull { it.serial == selectedSerial }
                    ?: items.firstOrNull(Device::ready) ?: items.firstOrNull()
                DeviceState.Available(items, selected)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                DeviceState.Failed(failure.message.orEmpty())
            }
        }
        val before = mutable.value.device
        val after = (devices as? DeviceState.Available)?.selected
        if (before?.serial != after?.serial || before?.ready == true && after?.ready != true) resetDeviceWork()
        mutable.update { it.copy(paths = paths, devices = devices) }
    }

    fun select(device: Device) {
        val available = mutable.value.devices as? DeviceState.Available ?: return
        selectedSerial = device.serial
        if (available.selected != device) {
            resetDeviceWork()
            mutable.update { it.copy(devices = available.copy(selected = device)) }
        }
    }

    private fun resetDeviceWork() {
        stopLogcat()
        mutable.update {
            it.copy(apps = emptyList(), logs = emptyList(), logFilters = it.logFilters.copy(packageName = "", uid = "", pid = ""))
        }
    }

    fun theme(theme: Theme) {
        mutable.update { it.copy(theme = theme) }
        scope.launch(Dispatchers.IO) {
            try {
                Files.writeString(directory.resolve("theme"), theme.name)
            } catch (failure: java.io.IOException) {
                logger.warning("Could not save theme: ${failure.javaClass.simpleName}")
            }
        }
    }

    private fun readTheme(): Theme {
        val file = directory.resolve("theme")
        val value = try {
            if (Files.isRegularFile(file)) Files.readString(file).trim() else ""
        } catch (_: java.io.IOException) {
            ""
        }
        return Theme.entries.firstOrNull { it.name == value } ?: Theme.System
    }

    fun install(tool: Tool) = run(message("tools.installTask", tool.title)) {
        val binary = tools.install(tool) { message -> mutable.update { it.copy(activity = Activity.Running(message)) } }
        append(binary.toString())
        refresh()
    }

    private fun command(title: String, args: List<String>, local: Boolean = false) = run(title) {
        adb.lines(if (local) null else readySerial(), args).collect(::append)
    }

    fun reconnect() = command(message("device.reconnectTask"), listOf("reconnect"), local = true)

    fun connectWifi(endpoint: String) = command(message("device.wifiTask"), listOf("connect", endpoint.trim()), local = true)

    fun disconnectWifi(endpoint: String) = command(message("device.disconnectTask"), listOf("disconnect", endpoint.trim()), local = true)

    fun showAdbHelp() = command(message("console.help"), listOf("help"), local = true)

    fun showAdbVersion() = command(message("console.version"), listOf("version"), local = true)

    fun runAppAction(action: AppAction, name: String) = run(action.title) {
        require(PackageNames.isValid(name)) { message("apps.invalidPackage") }
        adb.lines(readySerial(), action.arguments(name)).collect(::append)
    }

    fun listFiles(remote: String) =
        command(message("files.listTask"), listOf("shell", "ls", "-la", "--", AdbShell.quote(remote)))

    fun pushFile(local: Path, remote: String) = command(message("files.pushTask"), listOf("push", local.toString(), remote))

    fun pair(endpoint: String, code: String) = run(message("device.pairTask")) {
        require(code.matches(Regex("[0-9]{6}"))) { message("device.pairCodeInvalid") }
        adb.pair(endpoint.trim(), code).collect(::append)
    }

    fun console(input: String, local: Boolean) = run(message("navigation.console")) {
        val args = AdbShell.arguments(input)
        require(args.isNotEmpty()) { message("console.argumentsRequired") }
        adb.lines(if (local) null else readySerial(), args).collect(::append)
    }

    fun refreshApps() = run(message("apps.listTask")) { loadApps(readySerial()) }

    private suspend fun loadApps(serial: String) {
        val query = listOf("shell", "pm", "list", "packages")
        val system = AdbOutput.parseApps(adb.text(serial, query + "-s")).map(AndroidApp::packageName).toSet()
        val apps = AdbOutput.parseApps(adb.text(serial, query + "-U"), system)
        if (mutable.value.device?.serial != serial || mutable.value.device?.ready != true) return
        val cachedNames = mutable.value.apps.mapNotNull { app -> app.name?.let { app.packageName to it } }.toMap()
        val labels = try {
            withTimeoutOrNull(12_000) { adb.packageLabels(serial) }.orEmpty()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            logger.info("Could not read Android package labels: ${failure.javaClass.simpleName}")
            emptyMap()
        }
        val names = cachedNames + if (labels.isEmpty() && Tool.Scrcpy in mutable.value.paths && screen?.isActive != true) {
            withTimeoutOrNull(12_000) { readAppNames(serial) }.orEmpty()
        } else labels
        if (mutable.value.device?.serial == serial && mutable.value.device?.ready == true) {
            val labelled = apps.map { app -> app.copy(name = names[app.packageName]) }
                .sortedBy { it.name?.lowercase() ?: it.packageName }
            mutable.update { it.copy(apps = labelled) }
        }
    }

    private suspend fun readAppNames(serial: String): Map<String, String> {
        repeat(2) { attempt ->
            try {
                return AdbOutput.parseAppNames(adb.mirror(serial, listOf("--list-apps")).toList())
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                if (attempt == 0) delay(350)
                else logger.info("Could not read app names: ${failure.javaClass.simpleName}")
            }
        }
        return emptyMap()
    }

    fun importApks(selections: List<Path>) = run(message("apps.importTask")) {
        val serial = readySerial()
        val inputs = selections.distinct()
        val commands = withContext(Dispatchers.IO) { inputs.map { it.fileName.toString() to ApkPackages.installArgs(it) } }
        val failures = transferApks(serial, commands) { args ->
            adb.lines(serial, args).collect(::append)
        }
        if (mutable.value.device?.serial == serial && mutable.value.device?.ready == true) loadApps(serial)
        check(failures == 0) { message("apps.importFailed", failures, inputs.size) }
    }

    fun exportApks(names: Set<String>, destination: Path) = run(message("apps.exportTask")) {
        val serial = readySerial()
        val packages = names.sorted()
        val failures = transferApks(serial, packages.map { it to it }) { name ->
            append(ApkPackages.export(adb, serial, name, destination).toString())
        }
        check(failures == 0) { message("apps.exportFailed", failures, packages.size) }
    }

    private suspend fun <T> transferApks(
        serial: String, items: List<Pair<String, T>>, transfer: suspend (T) -> Unit,
    ): Int {
        var failures = 0
        for ((label, item) in items) {
            check(readySerial() == serial) { message("device.changed") }
            append("── $label ──")
            try {
                transfer(item)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                failures++
                append(failure.message ?: failure.javaClass.simpleName)
            }
        }
        return failures
    }

    fun diagnostics(sections: List<Diagnostic>, target: Path? = null) = run(message("navigation.diagnostics")) {
        val serial = readySerial()
        val failures = if (target == null) {
            collectDiagnostics(serial, sections, ::append)
        } else {
            withContext(Dispatchers.IO) {
                val temporary = Files.createTempFile(target.toAbsolutePath().parent, ".adb-diagnostics-", ".tmp")
                try {
                    val missing = Files.newBufferedWriter(temporary).use { output ->
                        collectDiagnostics(serial, sections) { line ->
                            output.write(line)
                            output.newLine()
                        }
                    }
                    Files.move(temporary, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING)
                    append(target.toString())
                    missing
                } finally {
                    Files.deleteIfExists(temporary)
                }
            }
        }
        check(failures == 0) { message("diagnostics.failedSections", failures, sections.size) }
    }

    private suspend fun collectDiagnostics(serial: String, sections: List<Diagnostic>, output: (String) -> Unit): Int {
        var failures = 0
        for (section in sections) {
            output("── ${section.title} ──")
            try {
                adb.lines(serial, section.args).collect(output)
            } catch (failure: IllegalStateException) {
                failures++
                output(failure.message.orEmpty())
            }
        }
        return failures
    }

    fun screenshot(target: Path) = run(message("screen.screenshot")) {
        adb.export(readySerial(), listOf("exec-out", "screencap", "-p"), target)
        append(target.toString())
    }

    fun pull(remote: String, target: Path) = run(message("files.pullTask")) {
        val serial = readySerial()
        withContext(Dispatchers.IO) {
            val staging = Files.createTempDirectory(target.toAbsolutePath().parent, ".adb-pull-")
            try {
                val file = staging.resolve("download")
                adb.lines(serial, listOf("pull", remote, file.toString())).collect(::append)
                check(Files.isRegularFile(file)) { message("files.selectFile") }
                Files.move(file, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING)
            } finally {
                staging.toFile().deleteRecursively()
            }
        }
    }

    val logDirectory: Path get() = directory.resolve("logs")

    fun openLogDirectory() = run(message("tools.openFolderTask"), clear = false) {
        withContext(Dispatchers.IO) { java.awt.Desktop.getDesktop().open(logDirectory.toFile()) }
    }

    fun bugreport(target: Path) = run(message("diagnostics.bugreportTask")) {
        val serial = readySerial()
        withContext(Dispatchers.IO) {
            val staging = Files.createTempDirectory(target.toAbsolutePath().parent, ".bugreport-")
            try {
                val report = staging.resolve("report.zip")
                adb.lines(serial, listOf("bugreport", report.toString())).collect(::append)
                check(Files.isRegularFile(report) && Files.size(report) > 0) { message("diagnostics.bugreportFailed") }
                Files.move(report, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING)
            } finally {
                staging.toFile().deleteRecursively()
            }
        }
    }

    fun exportOutput(target: Path) = exportText(message("output.saveTask"), target, mutable.value.output)

    fun exportLogcat(target: Path) {
        val state = mutable.value
        exportText(message("logcat.export"), target, state.logFilters.applyTo(state.logs).joinToString("\n", transform = LogLine::text))
    }

    private fun exportText(title: String, target: Path, text: String) = run(title, clear = false) {
        withContext(Dispatchers.IO) {
            val temporary = Files.createTempFile(target.toAbsolutePath().parent, ".adb-output-", ".tmp")
            try {
                Files.writeString(temporary, text)
                Files.move(temporary, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING)
            } finally {
                Files.deleteIfExists(temporary)
            }
        }
    }

    fun pickLogBuffer(buffer: String) = updateLogFilters { copy(buffer = buffer) }

    fun pickLogApp(app: AndroidApp?) = updateLogFilters {
        copy(packageName = app?.packageName.orEmpty(), uid = app?.uid.orEmpty())
    }

    fun setLogUid(uid: String) = updateLogFilters { copy(uid = uid.filter(Char::isDigit), packageName = "") }

    fun setLogPid(pid: String) = updateLogFilters { copy(pid = pid.filter(Char::isDigit)) }

    fun setLogQuery(query: String) = updateLogFilters { copy(query = query) }

    fun toggleLogFollow() = updateLogFilters { copy(follow = !follow) }

    fun toggleLogLevel(level: LogLevel) = updateLogFilters {
        val code = level.code
        copy(levels = if (code in levels) levels.replace(code.toString(), "") else levels + code)
    }

    private fun updateLogFilters(transform: LogcatFilters.() -> LogcatFilters) {
        mutable.update { it.copy(logFilters = it.logFilters.transform()) }
    }

    fun startLogcat() {
        if (logcat?.isActive == true) return
        val filters = mutable.value.logFilters
        mutable.update { it.copy(logs = emptyList(), logcat = Activity.Running(message("logcat.started"))) }
        logcat = scope.launch {
            try {
                val args = AdbLogcat.arguments(filters.buffer, filters.uid.ifBlank { null }, filters.pid)
                val serial = readySerial()
                val pending = ArrayDeque<LogLine>()
                var previous: LogLevel? = null
                val publisher = launch {
                    while (isActive) {
                        delay(LOG_PUBLISH_INTERVAL_MS)
                        if (pending.isNotEmpty()) {
                            mutable.update { it.copy(logs = (it.logs + pending).takeLast(LogLine.BUFFER_CAPACITY)) }
                            pending.clear()
                        }
                    }
                }
                try {
                    adb.lines(serial, args).collect { line ->
                        val parsed = AdbLogcat.parseLine(line, previous)
                        previous = parsed.level
                        if (pending.size == LogLine.BUFFER_CAPACITY) pending.removeFirst()
                        pending.addLast(parsed)
                    }
                    mutable.update { it.copy(logcat = Activity.Done(message("logcat.finished"))) }
                } finally {
                    publisher.cancel()
                    if (isActive && pending.isNotEmpty()) {
                        mutable.update { it.copy(logs = (it.logs + pending).takeLast(LogLine.BUFFER_CAPACITY)) }
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                mutable.update { it.copy(logcat = failed(message("navigation.logcat"), failure)) }
            }
        }
    }

    fun stopLogcat() {
        logcat?.cancel()
        mutable.update { it.copy(logcat = Activity.Idle) }
    }

    fun startScreen(control: Boolean, audio: Boolean, recording: Path? = null) {
        if (screen?.isActive == true) return
        mutable.update { it.copy(screen = Activity.Running(message("screen.opening")), screenOutput = "") }
        screen = scope.launch {
            try {
                val args = buildList {
                    addAll(listOf("--window-title", message("screen.windowTitle")))
                    if (control) addAll(listOf("--mouse=sdk", "--keyboard=sdk")) else add("--no-control")
                    if (!audio) add("--no-audio")
                    recording?.let { addAll(listOf("--record", it.toString())) }
                }
                adb.mirror(readySerial(), args).collect { line ->
                    mutable.update {
                        it.copy(
                            screen = if (line.contains("Texture:")) Activity.Running(message("screen.opened")) else it.screen,
                            screenOutput = (it.screenOutput + line + "\n").takeLast(MAX_SCREEN_OUTPUT),
                        )
                    }
                }
                mutable.update { it.copy(screen = Activity.Done(message("screen.finished"))) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                mutable.update { it.copy(screen = failed("scrcpy", failure)) }
            }
        }
    }

    fun stopTask() {
        task?.cancel()
    }

    private fun readySerial(): String = checkNotNull(mutable.value.device?.takeIf(Device::ready)?.serial) {
        message("device.required")
    }

    private fun run(title: String, clear: Boolean = true, operation: suspend () -> Unit) {
        if (task?.isActive == true) return
        mutable.update { it.copy(activity = Activity.Running(title), output = if (clear) "" else it.output) }
        task = scope.launch {
            try {
                operation()
                mutable.update { it.copy(activity = Activity.Done(title)) }
            } catch (cancelled: CancellationException) {
                mutable.update { it.copy(activity = Activity.Idle) }
                throw cancelled
            } catch (failure: Exception) {
                mutable.update { it.copy(activity = failed(title, failure)) }
            }
        }
    }

    private fun append(line: String) {
        mutable.update { it.copy(output = (it.output + line + "\n").takeLast(MAX_OUTPUT)) }
    }

    private fun failed(operation: String, failure: Exception): Activity.Failed {
        logger.warning("$operation failed: ${failure.javaClass.simpleName}")
        return Activity.Failed(failure.message ?: failure.javaClass.simpleName)
    }

    override fun close() {
        scope.cancel()
    }

    private companion object {
        const val DEVICE_REFRESH_INTERVAL_MS = 4_000L
        const val LOG_PUBLISH_INTERVAL_MS = 120L
        const val MAX_OUTPUT = 160_000
        const val MAX_SCREEN_OUTPUT = 25_000
    }
}
