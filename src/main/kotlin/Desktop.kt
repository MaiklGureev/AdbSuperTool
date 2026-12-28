package ru.gureev

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.awt.Desktop as SystemDesktop
import java.awt.FileDialog
import java.awt.Frame
import java.nio.file.Path
import javax.swing.JFileChooser
import javax.swing.filechooser.FileNameExtensionFilter

private enum class Section(val title: String) {
    Connection("Подключение"), Device("Работа с устройством"), Debug("Отладка"), Setup("Настройка"),
}

private enum class Page(val title: String, val section: Section) {
    Devices("Устройства", Section.Connection),
    Apps("Приложения", Section.Device), Screen("Экран", Section.Device), Files("Файлы", Section.Device),
    Logs("Logcat", Section.Debug), Diagnostics("Диагностика", Section.Debug), Console("ADB-консоль", Section.Debug),
    Tools("Инструменты и журнал", Section.Setup),
}

@Composable
internal fun Desktop(model: Workbench, state: WorkbenchState, logs: Path) {
    var page by remember { mutableStateOf(Page.Devices) }
    val logcatSettings = rememberSaveableStateHolder()
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Row {
            Navigation(page, state.theme, { page = it }, model::theme)
            VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Column(Modifier.weight(1f).fillMaxHeight()) {
                DeviceBar(state, model::select)
                val busy = state.activity is Activity.Running
                val ready = state.device?.ready == true
                val controls = ready && !busy
                Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 28.dp)) {
                    key(page) {
                        if (page == Page.Logs) {
                            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                PageTitle(page)
                                logcatSettings.SaveableStateProvider(Page.Logs.name) { LogcatPage(model, state, ready) }
                            }
                        } else {
                            Column(
                                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 20.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                PageTitle(page)
                                when (page) {
                                    Page.Devices -> DevicesPage(model, state, busy)
                                    Page.Apps -> AppsPage(model, state, controls)
                                    Page.Logs -> Unit
                                    Page.Screen -> ScreenPage(model, state, ready)
                                    Page.Files -> FilesPage(model, controls)
                                    Page.Diagnostics -> DiagnosticsPage(model, controls)
                                    Page.Console -> ConsolePage(model, state, busy)
                                    Page.Tools -> ToolsPage(model, state, logs, busy) { page = Page.Console }
                                }
                                if (state.output.isNotBlank()) {
                                    Panel("Вывод ADB") {
                                        OutlinedButton({
                                            chooseFile("Сохранить вывод", true, "adb-output.txt")?.let {
                                                model.exportText("Сохранение вывода", it, state.output)
                                            }
                                        }, enabled = !busy) { Text("Сохранить вывод") }
                                        SelectionContainer {
                                            Text(
                                                state.output, Modifier.fillMaxWidth().heightIn(max = 300.dp).verticalScroll(rememberScrollState()),
                                                fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                HorizontalDivider()
                Surface(color = MaterialTheme.colorScheme.surface) {
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 44.dp).padding(horizontal = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.weight(1f)) { ActivityText(state.activity) }
                        if (busy) TextButton(model::stopTask) { Text("Отмена") }
                        for (tool in Tool.entries) {
                            StatusLabel(
                                label = tool.title,
                                ready = tool in state.paths,
                                description = if (tool in state.paths) "готов" else "не найден",
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Navigation(page: Page, theme: Theme, navigate: (Page) -> Unit, changeTheme: (Theme) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(color = colors.surface, modifier = Modifier.width(224.dp).fillMaxHeight()) {
        Column {
            Row(
                Modifier.height(72.dp).padding(horizontal = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(shape = MaterialTheme.shapes.small, color = colors.primaryContainer) {
                    Canvas(Modifier.size(34.dp)) {
                        val ink = colors.onPrimaryContainer
                        val stroke = 1.8.dp.toPx()
                        drawLine(ink, Offset(size.width * .27f, size.height * .32f), Offset(size.width * .45f, size.height * .50f), stroke, StrokeCap.Round)
                        drawLine(ink, Offset(size.width * .45f, size.height * .50f), Offset(size.width * .27f, size.height * .68f), stroke, StrokeCap.Round)
                        drawLine(ink, Offset(size.width * .53f, size.height * .68f), Offset(size.width * .74f, size.height * .68f), stroke, StrokeCap.Round)
                    }
                }
                Text("AdbSuperTool", style = MaterialTheme.typography.titleMedium)
            }
            HorizontalDivider()
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).selectableGroup().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                for (section in Section.entries) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            section.title, Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                            style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant,
                        )
                        for (item in Page.entries.filter { it.section == section }) {
                            val selected = item == page
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = 34.dp).clip(MaterialTheme.shapes.small)
                                    .background(if (selected) colors.primaryContainer else colors.surface)
                                    .selectable(selected, role = Role.Tab) { navigate(item) }.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (selected) {
                                    Box(Modifier.width(2.dp).height(14.dp).clip(CircleShape).background(colors.primary))
                                    Spacer(Modifier.width(8.dp))
                                }
                                Text(
                                    item.title,
                                    style = if (selected) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
                                    color = if (selected) colors.onPrimaryContainer else colors.onSurface,
                                )
                            }
                        }
                    }
                }
            }
            HorizontalDivider()
            Box(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                Choices("Тема · ${theme.title}", Theme.entries, Theme::title, selected = changeTheme)
            }
        }
    }
}

@Composable
private fun DeviceBar(state: WorkbenchState, select: (Device) -> Unit) {
    val available = state.devices as? DeviceState.Available
    Surface(color = MaterialTheme.colorScheme.surface) {
        Row(
            Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 28.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Активное устройство", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val selected = available?.selected
            Choices(
                selected?.let { it.model.ifBlank { it.serial } } ?: "Не выбрано",
                available?.devices.orEmpty(),
                { "${it.model.ifBlank { it.serial }} · ${it.serial} · ${deviceStatus(it)}" },
                selected = select,
            )
            if (selected != null) StatusLabel(deviceStatus(selected), selected.ready)
        }
    }
    HorizontalDivider()
}

@Composable
private fun PageTitle(page: Page) {
    Text(page.title, Modifier.padding(top = 22.dp, bottom = 2.dp), style = MaterialTheme.typography.headlineLarge)
}

@Composable
private fun StatusLabel(label: String, ready: Boolean, description: String? = null) {
    val colors = MaterialTheme.colorScheme
    val tint = if (ready) colors.primary else colors.onSurfaceVariant
    val text = if (description == null) label else "$label · $description"
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(tint))
        Text(text, color = tint, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private fun deviceStatus(device: Device): String = when (device.state) {
    "device" -> "Подключено"
    "unauthorized" -> "Нужна авторизация"
    "offline" -> "Не отвечает"
    "no permissions" -> "Нет доступа USB"
    else -> device.state
}

@Composable
private fun Panel(title: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = colors.surface, border = BorderStroke(1.dp, colors.outlineVariant)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun DevicesPage(model: Workbench, state: WorkbenchState, busy: Boolean) {
    var endpoint by remember { mutableStateOf("") }
    var pairEndpoint by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    val adbReady = Tool.Adb in state.paths && !busy
    Panel("Подключённые устройства") {
        when (val devices = state.devices) {
            DeviceState.Loading -> LinearProgressIndicator(Modifier.fillMaxWidth())
            DeviceState.MissingAdb -> SupportingText("Установите Android Platform-Tools, чтобы обнаруживать устройства.")
            is DeviceState.Failed -> Text(devices.message, color = MaterialTheme.colorScheme.error)
            is DeviceState.Available -> {
                if (devices.devices.isEmpty()) SupportingText("Устройства не найдены. Проверьте USB-отладку или подключитесь по Wi‑Fi.")
                Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (device in devices.devices) {
                        val selected = device == devices.selected
                        val colors = MaterialTheme.colorScheme
                        Row(
                            Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small)
                                .background(if (selected) colors.primaryContainer else colors.surfaceContainer)
                                .selectable(selected, role = Role.RadioButton) { model.select(device) }.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(device.model.ifBlank { device.serial }, style = MaterialTheme.typography.titleMedium)
                                if (device.model.isNotBlank()) {
                                    Text(device.serial, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                                }
                                if (device.state == "unauthorized") SupportingText("Подтвердите USB-отладку на устройстве.")
                            }
                            StatusLabel(deviceStatus(device), device.ready)
                        }
                    }
                }
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (Tool.Adb !in state.paths) {
                Button({ model.install(Tool.Adb) }, enabled = !busy) { Text("Скачать ADB") }
            }
            OutlinedButton(model::refresh) { Text("Обновить список") }
            TextButton({ model.command("Перезапуск подключения", listOf("reconnect"), local = true) }, enabled = adbReady) { Text("Переподключить ADB") }
        }
    }
    Panel("Беспроводная отладка") {
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp), modifier = Modifier.height(IntrinsicSize.Min)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Подключение", style = MaterialTheme.typography.titleSmall)
                Field(endpoint, { endpoint = it }, "Адрес и порт подключения", Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button({ model.command("Wi‑Fi ADB", listOf("connect", endpoint.trim()), local = true) }, enabled = adbReady && endpoint.isNotBlank()) { Text("Подключить") }
                    TextButton({ model.command("Отключение Wi‑Fi", listOf("disconnect", endpoint.trim()), local = true) }, enabled = adbReady && endpoint.isNotBlank()) { Text("Отключить") }
                }
            }
            VerticalDivider(Modifier.fillMaxHeight())
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Сопряжение Android 11+", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Field(pairEndpoint, { pairEndpoint = it }, "Адрес и порт", Modifier.weight(1f))
                    Field(code, { code = it.filter { char -> char in '0'..'9' }.take(6) }, "Код", Modifier.width(78.dp), secret = true)
                }
                OutlinedButton({
                    model.pair(pairEndpoint.trim(), code)
                    code = ""
                }, enabled = adbReady && pairEndpoint.isNotBlank() && code.length == 6) { Text("Сопрячь") }
            }
        }
    }
}

@Composable
private fun SupportingText(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun AppsPage(model: Workbench, state: WorkbenchState, controls: Boolean) {
    val serial = state.device?.serial
    var selected by remember(serial) { mutableStateOf("") }
    var checked by remember(serial) { mutableStateOf(emptySet<String>()) }
    var search by remember { mutableStateOf("") }
    var requested by remember(serial) { mutableStateOf(false) }
    var confirmation by remember(serial) { mutableStateOf<String?>(null) }
    val exportable = checked.intersect(state.apps.map(AndroidApp::packageName).toSet())
    val appSelected = controls && isPackageName(selected)
    val selectedApp = state.apps.firstOrNull { it.packageName == selected }
    val packageArg = shellArgument(selected)
    LaunchedEffect(controls, serial) {
        if (controls && !requested && state.apps.isEmpty()) {
            requested = true
            model.refreshApps()
        }
    }
    val matches = state.apps.filter { it.displayName.contains(search.trim(), ignoreCase = true) }
    val groups = matches.groupBy(AndroidApp::system)
    Panel("APK на устройстве") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Button({
                val picks = chooseApkPaths()
                if (picks.isNotEmpty()) model.importApks(picks)
            }, enabled = controls) { Text("Импорт APK") }
            OutlinedButton({
                chooseExportDirectory()?.let { model.exportApks(exportable, it) }
            }, enabled = controls && exportable.isNotEmpty()) { Text("Экспорт APK (${exportable.size})") }
            TextButton(model::refreshApps, enabled = controls) { Text("Обновить список") }
        }
        SupportingText("Для пакетного импорта выберите несколько APK или папки с комплектами base.apk и split APK.")
        Field(search, { search = it }, "Поиск по названию, пакету или UID", Modifier.fillMaxWidth())
        if (matches.isEmpty()) {
            SupportingText(if (search.isNotBlank()) "Совпадений нет" else "Выберите устройство и обновите список.")
        } else {
            TextButton(
                { checked = if (matches.all { it.packageName in checked }) checked - matches.map(AndroidApp::packageName).toSet()
                    else checked + matches.map(AndroidApp::packageName) },
                enabled = controls,
            ) {
                Text(if (matches.all { it.packageName in checked }) "Снять выбор в списке" else "Выбрать все в списке")
            }
            LazyColumn(Modifier.fillMaxWidth().height(240.dp).clip(MaterialTheme.shapes.small)) {
                for (system in listOf(false, true)) {
                    val group = groups[system].orEmpty()
                    if (group.isEmpty()) continue
                    item(key = "group-$system") {
                        Text(
                            if (system) "Системные (${group.size})" else "Пользовательские (${group.size})",
                            Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer).padding(horizontal = 12.dp, vertical = 7.dp),
                            style = MaterialTheme.typography.titleSmall,
                        )
                    }
                    items(group, key = AndroidApp::packageName) { app ->
                        Surface(
                            onClick = { selected = app.packageName },
                            modifier = Modifier.fillMaxWidth(),
                            color = if (selected == app.packageName) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                val marked = app.packageName in checked
                                Checkbox(marked, { value ->
                                    checked = if (value) checked + app.packageName else checked - app.packageName
                                }, enabled = controls, modifier = Modifier.semantics {
                                    contentDescription = "Экспорт ${app.packageName}"
                                })
                                Text(app.displayName, Modifier.weight(1f).padding(end = 12.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }
    Field(selected, { selected = it }, "Имя пакета", Modifier.fillMaxWidth())
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button({ model.command("Запуск приложения", listOf("shell", "monkey", "-p", packageArg, "-c", "android.intent.category.LAUNCHER", "1")) }, enabled = appSelected) { Text("Запустить") }
        OutlinedButton({ model.command("Остановка приложения", listOf("shell", "am", "force-stop", packageArg)) }, enabled = appSelected) { Text("Остановить") }
        OutlinedButton({ model.command("Сведения о пакете", listOf("shell", "dumpsys", "package", packageArg)) }, enabled = appSelected) { Text("Сведения") }
        OutlinedButton({ model.command("Пути APK", listOf("shell", "pm", "path", packageArg)) }, enabled = appSelected) { Text("Путь APK") }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton({ confirmation = "Очистить данные" }, enabled = appSelected) { Text("Очистить данные") }
        TextButton({ confirmation = "Удалить приложение" }, enabled = appSelected) { Text("Удалить") }
    }
    confirmation?.let { action ->
        AlertDialog(
            onDismissRequest = { confirmation = null },
            title = { Text(action) },
            text = { Text(selectedApp?.displayName ?: selected) },
            confirmButton = {
                TextButton({
                    if (action == "Очистить данные") model.command(action, listOf("shell", "pm", "clear", packageArg))
                    else model.command(action, listOf("uninstall", selected))
                    confirmation = null
                }) { Text("Подтвердить") }
            },
            dismissButton = { TextButton({ confirmation = null }) { Text("Отмена") } },
        )
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun LogcatPage(model: Workbench, state: WorkbenchState, ready: Boolean) {
    val active = state.logcat is Activity.Running
    val serial = state.device?.serial
    val busy = state.activity is Activity.Running
    var buffer by rememberSaveable { mutableStateOf("main") }
    var levels by rememberSaveable { mutableStateOf(LogLevel.entries.joinToString("") { it.code.toString() }) }
    var filterDevice by rememberSaveable { mutableStateOf(serial) }
    var packageName by rememberSaveable { mutableStateOf("") }
    var uid by rememberSaveable { mutableStateOf("") }
    var pid by rememberSaveable { mutableStateOf("") }
    var query by rememberSaveable { mutableStateOf("") }
    var follow by rememberSaveable { mutableStateOf(true) }
    var requested by remember(serial) { mutableStateOf(false) }
    LaunchedEffect(serial, ready, busy) {
        if (filterDevice != serial) {
            filterDevice = serial
            packageName = ""
            uid = ""
            pid = ""
        }
        if (ready && !busy && !requested && state.apps.isEmpty()) {
            requested = true
            model.refreshApps()
        }
    }
    val filtered = remember(query, levels, state.logs) { filterLogLines(state.logs, levels, query) }
    val list = rememberLazyListState()
    LaunchedEffect(filtered, follow) { if (follow && filtered.isNotEmpty()) list.scrollToItem(filtered.lastIndex) }
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().padding(bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Panel("Поток журнала") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Button(
                    { model.startLogcat(buffer, uid.ifBlank { null }, pid) }, Modifier.align(Alignment.CenterVertically),
                    enabled = ready && !active,
                ) { Text("Старт") }
                OutlinedButton(model::stopLogcat, Modifier.align(Alignment.CenterVertically), enabled = active) { Text("Стоп") }
                Choices("Буфер: $buffer", listOf("main", "system", "crash", "events", "radio", "all"), { it }, enabled = !active, modifier = Modifier.align(Alignment.CenterVertically)) { buffer = it }
                LogLevelMenu(levels, { levels = it }, Modifier.align(Alignment.CenterVertically))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Choices(
                    state.apps.firstOrNull { it.packageName == packageName }?.displayName
                        ?: uid.takeIf(String::isNotEmpty)?.let { "UID $it" } ?: "Все приложения",
                    listOf<AndroidApp?>(null) + state.apps.filter { it.uid != null },
                    { it?.displayName ?: "Все приложения" }, enabled = !active,
                    modifier = Modifier.weight(1f, fill = false), maxWidth = 520.dp,
                ) { app ->
                    packageName = app?.packageName.orEmpty()
                    uid = app?.uid.orEmpty()
                }
                if (state.apps.isEmpty() && ready && !active) {
                    TextButton(model::refreshApps, enabled = !busy) { Text("Загрузить приложения") }
                }
                Field(uid, { uid = it.filter(Char::isDigit); packageName = "" }, "UID", Modifier.width(86.dp), enabled = !active)
                Field(pid, { pid = it.filter(Char::isDigit) }, "PID", Modifier.width(86.dp), enabled = !active)
            }
            SupportingText("UID — приложение. PID — отдельный запущенный процесс. Пустое поле не ограничивает журнал.")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Field(query, { query = it }, "Поиск по тексту или тегу", Modifier.weight(1f))
                FilterChip(follow, { follow = !follow }, { Text("Автопрокрутка") })
                OutlinedButton({
                    chooseFile("Экспорт Logcat", true, "logcat.txt")?.let {
                        model.exportText("Экспорт Logcat", it, filtered.joinToString("\n", transform = LogLine::text))
                    }
                }, enabled = filtered.isNotEmpty() && state.activity !is Activity.Running) { Text("Экспорт TXT") }
            }
        }
        Surface(Modifier.weight(1f).fillMaxWidth(), shape = MaterialTheme.shapes.medium, border = BorderStroke(1.dp, colors.outlineVariant)) {
            Column {
                Row(
                    Modifier.fillMaxWidth().background(colors.surfaceContainer).padding(horizontal = 14.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.weight(1f)) { ActivityText(state.logcat) }
                    SupportingText("Строк: ${filtered.size} из ${state.logs.size} · буфер 5 000")
                }
                HorizontalDivider()
                if (filtered.isEmpty()) {
                    Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                        SupportingText(
                            when {
                                levels.isEmpty() -> "Выберите уровни сообщений"
                                query.isNotEmpty() -> "Совпадений нет"
                                active -> "Ожидание записей"
                                else -> "Запустите Logcat, чтобы увидеть записи"
                            },
                        )
                    }
                } else {
                    SelectionContainer {
                        LazyColumn(contentPadding = PaddingValues(12.dp), state = list) {
                            items(filtered) { line -> Text(line.text, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LogLevelMenu(levels: String, onChange: (String) -> Unit, modifier: Modifier) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        OutlinedButton({ expanded = true }) {
            Text("Уровни: ${LogLevel.entries.filter { it.code in levels }.joinToString(", ") { it.code.toString() }.ifEmpty { "—" }} ▾")
        }
        DropdownMenu(expanded, { expanded = false }) {
            for (level in LogLevel.entries) {
                val checked = level.code in levels
                DropdownMenuItem(
                    text = { Text("${level.code} · ${level.title}") },
                    onClick = { onChange(if (checked) levels.replace(level.code.toString(), "") else levels + level.code) },
                    modifier = Modifier.semantics { role = Role.Checkbox; toggleableState = ToggleableState(checked) },
                    leadingIcon = { Checkbox(checked, onCheckedChange = null) },
                )
            }
        }
    }
}

@Composable
private fun ScreenPage(model: Workbench, state: WorkbenchState, ready: Boolean) {
    var viewOnly by remember { mutableStateOf(false) }
    var audio by remember { mutableStateOf(true) }
    val running = state.screen is Activity.Running
    val enabled = ready && Tool.Scrcpy in state.paths && !running
    Panel("Экран Android") {
        SupportingText("Экран откроется в окне scrcpy. В режиме управления используйте мышь, прокрутку и клавиатуру.")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(viewOnly, { viewOnly = !viewOnly }, { Text("Только просмотр") }, enabled = !running)
            FilterChip(audio, { audio = !audio }, { Text("Звук") }, enabled = !running)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button({ model.startScreen(control = !viewOnly, audio = audio) }, enabled = enabled) {
                Text(if (viewOnly) "Открыть просмотр" else "Открыть и управлять")
            }
            OutlinedButton({
                chooseFile("Запись экрана", true, "android-screen.mkv")?.let {
                    model.startScreen(control = !viewOnly, audio = audio, recording = it)
                }
            }, enabled = enabled) { Text("Записать видео") }
            OutlinedButton({
                chooseFile("Сохранить снимок", true, "android-screen.png")?.let(model::screenshot)
            }, enabled = ready && state.activity !is Activity.Running) { Text("Снимок экрана") }
        }
        if (running) SupportingText("Закройте окно scrcpy, чтобы завершить просмотр или сохранить запись.")
        if (Tool.Scrcpy !in state.paths) {
            OutlinedButton({ model.install(Tool.Scrcpy) }, enabled = state.activity !is Activity.Running) { Text("Скачать scrcpy") }
        }
        ActivityText(state.screen)
    }
    if (state.screenOutput.isNotBlank()) SelectionContainer { Text(state.screenOutput, fontFamily = FontFamily.Monospace) }
}

@Composable
private fun FilesPage(model: Workbench, controls: Boolean) {
    var remote by remember { mutableStateOf("/sdcard/Download/") }
    Field(remote, { remote = it }, "Путь на устройстве", Modifier.fillMaxWidth())
    val enabled = controls && remote.isNotBlank()
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button({
            model.command("Список файлов", listOf("shell", "ls", "-la", "--", shellArgument(remote)))
        }, enabled = enabled) { Text("Просмотреть") }
        OutlinedButton({
            chooseFile("Отправить файл", false)?.let { model.command("ADB push", listOf("push", it.toString(), remote)) }
        }, enabled = enabled) { Text("Отправить файл") }
        OutlinedButton({
            chooseFile("Скачать файл", true, remote.trimEnd('/').substringAfterLast('/'))?.let {
                model.pull(remote, it)
            }
        }, enabled = enabled && !remote.endsWith('/')) { Text("Скачать файл") }
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun DiagnosticsPage(model: Workbench, controls: Boolean) {
    var chosen by remember { mutableStateOf(Diagnostic.Properties) }
    Panel("Сведения по разделам") {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            for (section in Diagnostic.entries) {
                FilterChip(chosen == section, { chosen = section }, { Text(section.title) })
            }
        }
        Button({ model.diagnostics(listOf(chosen)) }, enabled = controls) { Text("Получить") }
    }
    Panel("Отчёты") {
        SupportingText("TXT собирает сведения со всех разделов. Bugreport включает системные журналы Android.")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({
                chooseFile("Сохранить полную диагностику", true, "android-diagnostics.txt")?.let {
                    model.diagnostics(Diagnostic.entries, it)
                }
            }, enabled = controls) { Text("Все разделы в TXT") }
            OutlinedButton({
                chooseFile("Сохранить bugreport", true, "android-bugreport.zip")?.let(model::bugreport)
            }, enabled = controls) { Text("Bugreport ZIP") }
        }
    }
}

@Composable
private fun ConsolePage(model: Workbench, state: WorkbenchState, busy: Boolean) {
    var input by remember { mutableStateOf("") }
    var host by remember { mutableStateOf(false) }
    Field(input, { input = it }, "Аргументы команды ADB", Modifier.fillMaxWidth())
    Text("Например: shell getprop, logcat -d, forward tcp:8080 tcp:8080", style = MaterialTheme.typography.bodySmall)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            { model.console(input, host) },
            enabled = input.isNotBlank() && !busy && Tool.Adb in state.paths && (host || state.device?.ready == true),
        ) { Text("Выполнить") }
        FilterChip(host, { host = !host }, { Text("Команда для хоста") })
        OutlinedButton({ model.command("Справка ADB", listOf("help"), local = true) }, enabled = Tool.Adb in state.paths && !busy) { Text("Справка ADB") }
    }
}

@Composable
private fun ToolsPage(model: Workbench, state: WorkbenchState, logs: Path, busy: Boolean, openConsole: () -> Unit) {
    Panel("Инструменты Android") {
        Tool.entries.forEachIndexed { index, tool ->
            if (index > 0) HorizontalDivider()
            Row(
                Modifier.fillMaxWidth().heightIn(min = 60.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                val path = state.paths[tool]
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        when (tool) {
                            Tool.Adb -> "ADB / Android Platform-Tools"
                            Tool.Scrcpy -> "scrcpy / Трансляция экрана"
                        },
                        style = MaterialTheme.typography.titleSmall,
                    )
                    SupportingText(path?.toString() ?: "Не найден в системе")
                }
                StatusLabel(if (path == null) "Не готов" else "Готов", path != null)
                if (path == null) Button({ model.install(tool) }, enabled = !busy) { Text("Скачать") }
                else if (tool == Tool.Adb) OutlinedButton({
                    openConsole()
                    model.command("Версия ADB", listOf("version"), local = true)
                }, enabled = !busy) { Text("Версия") }
            }
        }
    }
    Panel("Журнал приложения") {
        SelectionContainer { SupportingText(logs.toString()) }
        OutlinedButton({ model.openDirectory(logs) }, enabled = !busy && SystemDesktop.isDesktopSupported()) { Text("Открыть папку журналов") }
    }
}

@Composable
private fun ActivityText(activity: Activity) {
    when (activity) {
        Activity.Idle -> Unit
        is Activity.Running -> Text(activity.title, color = MaterialTheme.colorScheme.primary)
        is Activity.Done -> Text("Готово · ${activity.title}")
        is Activity.Failed -> Text(activity.message, color = MaterialTheme.colorScheme.error)
    }
}

@Composable
private fun Field(value: String, onChange: (String) -> Unit, label: String, modifier: Modifier, enabled: Boolean = true, secret: Boolean = false) {
    OutlinedTextField(
        value, onChange, modifier, enabled = enabled, label = { Text(label) }, singleLine = true,
        visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
    )
}

@Composable
private fun <T> Choices(
    label: String, items: List<T>, title: (T) -> String, enabled: Boolean = true,
    modifier: Modifier = Modifier, maxWidth: Dp = 285.dp, selected: (T) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        OutlinedButton({ expanded = true }, modifier = Modifier.widthIn(max = maxWidth), enabled = enabled && items.isNotEmpty()) {
            Text(label, Modifier.weight(1f, fill = false), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (items.isNotEmpty()) {
                Spacer(Modifier.width(8.dp))
                Text("▾")
            }
        }
        DropdownMenu(expanded, { expanded = false }) {
            for (item in items) DropdownMenuItem({ Text(title(item)) }, { expanded = false; selected(item) })
        }
    }
}

private fun chooseFile(title: String, save: Boolean, filename: String? = null): Path? {
    val dialog = FileDialog(null as Frame?, title, if (save) FileDialog.SAVE else FileDialog.LOAD)
    try {
        dialog.file = filename
        dialog.isVisible = true
        return dialog.files.firstOrNull()?.toPath()
    } finally {
        dialog.dispose()
    }
}

private fun chooseApkPaths(): List<Path> {
    val chooser = JFileChooser().apply {
        dialogTitle = "Импорт APK и папок с комплектами APK"
        fileSelectionMode = JFileChooser.FILES_AND_DIRECTORIES
        isMultiSelectionEnabled = true
        fileFilter = FileNameExtensionFilter("APK и папки с base.apk", "apk")
        isAcceptAllFileFilterUsed = false
    }
    return if (chooser.showDialog(null, "Импортировать") == JFileChooser.APPROVE_OPTION) {
        chooser.selectedFiles.map { it.toPath() }
    } else emptyList()
}

private fun chooseExportDirectory(): Path? {
    val chooser = JFileChooser().apply {
        dialogTitle = "Выберите папку для экспорта APK"
        fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
    }
    return if (chooser.showDialog(null, "Экспортировать") == JFileChooser.APPROVE_OPTION) chooser.selectedFile.toPath() else null
}
