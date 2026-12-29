package ru.gureev.adb

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import ru.gureev.shared.Messages.message
import java.nio.file.Files
import java.nio.file.Path
import java.util.logging.Logger

internal class Processes(private val logger: Logger) {
    fun lines(
        command: List<String>,
        environment: Map<String, String> = emptyMap(),
        input: String? = null,
        onStart: (Process) -> Unit = {},
    ) = callbackFlow {
        val process = start(command, environment, input = input).also(onStart)
        val reader = launch {
            try {
                process.inputStream.bufferedReader(Charsets.UTF_8).use { input ->
                    while (true) send(input.readLine() ?: break)
                }
                checkExit(command, runInterruptible { process.waitFor() })
                close()
            } catch (failure: Exception) {
                close(failure)
            }
        }
        awaitClose {
            process.destroyForcibly()
            reader.cancel()
        }
    }.flowOn(Dispatchers.IO)

    suspend fun export(command: List<String>, target: Path) = withContext(Dispatchers.IO) {
        val absolute = target.toAbsolutePath()
        val temporary = Files.createTempFile(absolute.parent, ".adb-", ".tmp")
        val errors = Files.createTempFile(absolute.parent, ".adb-errors-", ".tmp")
        try {
            val process = start(command, emptyMap(), temporary, errors)
            try {
                checkExit(command, runInterruptible { process.waitFor() })
            } catch (failure: IllegalStateException) {
                val detail = Files.newBufferedReader(errors).use { it.readLine() }
                throw IllegalStateException(detail?.takeIf(String::isNotBlank) ?: failure.message)
            } finally {
                process.destroyForcibly()
            }
            Files.move(temporary, absolute, java.nio.file.StandardCopyOption.REPLACE_EXISTING)
        } finally {
            Files.deleteIfExists(temporary)
            Files.deleteIfExists(errors)
        }
    }

    private fun start(
        command: List<String>,
        environment: Map<String, String>,
        output: Path? = null,
        errors: Path? = null,
        input: String? = null,
    ): Process {
        val executable = Path.of(command.first()).fileName
        if (command.takeLast(2) != listOf("devices", "-l")) logger.info("Starting $executable")
        return ProcessBuilder(command).apply {
            environment().putAll(environment)
            if (output == null) redirectErrorStream(true) else {
                redirectOutput(output.toFile())
                redirectError(requireNotNull(errors).toFile())
            }
        }.start().also { process ->
            try {
                process.outputStream.use { stream ->
                    if (input != null) stream.write(input.toByteArray(Charsets.UTF_8))
                }
            } catch (failure: Exception) {
                process.destroyForcibly()
                throw failure
            }
        }
    }

    private fun checkExit(command: List<String>, exit: Int) {
        val executable = Path.of(command.first()).fileName
        if (exit != 0 || command.takeLast(2) != listOf("devices", "-l")) {
            logger.info("$executable exited with code $exit")
        }
        check(exit == 0) { message("process.exitError", executable, exit) }
    }
}
