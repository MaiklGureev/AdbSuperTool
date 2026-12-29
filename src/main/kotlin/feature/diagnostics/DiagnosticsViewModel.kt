package ru.gureev.feature.diagnostics

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.withContext
import ru.gureev.adb.Diagnostic
import ru.gureev.shared.Messages.message
import ru.gureev.workbench.WorkbenchRuntime
import java.nio.file.Files
import java.nio.file.Path

internal class DiagnosticsViewModel(private val runtime: WorkbenchRuntime) {
    fun diagnostics(sections: List<Diagnostic>, target: Path? = null) = runtime.run(message("navigation.diagnostics")) {
        val serial = runtime.readySerial()
        val failures = if (target == null) {
            collectDiagnostics(serial, sections, runtime::append)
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
                    runtime.append(target.toString())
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
                runtime.adb.lines(serial, section.args).collect(output)
            } catch (failure: IllegalStateException) {
                failures++
                output(failure.message.orEmpty())
            }
        }
        return failures
    }

    fun bugreport(target: Path) = runtime.run(message("diagnostics.bugreportTask")) {
        val serial = runtime.readySerial()
        withContext(Dispatchers.IO) {
            val staging = Files.createTempDirectory(target.toAbsolutePath().parent, ".bugreport-")
            try {
                val report = staging.resolve("report.zip")
                runtime.adb.lines(serial, listOf("bugreport", report.toString())).collect(runtime::append)
                check(Files.isRegularFile(report) && Files.size(report) > 0) { message("diagnostics.bugreportFailed") }
                Files.move(report, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING)
            } finally {
                staging.toFile().deleteRecursively()
            }
        }
    }
}
