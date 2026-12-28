package ru.gureev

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
import java.nio.file.Files
import java.nio.file.Path
import java.util.logging.Logger

internal enum class Theme(val title: String) { System("Системная"), Light("Светлая"), Dark("Тёмная") }

internal sealed interface DeviceState {
    data object Loading : DeviceState
    data object MissingAdb : DeviceState
    data class Failed(val message: String) : DeviceState
    data class Available(val devices: List<Device>, val selected: Device?) : DeviceState
}

internal sealed interface Activity {
    data object Idle : Activity
    data class Running(val title: String) : Activity
    data class Done(val title: String) : Activity
    data class Failed(val message: String) : Activity
}

internal data class WorkbenchState(
    val devices: DeviceState = DeviceState.Loading,
    val paths: Map<Tool, Path> = emptyMap(),
    val apps: List<AndroidApp> = emptyList(),
    val activity: Activity = Activity.Idle,
    val screen: Activity = Activity.Idle,
    val logcat: Activity = Activity.Idle,
    val output: String = "",
    val screenOutput: String = "",
    val logs: List<LogLine> = emptyList(),
    val theme: Theme = Theme.System,
) {
    val device: Device? get() = (devices as? DeviceState.Available)?.selected
}

internal class Workbench(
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
                delay(4_000)
            }
        }
    }

    private suspend fun refreshDevices() {
        val paths = withContext(Dispatchers.IO) { Tool.entries.mapNotNull { tool -> tools.find(tool)?.let { tool to it } }.toMap() }
        val devices = if (Tool.Adb !in paths) DeviceState.MissingAdb else {
            try {
                val items = parseDevices(adb.text(null, listOf("devices", "-l")))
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
        mutable.update { it.copy(apps = emptyList(), logs = emptyList()) }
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

    fun install(tool: Tool) = run("Установка ${tool.title}") {
        val binary = tools.install(tool) { message -> mutable.update { it.copy(activity = Activity.Running(message)) } }
        append(binary.toString())
        refresh()
    }

    fun command(title: String, args: List<String>, local: Boolean = false) = run(title) {
        adb.lines(if (local) null else readySerial(), args).collect(::append)
    }

    fun pair(endpoint: String, code: String) = run("Сопряжение по Wi‑Fi") {
        require(code.matches(Regex("[0-9]{6}"))) { "Введите шестизначный код." }
        adb.pair(endpoint, code).collect(::append)
    }

    fun console(input: String, local: Boolean) = run("ADB-консоль") {
        val args = commandArguments(input)
        require(args.isNotEmpty()) { "Введите аргументы ADB." }
        adb.lines(if (local) null else readySerial(), args).collect(::append)
    }

    fun refreshApps() = run("Список приложений") { loadApps(readySerial()) }

    private suspend fun loadApps(serial: String) {
        val query = listOf("shell", "pm", "list", "packages")
        val system = parseApps(adb.text(serial, query + "-s")).map(AndroidApp::packageName).toSet()
        val apps = parseApps(adb.text(serial, query + "-U"), system)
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
                return parseAppNames(adb.mirror(serial, listOf("--list-apps")).toList())
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                if (attempt == 0) delay(350)
                else logger.info("Could not read app names: ${failure.javaClass.simpleName}")
            }
        }
        return emptyMap()
    }

    fun importApks(selections: List<Path>) = run("Импорт приложений") {
        val serial = readySerial()
        val inputs = selections.distinct()
        val commands = withContext(Dispatchers.IO) { inputs.map { it.fileName.toString() to apkInstallArgs(it) } }
        val failures = transferApks(serial, commands) { args ->
            adb.lines(serial, args).collect(::append)
        }
        if (mutable.value.device?.serial == serial && mutable.value.device?.ready == true) loadApps(serial)
        check(failures == 0) { "Не установлено: $failures из ${inputs.size}." }
    }

    fun exportApks(names: Set<String>, destination: Path) = run("Экспорт приложений") {
        val serial = readySerial()
        val packages = names.sorted()
        val failures = transferApks(serial, packages.map { it to it }) { name ->
            append(adb.exportApk(serial, name, destination).toString())
        }
        check(failures == 0) { "Не экспортировано: $failures из ${packages.size}." }
    }

    private suspend fun <T> transferApks(
        serial: String, items: List<Pair<String, T>>, transfer: suspend (T) -> Unit,
    ): Int {
        var failures = 0
        for ((label, item) in items) {
            check(readySerial() == serial) { "Выбранное устройство изменилось. Операция остановлена." }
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

    fun diagnostics(sections: List<Diagnostic>, target: Path? = null) = run("Диагностика") {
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
        check(failures == 0) { "Разделов с ошибками: $failures из ${sections.size}" }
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

    fun screenshot(target: Path) = run("Снимок экрана") {
        adb.export(readySerial(), listOf("exec-out", "screencap", "-p"), target)
        append(target.toString())
    }

    fun pull(remote: String, target: Path) = run("ADB pull") {
        val serial = readySerial()
        withContext(Dispatchers.IO) {
            val staging = Files.createTempDirectory(target.toAbsolutePath().parent, ".adb-pull-")
            try {
                val file = staging.resolve("download")
                adb.lines(serial, listOf("pull", remote, file.toString())).collect(::append)
                check(Files.isRegularFile(file)) { "Выберите файл. Для скачивания каталога используйте ADB-консоль." }
                Files.move(file, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING)
            } finally {
                staging.toFile().deleteRecursively()
            }
        }
    }

    fun openDirectory(path: Path) = run("Открытие папки", clear = false) {
        withContext(Dispatchers.IO) { java.awt.Desktop.getDesktop().open(path.toFile()) }
    }

    fun bugreport(target: Path) = run("Сбор bugreport") {
        val serial = readySerial()
        withContext(Dispatchers.IO) {
            val staging = Files.createTempDirectory(target.toAbsolutePath().parent, ".bugreport-")
            try {
                val report = staging.resolve("report.zip")
                adb.lines(serial, listOf("bugreport", report.toString())).collect(::append)
                check(Files.isRegularFile(report) && Files.size(report) > 0) { "ADB не сформировал ZIP-отчёт." }
                Files.move(report, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING)
            } finally {
                staging.toFile().deleteRecursively()
            }
        }
    }

    fun exportText(title: String, target: Path, text: String) = run(title, clear = false) {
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

    fun startLogcat(buffer: String, uid: String?, pid: String) {
        if (logcat?.isActive == true) return
        mutable.update { it.copy(logs = emptyList(), logcat = Activity.Running("Logcat запущен")) }
        logcat = scope.launch {
            try {
                val args = logcatArgs(buffer, uid, pid)
                val serial = readySerial()
                val pending = ArrayDeque<LogLine>()
                var previous: LogLevel? = null
                val publisher = launch {
                    while (isActive) {
                        delay(120)
                        if (pending.isNotEmpty()) {
                            mutable.update { it.copy(logs = (it.logs + pending).takeLast(5_000)) }
                            pending.clear()
                        }
                    }
                }
                try {
                    adb.lines(serial, args).collect { line ->
                        val parsed = logLine(line, previous)
                        previous = parsed.level
                        if (pending.size == 5_000) pending.removeFirst()
                        pending.addLast(parsed)
                    }
                    mutable.update { it.copy(logcat = Activity.Done("Logcat завершён")) }
                } finally {
                    publisher.cancel()
                    if (isActive && pending.isNotEmpty()) mutable.update { it.copy(logs = (it.logs + pending).takeLast(5_000)) }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                mutable.update { it.copy(logcat = failed("Logcat", failure)) }
            }
        }
    }

    fun stopLogcat() {
        logcat?.cancel()
        mutable.update { it.copy(logcat = Activity.Idle) }
    }

    fun startScreen(control: Boolean, audio: Boolean, recording: Path? = null) {
        if (screen?.isActive == true) return
        mutable.update { it.copy(screen = Activity.Running("Открывается окно scrcpy…"), screenOutput = "") }
        screen = scope.launch {
            try {
                val args = buildList {
                    addAll(listOf("--window-title", "AdbSuperTool · Экран Android"))
                    if (control) addAll(listOf("--mouse=sdk", "--keyboard=sdk")) else add("--no-control")
                    if (!audio) add("--no-audio")
                    recording?.let { addAll(listOf("--record", it.toString())) }
                }
                adb.mirror(readySerial(), args).collect { line ->
                    mutable.update {
                        it.copy(
                            screen = if (line.contains("Texture:")) Activity.Running("Экран открыт") else it.screen,
                            screenOutput = (it.screenOutput + line + "\n").takeLast(25_000),
                        )
                    }
                }
                mutable.update { it.copy(screen = Activity.Done("scrcpy завершён")) }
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
        "Выберите подключённое и авторизованное устройство."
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
        mutable.update { it.copy(output = (it.output + line + "\n").takeLast(160_000)) }
    }

    private fun failed(operation: String, failure: Exception): Activity.Failed {
        logger.warning("$operation failed: ${failure.javaClass.simpleName}")
        return Activity.Failed(failure.message ?: failure.javaClass.simpleName)
    }

    override fun close() {
        scope.cancel()
    }
}

internal enum class Diagnostic(val title: String, vararg command: String) {
    Properties("Свойства Android", "shell", "getprop"),
    Display("Экран и плотность", "shell", "dumpsys", "display"),
    Battery("Батарея", "shell", "dumpsys", "battery"),
    Memory("Память", "shell", "dumpsys", "meminfo"),
    Storage("Хранилище", "shell", "df", "-h"),
    Processes("Процессы", "shell", "ps", "-A"),
    Network("Сетевые интерфейсы", "shell", "ip", "addr"),
    Connectivity("Подключения", "shell", "dumpsys", "connectivity"),
    Users("Пользователи Android", "shell", "pm", "list", "users"),
    Features("Возможности устройства", "shell", "pm", "list", "features"),
    Services("Системные сервисы", "shell", "dumpsys", "-l"),
    Kernel("Ядро", "shell", "uname", "-a");

    val args = command.toList()
}
