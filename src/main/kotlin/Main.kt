package ru.gureev

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import ru.gureev.shared.components.AppOutlinedButton as OutlinedButton
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import org.jetbrains.skia.Image
import ru.gureev.shared.Messages.message
import ru.gureev.shared.components.UiDimensions
import ru.gureev.workbench.DesktopTheme
import ru.gureev.workbench.WorkbenchScreen
import ru.gureev.workbench.Activity
import ru.gureev.workbench.Theme
import ru.gureev.workbench.WorkbenchViewModel
import java.awt.Dimension
import java.nio.file.Files
import java.nio.file.Path
import java.util.logging.FileHandler
import java.util.logging.Logger
import java.util.logging.SimpleFormatter

fun main() {
    val directory = dataDirectory()
    val logs = Files.createDirectories(directory.resolve("logs"))
    val logger = Logger.getLogger("ru.gureev.adbsupertool")
    val handler = FileHandler(logs.resolve("application-%g.log").toString(), 1_048_576, 4, true).apply {
        encoding = "UTF-8"
        formatter = SimpleFormatter()
    }
    logger.addHandler(handler)
    logger.info("AdbSuperTool started")
    WorkbenchViewModel(directory, logger).use { model ->
        try {
            application(exitProcessOnExit = false) {
                val state by model.state.collectAsState()
                var confirmClose by remember { mutableStateOf(false) }
                val icon = remember {
                    val bytes = checkNotNull(ClassLoader.getSystemResourceAsStream("app-icon.png")).use { it.readBytes() }
                    BitmapPainter(Image.makeFromEncoded(bytes).toComposeImageBitmap())
                }
                val dark = when (state.theme) {
                    Theme.System -> isSystemInDarkTheme()
                    Theme.Light -> false
                    Theme.Dark -> true
                }
                Window(
                    onCloseRequest = {
                        if (state.screen.activity is Activity.Running) confirmClose = true else exitApplication()
                    },
                    title = message("app.name"),
                    icon = icon,
                    state = rememberWindowState(width = UiDimensions.windowDefaultWidth, height = UiDimensions.windowDefaultHeight),
                ) {
                    window.minimumSize = Dimension(UiDimensions.windowMinimumWidth, UiDimensions.windowMinimumHeight)
                    key(state.language) {
                        DesktopTheme(dark) {
                            WorkbenchScreen(model, state)
                            if (confirmClose) {
                                AlertDialog(
                                    onDismissRequest = { confirmClose = false },
                                    title = { Text(message("app.close.title")) },
                                    text = { Text(message("app.close.recording")) },
                                    confirmButton = { OutlinedButton(::exitApplication) { Text(message("app.close.confirm")) } },
                                    dismissButton = { OutlinedButton({ confirmClose = false }) { Text(message("app.close.back")) } },
                                )
                            }
                        }
                    }
                }
            }
        } finally {
            model.close()
            logger.info("AdbSuperTool closed")
            handler.close()
            logger.removeHandler(handler)
        }
    }
}

private fun dataDirectory(): Path {
    val launcher = ProcessHandle.current().info().command().orElse("")
    if (launcher.isNotEmpty()) {
        val binary = Path.of(launcher).toAbsolutePath()
        val home = binary.parent
        val portable = listOfNotNull(home, home.parent).firstOrNull {
            Files.isRegularFile(it.resolve("portable.marker"))
        }
        if (portable != null) return portable.resolve("portable-data")
    }
    val user = Path.of(System.getProperty("user.home"))
    val appData = if (System.getProperty("os.name").startsWith("Windows")) {
        System.getenv("LOCALAPPDATA")?.let(Path::of) ?: user.resolve("AppData/Local")
    } else {
        System.getenv("XDG_DATA_HOME")?.takeIf(String::isNotBlank)?.let(Path::of) ?: user.resolve(".local/share")
    }
    return appData.resolve(APP_DATA_DIRECTORY)
}

private const val APP_DATA_DIRECTORY = "AdbSuperTool"
